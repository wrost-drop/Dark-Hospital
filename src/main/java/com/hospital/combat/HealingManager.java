package com.hospital.combat;

import com.hospital.HospitalMod;
import com.hospital.anim.HospitalAnimClips;
import com.hospital.anim.PlayerAnimBroadcaster;
import com.hospital.config.HospitalConfig;
import com.hospital.core.NotificationService;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.network.HospitalPayloads;
import com.hospital.window.VaultManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * 1:1 co-op healing manager:
 * - Only another living Survivor can heal an INJURED teammate (RMB toggle)
 * - Allowed during 5.0s post-rescue invulnerability
 * - Progress (default 16.0s / 320t) is saved in PlayerMatchData.healProgressTicks across interruptions
 * - Either player moving > 0.08 blocks or interacting pauses healing (requires RMB again to resume)
 * - Progress bar synced to BOTH healer and patient
 */
public final class HealingManager {
	public static final double HEAL_REACH_BLOCKS = 2.25;
	public static final double MOVE_CANCEL_DIST_SQ = 0.08 * 0.08;

	private static final Map<UUID, HealSession> BY_PATIENT = new HashMap<>();
	private static final Map<UUID, UUID> HEALER_TO_PATIENT = new HashMap<>();

	private HealingManager() {
	}

	private static final class HealSession {
		final UUID healerId;
		final UUID patientId;
		final double healerX;
		final double healerZ;
		final double patientX;
		final double patientZ;
		final int totalTicks;
		int syncTicker = 0;

		HealSession(UUID healerId, UUID patientId, double hx, double hz, double px, double pz, int totalTicks) {
			this.healerId = healerId;
			this.patientId = patientId;
			this.healerX = hx;
			this.healerZ = hz;
			this.patientX = px;
			this.patientZ = pz;
			this.totalTicks = Math.max(1, totalTicks);
		}
	}

	public static boolean isHealingActive(UUID playerId) {
		return BY_PATIENT.containsKey(playerId) || HEALER_TO_PATIENT.containsKey(playerId);
	}

	public static boolean canStartHealing(
			SurvivorHealthState healerState,
			SurvivorHealthState patientState,
			boolean patientAlreadyBeingHealed,
			boolean healerBusy,
			boolean patientBusy
	) {
		if (healerState != SurvivorHealthState.HEALTHY && healerState != SurvivorHealthState.INJURED) {
			return false;
		}
		if (patientState != SurvivorHealthState.INJURED) {
			return false;
		}
		return !patientAlreadyBeingHealed && !healerBusy && !patientBusy;
	}

	public static int advanceProgress(int currentTicks, int totalTicks) {
		return Math.min(totalTicks, currentTicks + 1);
	}

