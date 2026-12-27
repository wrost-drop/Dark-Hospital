package com.hospital.doctor;

import com.hospital.HospitalMod;
import com.hospital.anim.HospitalAnimClips;
import com.hospital.anim.PlayerAnimBroadcaster;
import com.hospital.block.PalletBlock;
import com.hospital.block.WindowBlock;
import com.hospital.combat.CombatManager;
import com.hospital.combat.DoctorAttackState;
import com.hospital.config.HospitalConfig;
import com.hospital.core.FloorDetector;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.ScreamZone;
import com.hospital.core.SurvivorHealthState;
import com.hospital.network.HospitalPayloads;
import com.hospital.pallet.PalletManager;
import com.hospital.sound.ModSounds;
import com.hospital.window.VaultManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Role-bound Doctor Ability Manager:
 * - Discharge (RMB hold 1.0s, -15% slow, early cancel 0.5s slow / 0 CD, post-fire 0.8s slow,
 *   5.0x1.4 floor corridor, 1 closest Survivor hit, HEALTHY -> INJURED + 3s boost + 12s CD,
 *   INJURED -> -30% slow for 2s + 6s CD, miss -> 6s CD).
 * - Wailing Scream (Left Ctrl hold 3.0s, -30% slow, auto-fires at 3.0s, early cancel 0 CD,
 *   40s CD, grouped LOWER_ZONE/UPPER_ZONE wave, skips ON_CHAIR/DEAD Survivors,
 *   reveals red aura 2.0s + loud noise alert 3.0s).
 */
public final class DoctorAbilityManager {
	public static final String ABILITY_DISCHARGE = "DISCHARGE";
	public static final String ABILITY_WAILING_SCREAM = "WAILING_SCREAM";
	public static final int AURA_RED_RGB = 0xE62828;
	private static final double WAVE_BROADCAST_RANGE_SQ = 48.0 * 48.0;

	private static final Map<UUID, AbilitySession> SESSIONS = new HashMap<>();
	private static final Set<UUID> ACTION_BLOCKED_DOCTORS = ConcurrentHashMap.newKeySet();

	private DoctorAbilityManager() {
	}

	public static final class AbilitySession {
		DoctorAbilityState state = DoctorAbilityState.IDLE;
		int chargeTicks = 0;
		int chargeMaxTicks = 1;
		int slowRecoveryTicks = 0;
		int dischargeCdTicks = 0;
		int dischargeCdMaxTicks = 120;
		int screamCdTicks = 0;
		int screamCdMaxTicks = 800;
		boolean screamAutoFiredWaitRelease = false;
		int syncTicker = 0;
	}

	public static boolean isDoctorActionBlocked(UUID doctorId) {
		return ACTION_BLOCKED_DOCTORS.contains(doctorId);
	}

	public static DoctorAbilityState getState(UUID doctorId) {
		AbilitySession s = SESSIONS.get(doctorId);
		return s == null ? DoctorAbilityState.IDLE : s.state;
	}

	public static double getMovementSlowFraction(UUID doctorId) {
		AbilitySession s = SESSIONS.get(doctorId);
		if (s == null) {
			return 0.0;
		}
		HospitalConfig cfg = HospitalMod.getConfig();
		return switch (s.state) {
			case CHARGING_DISCHARGE, DISCHARGE_CANCEL_SLOW, DISCHARGE_POST_SLOW -> cfg.dischargeChargeSlowFraction;
			case CHARGING_SCREAM -> cfg.wailingScreamChargeSlowFraction;
			case IDLE -> 0.0;
		};
	}

	public static boolean canStartAbility(
			DoctorAbilityState currentState,
			int cooldownTicks,
			boolean palletLocked,
			boolean vaulting,
			boolean inVent,
			DoctorAttackState attackState
	) {
		return currentState == DoctorAbilityState.IDLE
				&& cooldownTicks <= 0
				&& !palletLocked
				&& !vaulting
				&& !inVent
				&& attackState == DoctorAttackState.IDLE;
	}

