package com.hospital.combat;

import com.hospital.HospitalMod;
import com.hospital.anim.HospitalAnimClips;
import com.hospital.anim.PlayerAnimBroadcaster;
import com.hospital.block.PalletBlock;
import com.hospital.block.WindowBlock;
import com.hospital.chair.ElectricChairManager;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.doctor.DoctorAbilityManager;
import com.hospital.network.HospitalPayloads;
import com.hospital.pallet.PalletManager;
import com.hospital.pallet.PalletState;
import com.hospital.window.VaultManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative Scalpel lunge attack manager with strict anti-spam state machine:
 * IDLE -> LUNGE (6t / 2.0b) -> HIT_LOCK (2.5s full stop) | MISS_RECOVERY (0.7s -80% slow) -> IDLE
 * Guarantees single closest-Survivor hit detection and permits hits through windows/dropped pallets.
 */
public final class CombatManager {
	private static final Map<UUID, DoctorCombatSession> SESSIONS = new HashMap<>();
	private static final Set<UUID> ACTION_LOCKED_DOCTORS = ConcurrentHashMap.newKeySet();
	private static final BlockPos.MutableBlockPos LOS_POS = new BlockPos.MutableBlockPos();

	private CombatManager() {
	}

	private static final class DoctorCombatSession {
		final UUID doctorId;
		final ServerLevel level;
		DoctorAttackState state = DoctorAttackState.IDLE;
		int remainingTicks = 0;
		double lockX = 0.0;
		double lockZ = 0.0;
		double lungeSpeedPerTick = 0.33;

		DoctorCombatSession(UUID doctorId, ServerLevel level) {
			this.doctorId = doctorId;
			this.level = level;
		}
	}

	public static DoctorAttackState getAttackState(UUID doctorId) {
		DoctorCombatSession s = SESSIONS.get(doctorId);
		return s == null ? DoctorAttackState.IDLE : s.state;
	}

	public static boolean isDoctorActionLocked(UUID doctorId) {
		return ACTION_LOCKED_DOCTORS.contains(doctorId);
	}

	public static boolean shouldSuppressVanillaDamage(ServerPlayer attacker) {
		if (attacker == null) {
			return false;
		}
		return HospitalMod.getMatchManager().getState() == MatchState.ACTIVE;
	}

	public static void handleAttackRequest(ServerPlayer doctor) {
		if (doctor == null || !doctor.isAlive() || doctor.isSpectator()) {
			return;
		}
		UUID id = doctor.getUUID();
		MatchState matchState = HospitalMod.getMatchManager().getState();
		PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(id);
		if (matchState != MatchState.ACTIVE || role != PlayerRole.DOCTOR) {
			return;
		}

		PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(id);
		DoctorAttackState currentState = getAttackState(id);
		if (!AttackHitDetector.canStartAttack(
				currentState,
				PalletManager.isDoctorLocked(id) || DoctorAbilityManager.isDoctorActionBlocked(id),
				VaultManager.isVaulting(id),
				data.isInVent())) {
			return;
		}

		HospitalConfig cfg = HospitalMod.getConfig();
		int lungeTicks = Math.max(1, cfg.lungeDurationTicks);

		DoctorCombatSession session = new DoctorCombatSession(id, doctor.serverLevel());
		session.state = DoctorAttackState.LUNGE;
		session.remainingTicks = lungeTicks;
		session.lungeSpeedPerTick = cfg.lungeDistanceBlocks / (double) lungeTicks;
		SESSIONS.put(id, session);
		ACTION_LOCKED_DOCTORS.add(id);

		doctor.serverLevel().playSound(null, doctor.getX(), doctor.getY() + 1.2, doctor.getZ(),
				SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8f, 0.85f);
		ServerPlayNetworking.send(doctor, new HospitalPayloads.DoctorAttackStatePayload("LUNGE", lungeTicks));
		PlayerAnimBroadcaster.broadcast(doctor, HospitalAnimClips.DOCTOR_ATTACK_LUNGE, lungeTicks + 2, false);
	}

