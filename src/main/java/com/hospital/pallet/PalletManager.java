package com.hospital.pallet;

import com.hospital.HospitalMod;
import com.hospital.anim.HospitalAnimClips;
import com.hospital.anim.PlayerAnimBroadcaster;
import com.hospital.block.PalletBlock;
import com.hospital.combat.CombatManager;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.NotificationService;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.doctor.DoctorAbilityManager;
import com.hospital.network.HospitalPayloads;
import com.hospital.window.LoudNoiseFilter;
import com.hospital.window.VaultManager;
import com.hospital.window.VaultType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative manager for wooden pallets:
 * - Survivor drop (UPRIGHT -> DROPPED), safe player push-out, 1.8x3.0 Doctor stun + Blindness
 * - Survivor vaulting over DROPPED pallets (reuses VaultManager zero-clip pipeline)
 * - Doctor 1.5s immobilized break channel (DROPPED -> BROKEN debris)
 * Zero idle ticking — only iterates currently active stuns & break channels.
 */
public final class PalletManager {
	private static final double BROADCAST_RANGE_SQ = 48.0 * 48.0;

	private static final Set<UUID> SERVER_LOCKED_DOCTORS = ConcurrentHashMap.newKeySet();
	private static final Set<UUID> CLIENT_LOCKED_DOCTORS = ConcurrentHashMap.newKeySet();

	private static final int LOBBY_PALLET_RESET_TICKS = 100; // 5.0s practice auto-reset
	private static final Map<UUID, StunSession> ACTIVE_STUNS = new HashMap<>();
	private static final Map<UUID, BreakSession> ACTIVE_BREAKS = new HashMap<>();
	private static final Map<BlockPos, UUID> BREAKING_PALLETS = new HashMap<>();
	private static final Map<BlockPos, LobbyResetEntry> LOBBY_AUTO_RESET_TIMERS = new HashMap<>();

	private static final class LobbyResetEntry {
		final ServerLevel level;
		final Direction facing;
		int remainingTicks;

		LobbyResetEntry(ServerLevel level, Direction facing, int remainingTicks) {
			this.level = level;
			this.facing = facing;
			this.remainingTicks = remainingTicks;
		}
	}

	private PalletManager() {
	}

	private static final class StunSession {
		final UUID playerId;
		final ServerLevel level;
		double lockX;
		double lockZ;
		int remainingTicks;

		StunSession(UUID playerId, ServerLevel level, double lockX, double lockZ, int remainingTicks) {
			this.playerId = playerId;
			this.level = level;
			this.lockX = lockX;
			this.lockZ = lockZ;
			this.remainingTicks = Math.max(1, remainingTicks);
		}
	}

	private static final class BreakSession {
		final UUID playerId;
		final ServerLevel level;
		final BlockPos centerPos;
		final Direction facing;
		final double lockX;
		final double lockZ;
		final int totalTicks;
		int elapsedTicks = 0;

		BreakSession(UUID playerId, ServerLevel level, BlockPos centerPos, Direction facing, double lockX, double lockZ, int totalTicks) {
			this.playerId = playerId;
			this.level = level;
			this.centerPos = centerPos;
			this.facing = facing;
			this.lockX = lockX;
			this.lockZ = lockZ;
			this.totalTicks = Math.max(1, totalTicks);
		}
	}

	public static boolean isDoctorLocked(UUID playerId) {
		return SERVER_LOCKED_DOCTORS.contains(playerId);
	}

	public static boolean isClientDoctorLocked(UUID playerId) {
		return CLIENT_LOCKED_DOCTORS.contains(playerId);
	}

	public static void setClientPlayerLocked(UUID playerId, boolean locked) {
		if (locked) {
			CLIENT_LOCKED_DOCTORS.add(playerId);
		} else {
			CLIENT_LOCKED_DOCTORS.remove(playerId);
		}
	}

	public static void clearClientLocked() {
		CLIENT_LOCKED_DOCTORS.clear();
	}