	public static void handleInput(ServerPlayer doctor, String abilityId, boolean holding) {
		if (doctor == null || !doctor.isAlive() || doctor.isSpectator() || abilityId == null) {
			return;
		}
		if (HospitalMod.getMatchManager().getState() != com.hospital.core.MatchState.ACTIVE) {
			return;
		}
		UUID id = doctor.getUUID();
		PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(id);
		if (role != PlayerRole.DOCTOR) {
			return;
		}
		AbilitySession s = SESSIONS.computeIfAbsent(id, k -> new AbilitySession());
		HospitalConfig cfg = HospitalMod.getConfig();
		PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(id);

		if (ABILITY_DISCHARGE.equalsIgnoreCase(abilityId)) {
			if (holding) {
				if (canStartAbility(
						s.state, s.dischargeCdTicks,
						PalletManager.isDoctorLocked(id),
						VaultManager.isVaulting(id),
						data.isInVent(),
						CombatManager.getAttackState(id))) {
					s.state = DoctorAbilityState.CHARGING_DISCHARGE;
					s.chargeTicks = 0;
					s.chargeMaxTicks = HospitalConfig.secondsToTicks(cfg.dischargeChargeSeconds);
					s.slowRecoveryTicks = 0;
					ACTION_BLOCKED_DOCTORS.add(id);
					doctor.serverLevel().playSound(null, doctor.getX(), doctor.getY() + 1.4, doctor.getZ(),
							ModSounds.DISCHARGE_CHARGE, SoundSource.PLAYERS, 0.7f, 1.35f);
					syncState(doctor, s, "");
					PlayerAnimBroadcaster.broadcast(doctor, HospitalAnimClips.DOCTOR_DISCHARGE_CHARGE, 0, true);
				}
			} else if (s.state == DoctorAbilityState.CHARGING_DISCHARGE) {
				if (s.chargeTicks < s.chargeMaxTicks) {
					// Early release -> cancel with NO cooldown, persist -15% slow for 0.5s
					int cancelTicks = HospitalConfig.secondsToTicks(cfg.dischargeCancelSlowSeconds);
					if (cancelTicks > 0) {
						s.state = DoctorAbilityState.DISCHARGE_CANCEL_SLOW;
						s.slowRecoveryTicks = cancelTicks;
					} else {
						s.state = DoctorAbilityState.IDLE;
						s.slowRecoveryTicks = 0;
					}
					s.chargeTicks = 0;
					updateBlockedFlag(id, s);
					syncState(doctor, s, "");
					PlayerAnimBroadcaster.clear(doctor);
				} else {
					// Full release -> fire Discharge, persist -15% slow for 0.8s
					fireDischarge(doctor.getServer(), doctor, s, cfg);
					int postTicks = HospitalConfig.secondsToTicks(cfg.dischargePostFireSlowSeconds);
					if (postTicks > 0) {
						s.state = DoctorAbilityState.DISCHARGE_POST_SLOW;
						s.slowRecoveryTicks = postTicks;
					} else {
						s.state = DoctorAbilityState.IDLE;
						s.slowRecoveryTicks = 0;
					}
					s.chargeTicks = 0;
					updateBlockedFlag(id, s);
					syncState(doctor, s, "");
				}
			}
		} else if (ABILITY_WAILING_SCREAM.equalsIgnoreCase(abilityId)) {
			if (holding) {
				if (!s.screamAutoFiredWaitRelease && canStartAbility(
						s.state, s.screamCdTicks,
						PalletManager.isDoctorLocked(id),
						VaultManager.isVaulting(id),
						data.isInVent(),
						CombatManager.getAttackState(id))) {
					s.state = DoctorAbilityState.CHARGING_SCREAM;
					s.chargeTicks = 0;
					s.chargeMaxTicks = HospitalConfig.secondsToTicks(cfg.wailingScreamChargeSeconds);
					s.slowRecoveryTicks = 0;
					ACTION_BLOCKED_DOCTORS.add(id);
					doctor.serverLevel().playSound(null, doctor.getX(), doctor.getY() + 1.5, doctor.getZ(),
							ModSounds.SCREAM_CHARGE, SoundSource.PLAYERS, 0.8f, 0.85f);
					syncState(doctor, s, "");
					PlayerAnimBroadcaster.broadcast(doctor, HospitalAnimClips.DOCTOR_SCREAM_CHARGE, 0, true);
				}
			} else {
				s.screamAutoFiredWaitRelease = false;
				if (s.state == DoctorAbilityState.CHARGING_SCREAM) {
					// Early release before 3.0s -> immediate cancel, NO cooldown, NO slow
					s.state = DoctorAbilityState.IDLE;
					s.chargeTicks = 0;
					s.slowRecoveryTicks = 0;
					updateBlockedFlag(id, s);
					syncState(doctor, s, "");
					PlayerAnimBroadcaster.clear(doctor);
				}
			}
		}
	}

