package com.hospital.window;

import com.hospital.HospitalMod;
import com.hospital.anim.HospitalAnimClips;
import com.hospital.anim.PlayerAnimBroadcaster;
import com.hospital.block.WindowBlock;
import com.hospital.block.WindowBlockEntity;
import com.hospital.chair.ElectricChairManager;
import com.hospital.combat.CombatManager;
import com.hospital.combat.HealingManager;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.NotificationService;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.doctor.DoctorAbilityManager;
import com.hospital.network.HospitalPayloads;
import com.hospital.pallet.PalletGeometry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative manager for active window vaults, per-player locks,
 * single-occupant window concurrency, and 40m loud noise alerts.
 * Only ticks windows that currently have active lock timers (zero idle cost).
 */
public final class VaultManager {
	private static final double BROADCAST_RANGE_SQ = 48.0 * 48.0;

	private static final Set<UUID> SERVER_ACTIVE_VAULTERS = ConcurrentHashMap.newKeySet();
	private static final Set<UUID> CLIENT_ACTIVE_VAULTERS = ConcurrentHashMap.newKeySet();

	private static final Map<UUID, ActiveVaultSession> ACTIVE_SESSIONS = new HashMap<>();
	private static final Map<BlockPos, UUID> OCCUPIED_WINDOWS = new HashMap<>();
	private static final Map<BlockPos, ServerLevel> WINDOWS_WITH_LOCKS = new HashMap<>();

	private VaultManager() {
	}

	private static final class ActiveVaultSession {
		final UUID playerId;
		final ServerLevel level;
		final BlockPos masterPos;
		final VaultType type;
		final VaultTrajectory.Trajectory trajectory;
		final int totalTicks;
		final boolean isDoctor;
		final boolean practiceMode;
		int elapsedTicks = 0;

		ActiveVaultSession(
				UUID playerId,
				ServerLevel level,
				BlockPos masterPos,
				VaultType type,
				VaultTrajectory.Trajectory trajectory,
				int totalTicks,
				boolean isDoctor,
				boolean practiceMode
		) {
			this.playerId = playerId;
			this.level = level;
			this.masterPos = masterPos;
			this.type = type;
			this.trajectory = trajectory;
			this.totalTicks = Math.max(1, totalTicks);
			this.isDoctor = isDoctor;
			this.practiceMode = practiceMode;
		}
	}

	public static boolean isPlayerVaulting(UUID playerId, boolean isClientSide) {
		return isClientSide ? CLIENT_ACTIVE_VAULTERS.contains(playerId) : SERVER_ACTIVE_VAULTERS.contains(playerId);
	}

	public static boolean isVaulting(UUID playerId) {
		return SERVER_ACTIVE_VAULTERS.contains(playerId);
	}

	public static boolean isObstacleOccupied(BlockPos masterPos) {
		return OCCUPIED_WINDOWS.containsKey(masterPos);
	}