	public static void reanchorDoctorLock(UUID playerId, double newX, double newZ) {
		StunSession s = ACTIVE_STUNS.get(playerId);
		if (s != null) {
			s.lockX = newX;
			s.lockZ = newZ;
		}
	}

	public static void handleInteractRequest(ServerPlayer player, HospitalPayloads.PalletInteractRequestPayload payload) {
		if (player == null || payload == null || player.isSpectator() || !player.isAlive()) {
			return;
		}
		UUID playerId = player.getUUID();
		PlayerMatchData pData = HospitalMod.getMatchManager().getRoleManager().getData(playerId);
		if (pData.getHealthState() == SurvivorHealthState.ON_CHAIR
				|| pData.getHealthState() == SurvivorHealthState.DEAD
				|| pData.isInVent()) {
			return;
		}
		if (VaultManager.isVaulting(playerId)
				|| isDoctorLocked(playerId)
				|| CombatManager.isDoctorActionLocked(playerId)
				|| DoctorAbilityManager.isDoctorActionBlocked(playerId)) {
			return;
		}

		MatchState matchState = HospitalMod.getMatchManager().getState();
		if (matchState != MatchState.ACTIVE && matchState != MatchState.LOBBY) {
			return;
		}
		boolean practiceMode = (matchState == MatchState.LOBBY);
		PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(playerId);
		if (!practiceMode && role == PlayerRole.SPECTATOR) {
			return;
		}
		// In LOBBY practice mode every player acts as Survivor (no stun, noise, or breaking)
		PlayerRole effectiveRole = (!practiceMode && role == PlayerRole.DOCTOR) ? PlayerRole.DOCTOR : PlayerRole.SURVIVOR;
		boolean isDoctor = effectiveRole == PlayerRole.DOCTOR;

		// Discharge shock lockout: blocks Survivor pallet drops and pallet vaults for 1.5s
		if (!practiceMode && !isDoctor && pData.getDischargeBlockTicks() > 0) {
			String secs = String.format(java.util.Locale.ROOT, "%.1f", pData.getDischargeBlockTicks() / 20.0);
			NotificationService.sendPrompt(player, "hospital.discharge.blocked_interact", secs);
			return;
		}

		ServerLevel level = player.serverLevel();
		BlockPos clickedPos = payload.palletPos();
		if (clickedPos == null || !level.isLoaded(clickedPos)) {
			return;
		}
		BlockState state = level.getBlockState(clickedPos);
		if (!(state.getBlock() instanceof PalletBlock)) {
			return;
		}

		BlockPos centerPos = PalletBlock.getMasterPos(clickedPos, state);
		Direction facing = state.getValue(PalletBlock.FACING);
		PalletState palletState = state.getValue(PalletBlock.STATE);
		HospitalConfig cfg = HospitalMod.getConfig();
		PalletGeometry.Basis basis = PalletGeometry.computeBasis(
				centerPos.getX(), centerPos.getY(), centerPos.getZ(), facing
		);

		if (!PalletGeometry.isWithinReach(player.getX(), player.getY(), player.getZ(), basis, cfg.palletInteractReachBlocks)) {
			return;
		}

		if (palletState == PalletState.UPRIGHT && !isDoctor) {
			dropPallet(level, centerPos, facing, basis, player, cfg, practiceMode);
		} else if (palletState == PalletState.DROPPED && !isDoctor) {
			if (BREAKING_PALLETS.containsKey(centerPos)) {
				NotificationService.sendPrompt(player, "hospital.pallet.being_broken");
				return;
			}
			double sideSign = PalletGeometry.approachSideSign(player.getX(), player.getZ(), basis);
			VaultManager.startPalletVault(player, centerPos, facing, payload.sprintHeld(), sideSign);
		} else if (palletState == PalletState.DROPPED && isDoctor) {
			if (VaultManager.isObstacleOccupied(centerPos)) {
				NotificationService.sendPrompt(player, "hospital.pallet.occupied");
				return;
			}
			if (BREAKING_PALLETS.containsKey(centerPos)) {
				return;
			}
			startBreak(player, level, centerPos, facing, cfg);
		}
	}