	public static void tick(MinecraftServer server) {
		if (SESSIONS.isEmpty()) {
			return;
		}
		HospitalConfig cfg = HospitalMod.getConfig();
		for (Map.Entry<UUID, AbilitySession> entry : SESSIONS.entrySet()) {
			UUID id = entry.getKey();
			AbilitySession s = entry.getValue();
			ServerPlayer doctor = server.getPlayerList().getPlayer(id);
			if (doctor == null || !doctor.isAlive()) {
				s.state = DoctorAbilityState.IDLE;
				s.chargeTicks = 0;
				s.slowRecoveryTicks = 0;
				ACTION_BLOCKED_DOCTORS.remove(id);
				continue;
			}

			boolean changed = false;
			if (s.dischargeCdTicks > 0) {
				s.dischargeCdTicks--;
				if (s.dischargeCdTicks == 0) {
					changed = true;
				}
			}
			if (s.screamCdTicks > 0) {
				s.screamCdTicks--;
				if (s.screamCdTicks == 0) {
					changed = true;
				}
			}

			if (s.state == DoctorAbilityState.CHARGING_DISCHARGE) {
				if (s.chargeTicks < s.chargeMaxTicks) {
					s.chargeTicks++;
				}
				if (s.chargeTicks % 4 == 0) {
					doctor.serverLevel().sendParticles(
							ParticleTypes.ELECTRIC_SPARK,
							doctor.getX(), doctor.getY() + 1.25, doctor.getZ(),
							4, 0.25, 0.25, 0.25, 0.04
					);
				}
			} else if (s.state == DoctorAbilityState.CHARGING_SCREAM) {
				s.chargeTicks++;
				if (s.chargeTicks % 5 == 0) {
					doctor.serverLevel().sendParticles(
							ParticleTypes.SCULK_SOUL,
							doctor.getX(), doctor.getY() + 1.35, doctor.getZ(),
							3, 0.35, 0.4, 0.35, 0.02
					);
				}
				if (s.chargeTicks >= s.chargeMaxTicks) {
					// Auto-fire at 3.0s!
					fireWailingScream(server, doctor, s, cfg);
					s.state = DoctorAbilityState.IDLE;
					s.chargeTicks = 0;
					s.slowRecoveryTicks = 0;
					s.screamAutoFiredWaitRelease = true;
					updateBlockedFlag(id, s);
					changed = true;
				}
			} else if (s.state == DoctorAbilityState.DISCHARGE_CANCEL_SLOW
					|| s.state == DoctorAbilityState.DISCHARGE_POST_SLOW) {
				s.slowRecoveryTicks--;
				if (s.slowRecoveryTicks <= 0) {
					s.state = DoctorAbilityState.IDLE;
					s.slowRecoveryTicks = 0;
					updateBlockedFlag(id, s);
					changed = true;
				}
			}

			s.syncTicker++;
			if (changed || (s.syncTicker % 4 == 0 && (s.state != DoctorAbilityState.IDLE || s.dischargeCdTicks > 0 || s.screamCdTicks > 0))) {
				syncState(doctor, s, "");
			}
		}
	}