	public static void handleToggleRequest(ServerPlayer healer, UUID patientId) {
		if (healer == null || patientId == null || healer.getUUID().equals(patientId)
				|| healer.isSpectator() || !healer.isAlive()) {
			return;
		}
		if (HospitalMod.getMatchManager().getState() != com.hospital.core.MatchState.ACTIVE) {
			return;
		}
		MinecraftServer server = healer.getServer();
		if (server == null) {
			return;
		}
		// Manual toggle pause if healer presses RMB on same patient again
		UUID existingPatient = HEALER_TO_PATIENT.get(healer.getUUID());
		if (existingPatient != null) {
			pauseSession(server, existingPatient);
			return;
		}

		ServerPlayer patient = server.getPlayerList().getPlayer(patientId);
		if (patient == null || patient.serverLevel() != healer.serverLevel()
				|| !patient.isAlive() || patient.isSpectator()) {
			return;
		}
		double reach = HospitalMod.getConfig().healReachBlocks;
		if (healer.distanceToSqr(patient) > reach * reach) {
			return;
		}

		PlayerRole healerRole = HospitalMod.getMatchManager().getRoleManager().getRole(healer.getUUID());
		PlayerRole patientRole = HospitalMod.getMatchManager().getRoleManager().getRole(patient.getUUID());
		if (healerRole != PlayerRole.SURVIVOR || patientRole != PlayerRole.SURVIVOR) {
			return;
		}

		PlayerMatchData hData = HospitalMod.getMatchManager().getRoleManager().getData(healer.getUUID());
		PlayerMatchData pData = HospitalMod.getMatchManager().getRoleManager().getData(patient.getUUID());

		if (BY_PATIENT.containsKey(patientId)) {
			NotificationService.sendPrompt(healer, "hospital.heal.already_healing");
			return;
		}

		boolean healerBusy = VaultManager.isVaulting(healer.getUUID()) || hData.isInVent();
		boolean patientBusy = VaultManager.isVaulting(patientId) || pData.isInVent();
		if (!canStartHealing(hData.getHealthState(), pData.getHealthState(), false, healerBusy, patientBusy)) {
			return;
		}

		HospitalConfig cfg = HospitalMod.getConfig();
		int totalTicks = HospitalConfig.secondsToTicks(cfg.healDurationSeconds);
		HealSession session = new HealSession(
				healer.getUUID(), patientId,
				healer.getX(), healer.getZ(),
				patient.getX(), patient.getZ(),
				totalTicks
		);
		BY_PATIENT.put(patientId, session);
		HEALER_TO_PATIENT.put(healer.getUUID(), patientId);
		sendProgress(healer, patient, session, true, pData.getHealProgressTicks());
		PlayerAnimBroadcaster.broadcast(healer, HospitalAnimClips.SURVIVOR_HEAL_GIVE, 0, false);
		PlayerAnimBroadcaster.broadcast(patient, HospitalAnimClips.SURVIVOR_HEAL_RECEIVE, 0, false);
	}

	public static void tick(MinecraftServer server) {
		if (BY_PATIENT.isEmpty() || HospitalMod.getMatchManager().getState() != com.hospital.core.MatchState.ACTIVE) {
			return;
		}
		Iterator<Map.Entry<UUID, HealSession>> it = BY_PATIENT.entrySet().iterator();
		while (it.hasNext()) {
			HealSession s = it.next().getValue();
			ServerPlayer healer = server.getPlayerList().getPlayer(s.healerId);
			ServerPlayer patient = server.getPlayerList().getPlayer(s.patientId);

			if (healer == null || patient == null || !healer.isAlive() || !patient.isAlive()
					|| healer.serverLevel() != patient.serverLevel()) {
				it.remove();
				HEALER_TO_PATIENT.remove(s.healerId);
				if (healer != null) {
					ServerPlayNetworking.send(healer, new HospitalPayloads.HealProgressPayload(s.healerId, s.patientId, false, 0, s.totalTicks));
					PlayerAnimBroadcaster.clear(healer);
				}
				if (patient != null) {
					ServerPlayNetworking.send(patient, new HospitalPayloads.HealProgressPayload(s.healerId, s.patientId, false, 0, s.totalTicks));
					PlayerAnimBroadcaster.clear(patient);
				}
				continue;
			}

			PlayerMatchData hData = HospitalMod.getMatchManager().getRoleManager().getData(s.healerId);
			PlayerMatchData pData = HospitalMod.getMatchManager().getRoleManager().getData(s.patientId);

			boolean moved = distSq(healer.getX(), healer.getZ(), s.healerX, s.healerZ) > MOVE_CANCEL_DIST_SQ
					|| distSq(patient.getX(), patient.getZ(), s.patientX, s.patientZ) > MOVE_CANCEL_DIST_SQ;
			boolean invalid = pData.getHealthState() != SurvivorHealthState.INJURED
					|| (hData.getHealthState() != SurvivorHealthState.HEALTHY && hData.getHealthState() != SurvivorHealthState.INJURED)
					|| VaultManager.isVaulting(s.healerId)
					|| VaultManager.isVaulting(s.patientId)
					|| hData.isInVent()
					|| pData.isInVent();

			if (moved || invalid) {
				// Pause healing while keeping pData.healProgressTicks saved!
				it.remove();
				HEALER_TO_PATIENT.remove(s.healerId);
				sendProgress(healer, patient, s, false, pData.getHealProgressTicks());
				PlayerAnimBroadcaster.clear(healer);
				PlayerAnimBroadcaster.clear(patient);
				continue;
			}

			int nextProgress = advanceProgress(pData.getHealProgressTicks(), s.totalTicks);
			pData.setHealProgressTicks(nextProgress);

			s.syncTicker++;
			if (s.syncTicker % 2 == 0) {
				sendProgress(healer, patient, s, true, nextProgress);
			}
			if (s.syncTicker % 20 == 0) {
				patient.serverLevel().playSound(null, patient.getX(), patient.getY() + 1.0, patient.getZ(),
						SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.35f, 1.15f);
			}

			if (nextProgress >= s.totalTicks) {
				it.remove();
				HEALER_TO_PATIENT.remove(s.healerId);
				pData.setHealProgressTicks(0);
				pData.setHealthState(SurvivorHealthState.HEALTHY);
				patient.serverLevel().playSound(null, patient.getX(), patient.getY() + 1.0, patient.getZ(),
						SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 1.2f);
				patient.serverLevel().sendParticles(
						ParticleTypes.HEART,
						patient.getX(), patient.getY() + 1.3, patient.getZ(),
						6, 0.3, 0.3, 0.3, 0.02
				);
				sendProgress(healer, patient, s, false, 0);
				PlayerAnimBroadcaster.clear(healer);
				PlayerAnimBroadcaster.clear(patient);
				CombatManager.syncHealthState(server, patient);
			}
		}
	}