	public static void reanchorHitLock(UUID doctorId, double newX, double newZ) {
		DoctorCombatSession s = SESSIONS.get(doctorId);
		if (s != null && s.state == DoctorAttackState.HIT_LOCK) {
			s.lockX = newX;
			s.lockZ = newZ;
		}
	}

	public static void onDoctorStunned(UUID doctorId) {
		DoctorCombatSession removed = SESSIONS.remove(doctorId);
		ACTION_LOCKED_DOCTORS.remove(doctorId);
		if (removed != null && removed.level != null) {
			ServerPlayer doctor = removed.level.getServer().getPlayerList().getPlayer(doctorId);
			if (doctor != null) {
				ServerPlayNetworking.send(doctor, new HospitalPayloads.DoctorAttackStatePayload("IDLE", 0));
			}
		}
	}

	public static void tick(MinecraftServer server) {
		if (SESSIONS.isEmpty()) {
			return;
		}
		HospitalConfig cfg = HospitalMod.getConfig();
		Iterator<Map.Entry<UUID, DoctorCombatSession>> it = SESSIONS.entrySet().iterator();
		while (it.hasNext()) {
			DoctorCombatSession s = it.next().getValue();
			ServerPlayer doctor = server.getPlayerList().getPlayer(s.doctorId);
			if (doctor == null || doctor.serverLevel() != s.level || !doctor.isAlive()) {
				it.remove();
				ACTION_LOCKED_DOCTORS.remove(s.doctorId);
				continue;
			}

			if (s.state == DoctorAttackState.LUNGE) {
				Vec3 look = doctor.getLookAngle();
				double len = Math.hypot(look.x, look.z);
				double dirX = len > 1e-6 ? look.x / len : 0.0;
				double dirZ = len > 1e-6 ? look.z / len : 1.0;

				double vy = Math.min(0.0, doctor.getDeltaMovement().y);
				doctor.setDeltaMovement(dirX * s.lungeSpeedPerTick, vy, dirZ * s.lungeSpeedPerTick);
				doctor.hurtMarked = true;
				doctor.hasImpulse = true;

				// Check single closest eligible Survivor hit
				ServerPlayer hitVictim = findHitVictim(server, s.level, doctor, dirX, dirZ);
				if (hitVictim != null) {
					applyHit(server, doctor, hitVictim, s, cfg);
					continue;
				}

				s.remainingTicks--;
				if (s.remainingTicks <= 0) {
					int missTicks = HospitalConfig.secondsToTicks(cfg.doctorMissSlowSeconds);
					s.state = DoctorAttackState.MISS_RECOVERY;
					s.remainingTicks = missTicks;
					ACTION_LOCKED_DOCTORS.remove(s.doctorId); // slow only, no hard stop on miss
					doctor.setDeltaMovement(Vec3.ZERO);
					doctor.hurtMarked = true;
					ServerPlayNetworking.send(doctor, new HospitalPayloads.DoctorAttackStatePayload("MISS_RECOVERY", missTicks));
					PlayerAnimBroadcaster.broadcast(doctor, HospitalAnimClips.DOCTOR_ATTACK_MISS_RECOVERY, missTicks, false);
				}
			} else if (s.state == DoctorAttackState.HIT_LOCK) {
				pinHorizontally(doctor, s.lockX, s.lockZ);
				s.remainingTicks--;
				if (s.remainingTicks <= 0) {
					it.remove();
					ACTION_LOCKED_DOCTORS.remove(s.doctorId);
					ServerPlayNetworking.send(doctor, new HospitalPayloads.DoctorAttackStatePayload("IDLE", 0));
				}
			} else if (s.state == DoctorAttackState.MISS_RECOVERY) {
				s.remainingTicks--;
				if (s.remainingTicks <= 0) {
					it.remove();
					ACTION_LOCKED_DOCTORS.remove(s.doctorId);
					ServerPlayNetworking.send(doctor, new HospitalPayloads.DoctorAttackStatePayload("IDLE", 0));
				}
			}
		}
	}