	public static boolean startPalletVault(
			ServerPlayer player,
			BlockPos centerPos,
			Direction facing,
			boolean fast,
			double sideSign
	) {
		if (player == null || centerPos == null) {
			return false;
		}
		UUID playerId = player.getUUID();
		if (ACTIVE_SESSIONS.containsKey(playerId)) {
			return false;
		}
		if (OCCUPIED_WINDOWS.containsKey(centerPos)) {
			NotificationService.sendPrompt(player, "hospital.pallet.occupied");
			return false;
		}
		ServerLevel level = player.serverLevel();
		HospitalConfig cfg = HospitalMod.getConfig();
		PalletGeometry.Basis basis = PalletGeometry.computeBasis(
				centerPos.getX(), centerPos.getY(), centerPos.getZ(), facing
		);
		VaultType type = fast ? VaultType.PALLET_FAST : VaultType.PALLET_SLOW;
		int durationTicks = type.durationTicks(cfg);
		VaultTrajectory.Trajectory trajectory = PalletGeometry.computePalletVaultTrajectory(
				player.getX(), player.getY(), player.getZ(), basis, sideSign
		);

		boolean practiceMode = HospitalMod.getMatchManager().getState() == MatchState.LOBBY;
		ActiveVaultSession session = new ActiveVaultSession(
				playerId, level, centerPos.immutable(), type, trajectory, durationTicks, false, practiceMode
		);
		ACTIVE_SESSIONS.put(playerId, session);
		OCCUPIED_WINDOWS.put(centerPos.immutable(), playerId);
		SERVER_ACTIVE_VAULTERS.add(playerId);

		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		player.hurtMarked = true;

		HospitalPayloads.VaultStartPayload startPayload = new HospitalPayloads.VaultStartPayload(
				playerId,
				centerPos,
				type.name(),
				trajectory.startX(), trajectory.startY(), trajectory.startZ(),
				trajectory.apexX(), trajectory.apexY(), trajectory.apexZ(),
				trajectory.endX(), trajectory.endY(), trajectory.endZ(),
				durationTicks,
				(float) trajectory.exitDirX(),
				(float) trajectory.exitDirZ()
		);
		broadcastNearby(level, centerPos, player, startPayload);
		playVaultSound(level, centerPos, type);
		PlayerAnimBroadcaster.broadcast(player, clipForVaultType(type), durationTicks, false);

		if (!practiceMode && type.isLoud(cfg)) {
			double ax = basis.centerX();
			double ay = centerPos.getY() + 0.8;
			double az = basis.centerZ();
			int alertTicks = HospitalConfig.secondsToTicks(cfg.windowLoudNoiseDurationSeconds);
			HospitalPayloads.LoudNoiseAlertPayload alert = new HospitalPayloads.LoudNoiseAlertPayload(
					ax, ay, az, alertTicks, "PALLET_FAST_VAULT"
			);
			MinecraftServer server = level.getServer();
			for (ServerPlayer recipient : server.getPlayerList().getPlayers()) {
				if (recipient.serverLevel() != level) {
					continue;
				}
				PlayerRole recipientRole = HospitalMod.getMatchManager().getRoleManager().getRole(recipient.getUUID());
				double distSq = recipient.distanceToSqr(ax, ay, az);
				if (LoudNoiseFilter.shouldNotify(type, recipientRole, distSq, cfg.windowLoudNoiseRadiusBlocks)) {
					ServerPlayNetworking.send(recipient, alert);
				}
			}
		}
		return true;
	}

	public static void setClientPlayerVaulting(UUID playerId, boolean vaulting) {
		if (vaulting) {
			CLIENT_ACTIVE_VAULTERS.add(playerId);
		} else {
			CLIENT_ACTIVE_VAULTERS.remove(playerId);
		}
	}

	public static void clearClientVaulting() {
		CLIENT_ACTIVE_VAULTERS.clear();
	}