	private static void fireDischarge(MinecraftServer server, ServerPlayer doctor, AbilitySession session, HospitalConfig cfg) {
		ServerLevel level = doctor.serverLevel();
		Vec3 look = doctor.getLookAngle();
		double len = Math.hypot(look.x, look.z);
		double dirX = len > 1e-6 ? look.x / len : 0.0;
		double dirZ = len > 1e-6 ? look.z / len : 1.0;

		double originX = doctor.getX();
		double floorY = doctor.getY();
		double originZ = doctor.getZ();

		BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
		double effectiveRange = DischargeGeometry.computeEffectiveRange(
				originX, floorY, originZ, dirX, dirZ, cfg.dischargeRangeBlocks,
				(wx, fy, wz) -> {
					int bx = (int) Math.floor(wx);
					int by = (int) Math.floor(fy);
					int bz = (int) Math.floor(wz);
					boolean solid0 = isSolidWallBlock(level, mpos.set(bx, by, bz));
					boolean solid1 = isSolidWallBlock(level, mpos.set(bx, by + 1, bz));
					boolean solid2 = isSolidWallBlock(level, mpos.set(bx, by + 2, bz));
					boolean passThrough = isPassThroughObstacle(level, mpos.set(bx, by, bz))
							|| isPassThroughObstacle(level, mpos.set(bx, by + 1, bz));
					return DischargeGeometry.isFullWallColumn(solid0, solid1, solid2, passThrough);
				}
		);

		List<DischargeGeometry.TargetCandidate> candidates = new ArrayList<>(4);
		for (ServerPlayer other : level.players()) {
			if (other == doctor || !other.isAlive() || other.isSpectator()) {
				continue;
			}
			if (HospitalMod.getMatchManager().getRoleManager().getRole(other.getUUID()) != PlayerRole.SURVIVOR) {
				continue;
			}
			PlayerMatchData d = HospitalMod.getMatchManager().getRoleManager().getData(other.getUUID());
			SurvivorHealthState hs = d.getHealthState();
			boolean eligible = (hs == SurvivorHealthState.HEALTHY || hs == SurvivorHealthState.INJURED)
					&& d.getInvulnerabilityTicks() <= 0
					&& !d.isInVent()
					&& !com.hospital.escape.helicopter.HelicopterManager.isPlayerInHelicopter(other.getUUID());
			candidates.add(new DischargeGeometry.TargetCandidate(
					other.getUUID(), other.getX(), other.getY(), other.getZ(), eligible, true
			));
		}

		double halfWidth = cfg.dischargeWidthBlocks * 0.5;
		DischargeGeometry.TargetCandidate hit = DischargeGeometry.findClosestTarget(
				originX, floorY, originZ, dirX, dirZ, effectiveRange, halfWidth, candidates
		);

		boolean hitHealthy = false;
		if (hit != null && server != null) {
			ServerPlayer victim = server.getPlayerList().getPlayer(hit.id());
			if (victim != null) {
				PlayerMatchData vData = HospitalMod.getMatchManager().getRoleManager().getData(victim.getUUID());
				level.sendParticles(
						ParticleTypes.ELECTRIC_SPARK,
						victim.getX(), victim.getY() + 1.0, victim.getZ(),
						22, 0.35, 0.5, 0.35, 0.12
				);
				if (vData.getHealthState() == SurvivorHealthState.HEALTHY) {
					hitHealthy = true;
					CombatManager.applyDischargeHealthyHit(server, victim, cfg);
				} else if (vData.getHealthState() == SurvivorHealthState.INJURED) {
					int slowTicks = HospitalConfig.secondsToTicks(cfg.dischargeInjuredSlowSeconds);
					vData.setDischargeSlowTicks(slowTicks);
					HospitalMod.getMatchManager().getRoleManager().syncRosterToAll(server);
				}
			}
		}

		int cdTicks = HospitalConfig.secondsToTicks(
				hitHealthy ? cfg.dischargeHealthyHitCooldownSeconds : cfg.dischargeCooldownSeconds
		);
		session.dischargeCdMaxTicks = cdTicks;
		session.dischargeCdTicks = cdTicks;

		level.playSound(null, originX + dirX * 1.5, floorY + 0.6, originZ + dirZ * 1.5,
				ModSounds.DISCHARGE_RELEASE, SoundSource.PLAYERS, 0.85f, 1.35f);
		PlayerAnimBroadcaster.broadcast(doctor, HospitalAnimClips.DOCTOR_DISCHARGE_RELEASE, 7, false);

		HospitalPayloads.DischargeWavePayload wave = new HospitalPayloads.DischargeWavePayload(
				originX, floorY, originZ,
				(float) dirX, (float) dirZ,
				(float) effectiveRange,
				(float) cfg.dischargeWidthBlocks,
				12
		);
		for (ServerPlayer p : level.players()) {
			if (p == doctor || p.distanceToSqr(originX, floorY, originZ) <= WAVE_BROADCAST_RANGE_SQ) {
				ServerPlayNetworking.send(p, wave);
			}
		}
	}