	private static ServerPlayer findHitVictim(
			MinecraftServer server,
			ServerLevel level,
			ServerPlayer doctor,
			double dirX,
			double dirZ
	) {
		List<AttackHitDetector.TargetCandidate> candidates = new ArrayList<>(4);
		for (ServerPlayer other : level.players()) {
			if (other == doctor || !other.isAlive() || other.isSpectator()) {
				continue;
			}
			PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(other.getUUID());
			if (role != PlayerRole.SURVIVOR) {
				continue;
			}
			PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(other.getUUID());
			SurvivorHealthState hs = data.getHealthState();
			boolean eligible = (hs == SurvivorHealthState.HEALTHY || hs == SurvivorHealthState.INJURED)
					&& data.getInvulnerabilityTicks() <= 0
					&& !data.isInVent()
					&& !com.hospital.escape.helicopter.HelicopterManager.isPlayerInHelicopter(other.getUUID());
			boolean los = hasCombatLineOfSight(level, doctor, other);
			candidates.add(new AttackHitDetector.TargetCandidate(
					other.getUUID(), other.getX(), other.getY(), other.getZ(), eligible, los
			));
		}

		HospitalConfig cfg = HospitalMod.getConfig();
		AttackHitDetector.TargetCandidate hit = AttackHitDetector.findClosestTarget(
				doctor.getX(), doctor.getY(), doctor.getZ(),
				dirX, dirZ,
				cfg.lungeForwardReachBlocks,
				cfg.lungeHalfWidthBlocks,
				candidates
		);
		return hit == null ? null : server.getPlayerList().getPlayer(hit.id());
	}