	public static void handleVaultRequest(ServerPlayer player, HospitalPayloads.VaultRequestPayload payload) {
		if (player == null || payload == null || player.isSpectator() || !player.isAlive()) {
			return;
		}
		UUID playerId = player.getUUID();
		if (ACTIVE_SESSIONS.containsKey(playerId)
				|| com.hospital.pallet.PalletManager.isDoctorLocked(playerId)
				|| CombatManager.isDoctorActionLocked(playerId)
				|| DoctorAbilityManager.isDoctorActionBlocked(playerId)) {
			return;
		}
		PlayerMatchData pData = HospitalMod.getMatchManager().getRoleManager().getData(playerId);
		if (pData.getHealthState() == SurvivorHealthState.ON_CHAIR
				|| pData.getHealthState() == SurvivorHealthState.DEAD
				|| pData.isInVent()) {
			return;
		}
		MatchState matchState = HospitalMod.getMatchManager().getState();
		if (matchState != MatchState.ACTIVE && matchState != MatchState.LOBBY) {
			return;
		}
		boolean practiceMode = (matchState == MatchState.LOBBY);
		if (!practiceMode && player.getServer() != null) {
			HealingManager.interruptForPlayer(player.getServer(), playerId);
			ElectricChairManager.cancelRescueForPlayer(player.getServer(), playerId);
		}
		PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(playerId);
		if (!practiceMode && role == PlayerRole.SPECTATOR) {
			return;
		}
		// In LOBBY practice mode every player vaults as Survivor with zero lock/noise/camera side effects
		PlayerRole effectiveRole = (!practiceMode && role == PlayerRole.DOCTOR) ? PlayerRole.DOCTOR : PlayerRole.SURVIVOR;
		boolean isDoctor = effectiveRole == PlayerRole.DOCTOR;

		// Discharge shock lockout: blocks Survivor window vaults for 1.5s
		if (!practiceMode && !isDoctor && pData.getDischargeBlockTicks() > 0) {
			String secs = String.format(java.util.Locale.ROOT, "%.1f", pData.getDischargeBlockTicks() / 20.0);
			NotificationService.sendPrompt(player, "hospital.discharge.blocked_interact", secs);
			return;
		}

		ServerLevel level = player.serverLevel();
		BlockPos clickedPos = payload.windowPos();
		if (clickedPos == null || !level.isLoaded(clickedPos)) {
			return;
		}
		BlockState state = level.getBlockState(clickedPos);
		if (!(state.getBlock() instanceof WindowBlock)) {
			return;
		}
		BlockPos masterPos = WindowBlock.getMasterPos(clickedPos, state);
		BlockEntity be = level.getBlockEntity(masterPos);
		if (!(be instanceof WindowBlockEntity windowBe)) {
			return;
		}

		// Concurrency: only 1 player per window at a time
		if (OCCUPIED_WINDOWS.containsKey(masterPos)) {
			NotificationService.sendPrompt(player, "hospital.window.occupied");
			return;
		}

		// Per-player lock check (skipped in Lobby practice mode)
		WindowLockTracker tracker = windowBe.getLockTracker();
		if (!practiceMode && tracker.isLocked(playerId)) {
			int secs = Math.max(1, (int) Math.ceil(tracker.getRemainingLockTicks(playerId) / 20.0));
			NotificationService.sendPrompt(player, "hospital.window.blocked_prompt", secs);
			ServerPlayNetworking.send(player, new HospitalPayloads.WindowLockSyncPayload(
					masterPos, tracker.getRemainingLockTicks(playerId), tracker.getVaultCount(playerId)
			));
			return;
		}

		HospitalConfig cfg = HospitalMod.getConfig();
		Direction facing = state.getValue(WindowBlock.FACING);

		VaultClassifier.VaultInput input = new VaultClassifier.VaultInput(
				player.getX(),
				player.getY(),
				player.getZ(),
				masterPos.getX(),
				masterPos.getY(),
				masterPos.getZ(),
				facing,
				effectiveRole,
				payload.ctrlHeld(),
				payload.approachX(),
				payload.approachZ(),
				Math.max(0, Math.min(40, payload.sprintRunUpTicks()))
		);

		VaultClassifier.VaultClassificationResult result = VaultClassifier.classify(input, cfg);
		if (!result.allowed() || result.type() == null) {
			return;
		}

		VaultType type = result.type();
		int durationTicks = type.durationTicks(cfg);
		VaultTrajectory.Trajectory trajectory = VaultTrajectory.compute(
				player.getX(),
				player.getY(),
				player.getZ(),
				masterPos.getX(),
				masterPos.getY(),
				masterPos.getZ(),
				facing,
				result.sideSign(),
				isDoctor
		);

		ActiveVaultSession session = new ActiveVaultSession(
				playerId, level, masterPos, type, trajectory, durationTicks, isDoctor, practiceMode
		);
		ACTIVE_SESSIONS.put(playerId, session);
		OCCUPIED_WINDOWS.put(masterPos, playerId);
		SERVER_ACTIVE_VAULTERS.add(playerId);

		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		player.hurtMarked = true;

		HospitalPayloads.VaultStartPayload startPayload = new HospitalPayloads.VaultStartPayload(
				playerId,
				masterPos,
				type.name(),
				trajectory.startX(), trajectory.startY(), trajectory.startZ(),
				trajectory.apexX(), trajectory.apexY(), trajectory.apexZ(),
				trajectory.endX(), trajectory.endY(), trajectory.endZ(),
				durationTicks,
				(float) trajectory.exitDirX(),
				(float) trajectory.exitDirZ()
		);

		broadcastNearby(level, masterPos, player, startPayload);
		playVaultSound(level, masterPos, type);
		PlayerAnimBroadcaster.broadcast(player, clipForVaultType(type), durationTicks, false);

		// Dispatch 40m red noise circle/aura alert to Doctor(s) on FAST/MEDIUM vaults (ACTIVE only)
		if (!practiceMode && type.isLoud(cfg)) {
			VaultClassifier.Basis basis = VaultClassifier.computeBasis(
					masterPos.getX(), masterPos.getY(), masterPos.getZ(), facing
			);
			double ax = basis.centerX();
			double ay = masterPos.getY() + 0.8;
			double az = basis.centerZ();
			int alertTicks = HospitalConfig.secondsToTicks(cfg.windowLoudNoiseDurationSeconds);
			HospitalPayloads.LoudNoiseAlertPayload alert = new HospitalPayloads.LoudNoiseAlertPayload(
					ax, ay, az, alertTicks, "WINDOW_VAULT"
			);
			MinecraftServer server = level.getServer();
			for (ServerPlayer recipient : server.getPlayerList().getPlayers()) {
				if (recipient.serverLevel() != level) {
					continue;
				}
				PlayerRole recipientRole = HospitalMod.getMatchManager().getRoleManager().getRole(recipient.getUUID());
				double distSq = recipient.distanceToSqr(ax, ay, az);
				if (LoudNoiseFilter.shouldNotify(type, recipientRole, distSq, cfg.windowLoudNoiseRadiusBlocks)) {
					ServerPlayNetworking.send(recipient, alert);
				}
			}
		}
	}