	public static void interruptForPlayer(MinecraftServer server, UUID playerId) {
		if (BY_PATIENT.containsKey(playerId)) {
			pauseSession(server, playerId);
		}
		UUID pat = HEALER_TO_PATIENT.get(playerId);
		if (pat != null) {
			pauseSession(server, pat);
		}
	}

	private static void pauseSession(MinecraftServer server, UUID patientId) {
		HealSession s = BY_PATIENT.remove(patientId);
		if (s == null) {
			return;
		}
		HEALER_TO_PATIENT.remove(s.healerId);
		ServerPlayer healer = server.getPlayerList().getPlayer(s.healerId);
		ServerPlayer patient = server.getPlayerList().getPlayer(s.patientId);
		int saved = HospitalMod.getMatchManager().getRoleManager().getData(patientId).getHealProgressTicks();
		sendProgress(healer, patient, s, false, saved);
		PlayerAnimBroadcaster.clear(healer);
		PlayerAnimBroadcaster.clear(patient);
	}

	private static void sendProgress(ServerPlayer healer, ServerPlayer patient, HealSession s, boolean active, int progress) {
		HospitalPayloads.HealProgressPayload payload =
				new HospitalPayloads.HealProgressPayload(s.healerId, s.patientId, active, progress, s.totalTicks);
		if (healer != null) {
			ServerPlayNetworking.send(healer, payload);
		}
		if (patient != null) {
			ServerPlayNetworking.send(patient, payload);
		}
	}

	private static double distSq(double x1, double z1, double x2, double z2) {
		double dx = x1 - x2;
		double dz = z1 - z2;
		return dx * dx + dz * dz;
	}

	public static void clearServerState() {
		BY_PATIENT.clear();
		HEALER_TO_PATIENT.clear();
	}

	public static void resetAll(MinecraftServer server) {
		BY_PATIENT.clear();
		HEALER_TO_PATIENT.clear();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, new HospitalPayloads.HealProgressPayload(
					p.getUUID(), p.getUUID(), false, 0, 1
			));
		}
	}
}