	/**
	 * Line-of-sight check that allows DbD-style hits over WindowBlock and DROPPED PalletBlock,
	 * while solid opaque walls cleanly block hits.
	 */
	private static boolean hasCombatLineOfSight(ServerLevel level, ServerPlayer doctor, ServerPlayer target) {
		double sx = doctor.getX();
		double sy = doctor.getY() + 1.1;
		double sz = doctor.getZ();
		double tx = target.getX();
		double ty = target.getY() + 1.0;
		double tz = target.getZ();

		int steps = 8;
		for (int i = 1; i < steps; i++) {
			double t = i / (double) steps;
			LOS_POS.set(sx + (tx - sx) * t, sy + (ty - sy) * t, sz + (tz - sz) * t);
			if (!level.isLoaded(LOS_POS)) {
				return false;
			}
			BlockState state = level.getBlockState(LOS_POS);
			if (state.isAir()
					|| state.getBlock() instanceof WindowBlock
					|| state.getBlock() instanceof PalletBlock) {
				continue;
			}
			// Block hits through solid walls, closed doors (Locked/Elevator), Garage Gates, Sewer Barriers & glass partitions
			if (state.isSolidRender(level, LOS_POS) || !state.getCollisionShape(level, LOS_POS).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	private static void applyHit(
			MinecraftServer server,
			ServerPlayer doctor,
			ServerPlayer victim,
			DoctorCombatSession session,
			HospitalConfig cfg
	) {
		// Cancel victim's active vault, healing, rescue, or objective holds
		VaultManager.cancelVault(victim);
		HealingManager.interruptForPlayer(server, victim.getUUID());
		ElectricChairManager.cancelRescueForPlayer(server, victim.getUUID());
		com.hospital.escape.helicopter.HelicopterManager.cancelInstallForPlayer(server, victim.getUUID());
		com.hospital.escape.sewer.SewerManager.cancelHoldForPlayer(server, victim.getUUID());

		int lockTicks = HospitalConfig.secondsToTicks(cfg.doctorHitLockSeconds);
		session.state = DoctorAttackState.HIT_LOCK;
		session.remainingTicks = lockTicks;
		session.lockX = doctor.getX();
		session.lockZ = doctor.getZ();
		ACTION_LOCKED_DOCTORS.add(session.doctorId);

		doctor.setDeltaMovement(Vec3.ZERO);
		doctor.hurtMarked = true;
		ServerPlayNetworking.send(doctor, new HospitalPayloads.DoctorAttackStatePayload("HIT_LOCK", lockTicks));
		PlayerAnimBroadcaster.broadcast(doctor, HospitalAnimClips.DOCTOR_ATTACK_HIT_LOCK, lockTicks, false);

		ServerLevel level = victim.serverLevel();
		level.playSound(null, victim.getX(), victim.getY() + 1.0, victim.getZ(),
				SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0f, 0.85f);
		level.sendParticles(
				new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
				victim.getX(), victim.getY() + 1.0, victim.getZ(),
				18, 0.35, 0.45, 0.35, 0.12
		);

		PlayerMatchData victimData = HospitalMod.getMatchManager().getRoleManager().getData(victim.getUUID());
		if (victimData.getHealthState() == SurvivorHealthState.HEALTHY) {
			victimData.setHealthState(SurvivorHealthState.INJURED);
			victimData.setPostHitBoostTicks(HospitalConfig.secondsToTicks(cfg.survivorHitBoostSeconds));
			victimData.setBloodEmitCooldownTicks(6);
			victimData.setGroanCooldownTicks(60);
			level.playSound(null, victim.getX(), victim.getY() + 1.1, victim.getZ(),
					SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 0.9f, 0.9f);
			PlayerAnimBroadcaster.broadcast(victim, HospitalAnimClips.SURVIVOR_HIT_FLINCH, 8, false);
			syncHealthState(server, victim);
		} else if (victimData.getHealthState() == SurvivorHealthState.INJURED) {
			victimData.setHealProgressTicks(0);
			ElectricChairManager.captureSurvivor(server, victim);
		}
	}

	public static void applyDischargeHealthyHit(MinecraftServer server, ServerPlayer victim, HospitalConfig cfg) {
		VaultManager.cancelVault(victim);
		HealingManager.interruptForPlayer(server, victim.getUUID());
		ElectricChairManager.cancelRescueForPlayer(server, victim.getUUID());
		com.hospital.escape.helicopter.HelicopterManager.cancelInstallForPlayer(server, victim.getUUID());
		com.hospital.escape.sewer.SewerManager.cancelHoldForPlayer(server, victim.getUUID());

		PlayerMatchData victimData = HospitalMod.getMatchManager().getRoleManager().getData(victim.getUUID());
		if (victimData.getHealthState() != SurvivorHealthState.HEALTHY) {
			return;
		}
		victimData.setHealthState(SurvivorHealthState.INJURED);
		victimData.setPostHitBoostTicks(HospitalConfig.secondsToTicks(cfg.survivorHitBoostSeconds));
		victimData.setBloodEmitCooldownTicks(6);
		victimData.setGroanCooldownTicks(60);
		victim.serverLevel().playSound(null, victim.getX(), victim.getY() + 1.1, victim.getZ(),
				SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 0.9f, 0.9f);
		PlayerAnimBroadcaster.broadcast(victim, HospitalAnimClips.SURVIVOR_HIT_FLINCH, 8, false);
		syncHealthState(server, victim);
	}

	public static void syncHealthState(MinecraftServer server, ServerPlayer player) {
		PlayerMatchData d = HospitalMod.getMatchManager().getRoleManager().getData(player.getUUID());
		int healTotal = HospitalConfig.secondsToTicks(HospitalMod.getConfig().healDurationSeconds);
		HospitalPayloads.SyncHealthStatePayload payload = new HospitalPayloads.SyncHealthStatePayload(
				player.getUUID(),
				d.getHealthState().name(),
				d.getChairStages(),
				d.getStageTimerTicks(),
				d.getInvulnerabilityTicks(),
				d.getHealProgressTicks(),
				healTotal
		);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, payload);
		}
		HospitalMod.getMatchManager().getRoleManager().syncRosterToAll(server);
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

	public static void onPlayerDisconnect(ServerPlayer player) {
		if (player == null) {
			return;
		}
		SESSIONS.remove(player.getUUID());
		ACTION_LOCKED_DOCTORS.remove(player.getUUID());
	}

	public static void clearServerState() {
		SESSIONS.clear();
		ACTION_LOCKED_DOCTORS.clear();
	}

	public static void resetAll(MinecraftServer server) {
		SESSIONS.clear();
		ACTION_LOCKED_DOCTORS.clear();
		HospitalPayloads.DoctorAttackStatePayload idle = new HospitalPayloads.DoctorAttackStatePayload("IDLE", 0);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, idle);
			syncHealthState(server, p);
		}
	}
}