	public static void tick(MinecraftServer server) {
		if (!ACTIVE_SESSIONS.isEmpty()) {
			Iterator<Map.Entry<UUID, ActiveVaultSession>> it = ACTIVE_SESSIONS.entrySet().iterator();
			while (it.hasNext()) {
				ActiveVaultSession session = it.next().getValue();
				ServerPlayer player = server.getPlayerList().getPlayer(session.playerId);
				if (player == null || player.serverLevel() != session.level || !player.isAlive()) {
					it.remove();
					OCCUPIED_WINDOWS.remove(session.masterPos);
					SERVER_ACTIVE_VAULTERS.remove(session.playerId);
					continue;
				}

				session.elapsedTicks++;
				double rawT = Math.min(1.0, session.elapsedTicks / (double) session.totalTicks);
				double easedT = session.type.isFastMomentum()
						? rawT
						: (rawT * rawT * (3.0 - 2.0 * rawT));
				VaultTrajectory.Point3 p = session.trajectory.sample(easedT);
				player.setPos(p.x(), p.y(), p.z());
				player.setDeltaMovement(Vec3.ZERO);
				player.resetFallDistance();
				player.hasImpulse = true;

				if (session.elapsedTicks >= session.totalTicks) {
					it.remove();
					finishVault(player, session, true);
				}
			}
		}

		if (!WINDOWS_WITH_LOCKS.isEmpty()) {
			Iterator<Map.Entry<BlockPos, ServerLevel>> it = WINDOWS_WITH_LOCKS.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<BlockPos, ServerLevel> entry = it.next();
				BlockPos masterPos = entry.getKey();
				ServerLevel level = entry.getValue();
				if (!level.isLoaded(masterPos)) {
					continue;
				}
				BlockEntity be = level.getBlockEntity(masterPos);
				if (!(be instanceof WindowBlockEntity windowBe)) {
					it.remove();
					continue;
				}
				WindowLockTracker tracker = windowBe.getLockTracker();
				List<UUID> expired = tracker.tick();
				for (UUID unlockedId : expired) {
					ServerPlayer unlocked = server.getPlayerList().getPlayer(unlockedId);
					if (unlocked != null) {
						ServerPlayNetworking.send(unlocked,
								new HospitalPayloads.WindowLockSyncPayload(masterPos, 0, 0));
					}
				}
				if (!tracker.hasActiveLocks()) {
					it.remove();
				}
			}
		}
	}

	private static void finishVault(ServerPlayer player, ActiveVaultSession session, boolean completed) {
		OCCUPIED_WINDOWS.remove(session.masterPos);
		SERVER_ACTIVE_VAULTERS.remove(session.playerId);

		double finalX = completed ? session.trajectory.endX() : player.getX();
		double finalY = completed ? session.trajectory.endY() : player.getY();
		double finalZ = completed ? session.trajectory.endZ() : player.getZ();
		if (completed) {
			player.setPos(finalX, finalY, finalZ);
			player.teleportTo(session.level, finalX, finalY, finalZ, player.getYRot(), player.getXRot());
		}

		boolean preserveSprint = completed && session.type.isFastMomentum();
		HospitalPayloads.VaultEndPayload endPayload = new HospitalPayloads.VaultEndPayload(
				session.playerId,
				finalX, finalY, finalZ,
				preserveSprint,
				(float) session.trajectory.exitDirX(),
				(float) session.trajectory.exitDirZ()
		);
		broadcastNearby(session.level, session.masterPos, player, endPayload);

		if (completed && !session.practiceMode && session.level.isLoaded(session.masterPos)) {
			BlockEntity be = session.level.getBlockEntity(session.masterPos);
			if (be instanceof WindowBlockEntity windowBe) {
				HospitalConfig cfg = HospitalMod.getConfig();
				WindowLockTracker.LockUpdate update =
						windowBe.getLockTracker().recordCompletedVault(session.playerId, session.isDoctor, cfg);
				ServerPlayNetworking.send(player, new HospitalPayloads.WindowLockSyncPayload(
						session.masterPos, update.lockTicksRemaining(), update.vaultCount()
				));
				if (update.justLocked()) {
					WINDOWS_WITH_LOCKS.put(session.masterPos.immutable(), session.level);
					int secs = Math.max(1, (int) Math.ceil(update.lockTicksRemaining() / 20.0));
					NotificationService.sendPrompt(player, "hospital.window.just_locked", secs);
				}
			}
		}
	}

	/**
	 * Phase 3 hook: cleanly cancels an active vault (e.g., on Doctor hit / electric chair teleport).
	 */
	public static void cancelVault(ServerPlayer player) {
		if (player == null) {
			return;
		}
		ActiveVaultSession session = ACTIVE_SESSIONS.remove(player.getUUID());
		if (session != null) {
			finishVault(player, session, false);
			PlayerAnimBroadcaster.clear(player);
		} else {
			SERVER_ACTIVE_VAULTERS.remove(player.getUUID());
		}
	}

	public static void onPlayerDisconnect(ServerPlayer player) {
		if (player == null) {
			return;
		}
		ActiveVaultSession session = ACTIVE_SESSIONS.remove(player.getUUID());
		if (session != null) {
			OCCUPIED_WINDOWS.remove(session.masterPos);
		}
		SERVER_ACTIVE_VAULTERS.remove(player.getUUID());
	}

	public static void onWindowRemoved(BlockPos masterPos) {
		onObstacleRemoved(masterPos);
	}

	public static void onObstacleRemoved(BlockPos masterPos) {
		UUID occupier = OCCUPIED_WINDOWS.remove(masterPos);
		if (occupier != null) {
			ACTIVE_SESSIONS.remove(occupier);
			SERVER_ACTIVE_VAULTERS.remove(occupier);
		}
		WINDOWS_WITH_LOCKS.remove(masterPos);
	}

	public static void clearServerState() {
		ACTIVE_SESSIONS.clear();
		OCCUPIED_WINDOWS.clear();
		SERVER_ACTIVE_VAULTERS.clear();
		WINDOWS_WITH_LOCKS.clear();
	}

	public static void resetAll(MinecraftServer server) {
		Set<UUID> cancelled = new HashSet<>(ACTIVE_SESSIONS.keySet());
		ACTIVE_SESSIONS.clear();
		OCCUPIED_WINDOWS.clear();
		SERVER_ACTIVE_VAULTERS.clear();
		WINDOWS_WITH_LOCKS.clear();

		HospitalPayloads.ClearWindowLocksPayload clearLocks = new HospitalPayloads.ClearWindowLocksPayload();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(player, clearLocks);
			if (cancelled.contains(player.getUUID())) {
				ServerPlayNetworking.send(player, new HospitalPayloads.VaultEndPayload(
						player.getUUID(), player.getX(), player.getY(), player.getZ(), false, 0.0f, 0.0f
				));
			}
		}
	}

	private static void broadcastNearby(ServerLevel level, BlockPos center, ServerPlayer owner, net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
		double cx = center.getX() + 0.5;
		double cy = center.getY() + 0.5;
		double cz = center.getZ() + 0.5;
		for (ServerPlayer p : level.players()) {
			if (p == owner || p.distanceToSqr(cx, cy, cz) <= BROADCAST_RANGE_SQ) {
				ServerPlayNetworking.send(p, payload);
			}
		}
	}

	private static void playVaultSound(ServerLevel level, BlockPos pos, VaultType type) {
		double x = pos.getX() + 0.5;
		double y = pos.getY() + 0.8;
		double z = pos.getZ() + 0.5;
		switch (type) {
			case FAST, PALLET_FAST -> {
				level.playSound(null, x, y, z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.55f, 1.35f);
				level.playSound(null, x, y, z, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.70f, 0.90f);
			}
			case MEDIUM -> level.playSound(null, x, y, z, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.65f, 0.80f);
			case SLOW, PALLET_SLOW -> level.playSound(null, x, y, z, SoundEvents.WOOL_STEP, SoundSource.PLAYERS, 0.25f, 0.85f);
			case DOCTOR -> level.playSound(null, x, y, z, SoundEvents.STONE_STEP, SoundSource.PLAYERS, 0.55f, 0.65f);
		}
	}

	private static String clipForVaultType(VaultType type) {
		return switch (type) {
			case DOCTOR -> HospitalAnimClips.DOCTOR_VAULT_WINDOW;
			case FAST -> HospitalAnimClips.SURVIVOR_VAULT_WINDOW_FAST;
			case MEDIUM -> HospitalAnimClips.SURVIVOR_VAULT_WINDOW_MEDIUM;
			case SLOW -> HospitalAnimClips.SURVIVOR_VAULT_WINDOW_SLOW;
			case PALLET_FAST -> HospitalAnimClips.SURVIVOR_PALLET_VAULT_FAST;
			case PALLET_SLOW -> HospitalAnimClips.SURVIVOR_PALLET_VAULT_SLOW;
		};
	}
}