	private static void dropPallet(
			ServerLevel level,
			BlockPos centerPos,
			Direction facing,
			PalletGeometry.Basis basis,
			ServerPlayer dropper,
			HospitalConfig cfg,
			boolean practiceMode
	) {
		PalletBlock.setAllPartsState(level, centerPos, facing, PalletState.DROPPED);
		if (practiceMode) {
			LOBBY_AUTO_RESET_TIMERS.put(centerPos.immutable(), new LobbyResetEntry(level, facing, LOBBY_PALLET_RESET_TICKS));
		}

		double fallbackSide = PalletGeometry.approachSideSign(dropper.getX(), dropper.getZ(), basis);
		broadcastNearby(level, centerPos, new HospitalPayloads.PalletDropAnimPayload(centerPos, cfg.palletDropAnimTicks));
		PlayerAnimBroadcaster.broadcast(dropper, HospitalAnimClips.SURVIVOR_PALLET_DROP, Math.max(5, cfg.palletDropAnimTicks), false);

		double cx = basis.centerX();
		double cy = basis.baseY() + 0.5;
		double cz = basis.centerZ();
		level.playSound(null, cx, cy, cz, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 0.85f, 0.72f);
		level.playSound(null, cx, cy, cz, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0f, 0.60f);
		level.sendParticles(
				new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DARK_OAK_PLANKS.defaultBlockState()),
				cx, basis.baseY() + 0.4, cz, 18, 0.8, 0.25, 0.8, 0.08
		);

		int stunTicks = HospitalConfig.secondsToTicks(cfg.palletStunSeconds);
		int blindnessTicks = HospitalConfig.secondsToTicks(cfg.palletStunBlindnessSeconds);