	private static void fireWailingScream(MinecraftServer server, ServerPlayer doctor, AbilitySession session, HospitalConfig cfg) {
		int cdTicks = HospitalConfig.secondsToTicks(cfg.wailingScreamCooldownSeconds);
		session.screamCdMaxTicks = cdTicks;
		session.screamCdTicks = cdTicks;

		ServerLevel level = doctor.serverLevel();
		ScreamZone doctorZone = FloorDetector.resolveScreamZone(doctor.getY(), cfg);
		int auraTicks = HospitalConfig.secondsToTicks(cfg.wailingScreamAuraSeconds);
		int noiseTicks = HospitalConfig.secondsToTicks(cfg.wailingScreamLoudNoiseSeconds);

		level.playSound(null, doctor.getX(), doctor.getY() + 1.5, doctor.getZ(),
				ModSounds.SCREAM_RELEASE, SoundSource.PLAYERS, 1.0f, 0.72f);
		PlayerAnimBroadcaster.broadcast(doctor, HospitalAnimClips.DOCTOR_SCREAM_RELEASE, 12, false);
		// Phase 5: Wailing Scream within 8b blocks Helicopter takeoff for 10.0s!
		com.hospital.escape.helicopter.HelicopterManager.onDoctorWailingScream(server, doctor.position());

		HospitalPayloads.ScreamWavePayload wave = new HospitalPayloads.ScreamWavePayload(
				doctor.getX(), doctor.getY() + 0.15, doctor.getZ(), 28.0f, 18
		);
		for (ServerPlayer p : level.players()) {
			if (p == doctor || p.distanceToSqr(doctor) <= 64.0 * 64.0) {
				ServerPlayNetworking.send(p, wave);
			}
		}

		for (ServerPlayer target : level.players()) {
			if (target == doctor || !target.isAlive() || target.isSpectator()) {
				continue;
			}
			if (HospitalMod.getMatchManager().getRoleManager().getRole(target.getUUID()) != PlayerRole.SURVIVOR) {
				continue;
			}
			PlayerMatchData tData = HospitalMod.getMatchManager().getRoleManager().getData(target.getUUID());
			SurvivorHealthState hs = tData.getHealthState();
			// Seated (ON_CHAIR), DEAD, in-vent, and seated-helicopter Survivors do NOT scream
			if ((hs != SurvivorHealthState.HEALTHY && hs != SurvivorHealthState.INJURED)
					|| tData.isInVent()
					|| com.hospital.escape.helicopter.HelicopterManager.isPlayerInHelicopter(target.getUUID())) {
				continue;
			}
			if (FloorDetector.resolveScreamZone(target.getY(), cfg) != doctorZone) {
				continue;
			}
			level.playSound(null, target.getX(), target.getY() + 1.4, target.getZ(),
					ModSounds.SURVIVOR_SCREAM, SoundSource.PLAYERS, 0.95f, 1.15f);
			ServerPlayNetworking.send(doctor, new HospitalPayloads.AuraRevealPayload(
					target.getUUID(), auraTicks, AURA_RED_RGB, ABILITY_WAILING_SCREAM
			));
			ServerPlayNetworking.send(doctor, new HospitalPayloads.LoudNoiseAlertPayload(
					target.getX(), target.getY() + 1.0, target.getZ(), noiseTicks, ABILITY_WAILING_SCREAM
			));
		}
	}

	private static boolean isSolidWallBlock(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) {
			return true;
		}
		BlockState st = level.getBlockState(pos);
		if (st.isAir() || st.getBlock() instanceof WindowBlock || st.getBlock() instanceof PalletBlock) {
			return false;
		}
		return st.isSolidRender(level, pos);
	}

	private static boolean isPassThroughObstacle(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) {
			return false;
		}
		BlockState st = level.getBlockState(pos);
		return st.getBlock() instanceof WindowBlock || st.getBlock() instanceof PalletBlock;
	}

	public static void onDoctorStunned(ServerPlayer doctor) {
		if (doctor == null) {
			return;
		}
		UUID doctorId = doctor.getUUID();
		AbilitySession s = SESSIONS.get(doctorId);
		if (s == null) {
			return;
		}
		if (s.state == DoctorAbilityState.CHARGING_DISCHARGE || s.state == DoctorAbilityState.CHARGING_SCREAM) {
			s.state = DoctorAbilityState.IDLE;
			s.chargeTicks = 0;
			s.slowRecoveryTicks = 0;
			updateBlockedFlag(doctorId, s);
			syncState(doctor, s, "");
		}
	}

	public static void onDoctorStunned(UUID doctorId) {
		AbilitySession s = SESSIONS.get(doctorId);
		if (s == null) {
			return;
		}
		if (s.state == DoctorAbilityState.CHARGING_DISCHARGE || s.state == DoctorAbilityState.CHARGING_SCREAM) {
			s.state = DoctorAbilityState.IDLE;
			s.chargeTicks = 0;
			s.slowRecoveryTicks = 0;
			updateBlockedFlag(doctorId, s);
		}
	}

	private static void updateBlockedFlag(UUID id, AbilitySession s) {
		if (s.state.isActionBlocked()) {
			ACTION_BLOCKED_DOCTORS.add(id);
		} else {
			ACTION_BLOCKED_DOCTORS.remove(id);
		}
	}

	private static void syncState(ServerPlayer doctor, AbilitySession s, String lockReason) {
		ServerPlayNetworking.send(doctor, new HospitalPayloads.DoctorAbilityStatePayload(
				s.state.name(),
				s.chargeTicks,
				s.chargeMaxTicks,
				s.slowRecoveryTicks,
				s.dischargeCdTicks,
				s.dischargeCdMaxTicks,
				s.screamCdTicks,
				s.screamCdMaxTicks,
				lockReason
		));
	}

	public static void syncToPlayer(ServerPlayer doctor) {
		AbilitySession s = SESSIONS.get(doctor.getUUID());
		if (s == null) {
			ServerPlayNetworking.send(doctor, new HospitalPayloads.DoctorAbilityStatePayload(
					DoctorAbilityState.IDLE.name(), 0, 1, 0, 0, 120, 0, 800, ""
			));
		} else {
			syncState(doctor, s, "");
		}
	}

	public static void onPlayerDisconnect(ServerPlayer player) {
		if (player == null) {
			return;
		}
		SESSIONS.remove(player.getUUID());
		ACTION_BLOCKED_DOCTORS.remove(player.getUUID());
	}

	public static void clearServerState() {
		SESSIONS.clear();
		ACTION_BLOCKED_DOCTORS.clear();
	}

	public static void resetAll(MinecraftServer server) {
		SESSIONS.clear();
		ACTION_BLOCKED_DOCTORS.clear();
		HospitalPayloads.DoctorAbilityStatePayload idle = new HospitalPayloads.DoctorAbilityStatePayload(
				DoctorAbilityState.IDLE.name(), 0, 1, 0, 0, 120, 0, 800, ""
		);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, idle);
		}
	}
}