		// Push overlapping players safely out & apply 1.8x3.0 stun hitbox to Doctor(s)
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(cx, basis.baseY(), cz) > 25.0) {
				continue;
			}
			PlayerRole pRole = HospitalMod.getMatchManager().getRoleManager().getRole(p.getUUID());
			AABB bb = p.getBoundingBox();

			if (!practiceMode && pRole == PlayerRole.DOCTOR && PalletGeometry.isInsideStunBox(
					bb.minX, bb.minY, bb.minZ, bb.maxX, bb.maxY, bb.maxZ,
					basis, cfg.palletStunWidthBlocks, cfg.palletStunLengthBlocks)) {
				// Push Doctor safely outside the solid 1.0-block core (prefer opposite side of dropper if ambiguous)
				PalletGeometry.PushResult push = PalletGeometry.computeSafePushPosition(
						p.getX(), p.getY(), p.getZ(), -fallbackSide, basis
				);
				double targetX = push.pushed() ? push.x() : p.getX();
				double targetY = push.pushed() ? push.y() : p.getY();
				double targetZ = push.pushed() ? push.z() : p.getZ();
				if (push.pushed()) {
					p.teleportTo(level, targetX, targetY, targetZ, p.getYRot(), p.getXRot());
				}
				applyDoctorStun(p, level, targetX, targetZ, stunTicks, blindnessTicks);
			} else {
				PalletGeometry.PushResult push = PalletGeometry.computeSafePushPosition(
						p.getX(), p.getY(), p.getZ(), fallbackSide, basis
				);
				if (push.pushed()) {
					p.teleportTo(level, push.x(), push.y(), push.z(), p.getYRot(), p.getXRot());
				}
			}
		}

		// Optional 40-block / 3.0s red noise circle alert on drop (ACTIVE only)
		if (!practiceMode && cfg.palletLoudNoiseOnDrop) {
			int alertTicks = HospitalConfig.secondsToTicks(cfg.windowLoudNoiseDurationSeconds);
			HospitalPayloads.LoudNoiseAlertPayload alert = new HospitalPayloads.LoudNoiseAlertPayload(
					cx, basis.baseY() + 0.8, cz, alertTicks, "PALLET_DROP"
			);
			MinecraftServer server = level.getServer();
			for (ServerPlayer recipient : server.getPlayerList().getPlayers()) {
				if (recipient.serverLevel() != level) {
					continue;
				}
				PlayerRole recipientRole = HospitalMod.getMatchManager().getRoleManager().getRole(recipient.getUUID());
				double distSq = recipient.distanceToSqr(cx, basis.baseY() + 0.8, cz);
				if (LoudNoiseFilter.shouldNotify(VaultType.FAST, recipientRole, distSq, cfg.windowLoudNoiseRadiusBlocks)) {
					ServerPlayNetworking.send(recipient, alert);
				}
			}
		}
	}

	/**
	 * Public stun entrypoint for external stun sources such as thrown Pebbles (blindnessTicks = 0).
	 */
	public static void applyExternalStun(ServerPlayer doctor, ServerLevel level, int stunTicks, int blindnessTicks) {
		if (doctor == null || level == null || stunTicks <= 0) {
			return;
		}
		applyDoctorStun(doctor, level, doctor.getX(), doctor.getZ(), stunTicks, Math.max(0, blindnessTicks));
	}

	private static void applyDoctorStun(
			ServerPlayer doctor,
			ServerLevel level,
			double lockX,
			double lockZ,
			int stunTicks,
			int blindnessTicks
	) {
		UUID id = doctor.getUUID();
		// Cancel any active vault, attack, or pallet break cleanly
		VaultManager.cancelVault(doctor);
		CombatManager.onDoctorStunned(id);
		DoctorAbilityManager.onDoctorStunned(doctor);
		BreakSession oldBreak = ACTIVE_BREAKS.remove(id);
		if (oldBreak != null) {
			BREAKING_PALLETS.remove(oldBreak.centerPos);
		}

		ACTIVE_STUNS.put(id, new StunSession(id, level, lockX, lockZ, stunTicks));
		SERVER_LOCKED_DOCTORS.add(id);

		doctor.setDeltaMovement(Vec3.ZERO);
		doctor.hurtMarked = true;

		if (blindnessTicks > 0) {
			doctor.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, blindnessTicks, 0, false, false, false));
		}

		ServerPlayNetworking.send(doctor, new HospitalPayloads.PalletLockStatePayload(stunTicks, 0, 0, lockX, lockZ));
		PlayerAnimBroadcaster.broadcast(doctor, HospitalAnimClips.DOCTOR_PALLET_STUN, stunTicks, false);
		level.playSound(null, doctor.getX(), doctor.getY() + 1.0, doctor.getZ(),
				SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.55f, 0.65f);
	}

	private static void startBreak(
			ServerPlayer doctor,
			ServerLevel level,
			BlockPos centerPos,
			Direction facing,
			HospitalConfig cfg
	) {
		UUID id = doctor.getUUID();
		int totalTicks = HospitalConfig.secondsToTicks(cfg.palletBreakSeconds);
		double lockX = doctor.getX();
		double lockZ = doctor.getZ();

		ACTIVE_BREAKS.put(id, new BreakSession(id, level, centerPos.immutable(), facing, lockX, lockZ, totalTicks));
		BREAKING_PALLETS.put(centerPos.immutable(), id);
		SERVER_LOCKED_DOCTORS.add(id);

		doctor.setDeltaMovement(Vec3.ZERO);
		doctor.hurtMarked = true;

		ServerPlayNetworking.send(doctor, new HospitalPayloads.PalletLockStatePayload(0, totalTicks, totalTicks, lockX, lockZ));
		PlayerAnimBroadcaster.broadcast(doctor, HospitalAnimClips.DOCTOR_PALLET_BREAK, totalTicks, false);
		level.playSound(null, centerPos.getX() + 0.5, centerPos.getY() + 0.6, centerPos.getZ() + 0.5,
				SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.9f, 0.70f);
	}

	public static void tick(MinecraftServer server) {
		// Tick lobby practice 5.0s pallet auto-reset even when matchState == LOBBY!
		if (!LOBBY_AUTO_RESET_TIMERS.isEmpty()) {
			Iterator<Map.Entry<BlockPos, LobbyResetEntry>> it = LOBBY_AUTO_RESET_TIMERS.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<BlockPos, LobbyResetEntry> e = it.next();
				LobbyResetEntry entry = e.getValue();
				entry.remainingTicks--;
				if (entry.remainingTicks <= 0) {
					it.remove();
					BlockPos cp = e.getKey();
					if (entry.level.isLoaded(cp) && entry.level.getBlockState(cp).getBlock() instanceof PalletBlock) {
						PalletBlock.setAllPartsState(entry.level, cp, entry.facing, PalletState.UPRIGHT);
					}
				}
			}
		}

		if (HospitalMod.getMatchManager().getState() != MatchState.ACTIVE) {
			if (!ACTIVE_STUNS.isEmpty() || !ACTIVE_BREAKS.isEmpty() || !SERVER_LOCKED_DOCTORS.isEmpty()) {
				resetAll(server);
			}
			return;
		}
		if (!ACTIVE_STUNS.isEmpty()) {
			Iterator<Map.Entry<UUID, StunSession>> it = ACTIVE_STUNS.entrySet().iterator();
			while (it.hasNext()) {
				StunSession s = it.next().getValue();
				ServerPlayer player = server.getPlayerList().getPlayer(s.playerId);
				if (player == null || player.serverLevel() != s.level || !player.isAlive()) {
					it.remove();
					updateServerLockFlag(s.playerId);
					continue;
				}
				s.remainingTicks--;
				pinHorizontally(player, s.lockX, s.lockZ);
				if (s.remainingTicks <= 0) {
					it.remove();
					updateServerLockFlag(s.playerId);
					ServerPlayNetworking.send(player, new HospitalPayloads.PalletLockStatePayload(0, 0, 0, s.lockX, s.lockZ));
				}
			}
		}

		if (!ACTIVE_BREAKS.isEmpty()) {
			Iterator<Map.Entry<UUID, BreakSession>> it = ACTIVE_BREAKS.entrySet().iterator();
			while (it.hasNext()) {
				BreakSession b = it.next().getValue();
				ServerPlayer player = server.getPlayerList().getPlayer(b.playerId);
				if (player == null || player.serverLevel() != b.level || !player.isAlive()) {
					it.remove();
					BREAKING_PALLETS.remove(b.centerPos);
					updateServerLockFlag(b.playerId);
					continue;
				}
				if (!b.level.isLoaded(b.centerPos)
						|| !(b.level.getBlockState(b.centerPos).getBlock() instanceof PalletBlock)
						|| b.level.getBlockState(b.centerPos).getValue(PalletBlock.STATE) != PalletState.DROPPED) {
					it.remove();
					BREAKING_PALLETS.remove(b.centerPos);
					updateServerLockFlag(b.playerId);
					ServerPlayNetworking.send(player, new HospitalPayloads.PalletLockStatePayload(0, 0, 0, b.lockX, b.lockZ));
					PlayerAnimBroadcaster.clear(player);
					continue;
				}

				b.elapsedTicks++;
				pinHorizontally(player, b.lockX, b.lockZ);

				if (b.elapsedTicks == 10 || b.elapsedTicks == 20) {
					double cx = b.centerPos.getX() + 0.5;
					double cy = b.centerPos.getY() + 0.5;
					double cz = b.centerPos.getZ() + 0.5;
					b.level.playSound(null, cx, cy, cz, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.9f, 0.55f + b.elapsedTicks * 0.01f);
					b.level.sendParticles(
							new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DARK_OAK_PLANKS.defaultBlockState()),
							cx, cy, cz, 12, 0.6, 0.3, 0.6, 0.08
					);
				}

				if (b.elapsedTicks >= b.totalTicks) {
					it.remove();
					BREAKING_PALLETS.remove(b.centerPos);
					updateServerLockFlag(b.playerId);
					PalletBlock.setAllPartsState(b.level, b.centerPos, b.facing, PalletState.BROKEN);
					double cx = b.centerPos.getX() + 0.5;
					double cy = b.centerPos.getY() + 0.4;
					double cz = b.centerPos.getZ() + 0.5;
					b.level.playSound(null, cx, cy, cz, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 1.0f, 0.95f);
					b.level.sendParticles(
							new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DARK_OAK_PLANKS.defaultBlockState()),
							cx, cy, cz, 28, 0.9, 0.3, 0.9, 0.14
					);
					ServerPlayNetworking.send(player, new HospitalPayloads.PalletLockStatePayload(0, 0, 0, b.lockX, b.lockZ));
				}
			}
		}
	}

	private static void pinHorizontally(ServerPlayer player, double lockX, double lockZ) {
		double dx = player.getX() - lockX;
		double dz = player.getZ() - lockZ;
		if (dx * dx + dz * dz > 0.0025) {
			player.setPos(lockX, player.getY(), lockZ);
			player.hurtMarked = true;
		}
		Vec3 vel = player.getDeltaMovement();
		if (vel.x != 0.0 || vel.z != 0.0 || vel.y > 0.0) {
			player.setDeltaMovement(0.0, Math.min(0.0, vel.y), 0.0);
			player.hasImpulse = true;
		}
	}

	private static void updateServerLockFlag(UUID playerId) {
		if (!ACTIVE_STUNS.containsKey(playerId) && !ACTIVE_BREAKS.containsKey(playerId)) {
			SERVER_LOCKED_DOCTORS.remove(playerId);
		}
	}

	public static void onPlayerDisconnect(ServerPlayer player) {
		if (player == null) {
			return;
		}
		UUID id = player.getUUID();
		ACTIVE_STUNS.remove(id);
		BreakSession brk = ACTIVE_BREAKS.remove(id);
		if (brk != null) {
			BREAKING_PALLETS.remove(brk.centerPos);
		}
		SERVER_LOCKED_DOCTORS.remove(id);
	}

	public static void onPalletRemoved(BlockPos centerPos) {
		onPalletRemoved(null, centerPos);
	}

	public static void onPalletRemoved(net.minecraft.world.level.Level level, BlockPos centerPos) {
		UUID breaker = BREAKING_PALLETS.remove(centerPos);
		if (breaker != null) {
			ACTIVE_BREAKS.remove(breaker);
			updateServerLockFlag(breaker);
			if (level instanceof ServerLevel sl) {
				ServerPlayer p = sl.getServer().getPlayerList().getPlayer(breaker);
				if (p != null) {
					ServerPlayNetworking.send(p, new HospitalPayloads.PalletLockStatePayload(0, 0, 0, p.getX(), p.getZ()));
					PlayerAnimBroadcaster.clear(p);
				}
			}
		}
	}

	public static void clearServerState() {
		ACTIVE_STUNS.clear();
		ACTIVE_BREAKS.clear();
		BREAKING_PALLETS.clear();
		LOBBY_AUTO_RESET_TIMERS.clear();
		SERVER_LOCKED_DOCTORS.clear();
	}

	public static void resetAll(MinecraftServer server) {
		Set<UUID> cleared = new HashSet<>(SERVER_LOCKED_DOCTORS);
		ACTIVE_STUNS.clear();
		ACTIVE_BREAKS.clear();
		BREAKING_PALLETS.clear();
		LOBBY_AUTO_RESET_TIMERS.clear();
		SERVER_LOCKED_DOCTORS.clear();

		HospitalPayloads.PalletLockStatePayload unlock = new HospitalPayloads.PalletLockStatePayload(0, 0, 0, 0.0, 0.0);
		for (UUID id : cleared) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player != null) {
				player.removeEffect(MobEffects.BLINDNESS);
				ServerPlayNetworking.send(player, unlock);
			}
		}
	}

	private static void broadcastNearby(ServerLevel level, BlockPos center, net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
		double cx = center.getX() + 0.5;
		double cy = center.getY() + 0.5;
		double cz = center.getZ() + 0.5;
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(cx, cy, cz) <= BROADCAST_RANGE_SQ) {
				ServerPlayNetworking.send(p, payload);
			}
		}
	}
}
