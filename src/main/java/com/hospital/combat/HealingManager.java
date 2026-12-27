package com.hospital.combat;

import com.hospital.HospitalMod;
import com.hospital.anim.HospitalAnimClips;
import com.hospital.anim.PlayerAnimBroadcaster;
import com.hospital.chair.ElectricChairManager;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.NotificationService;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.escape.helicopter.HelicopterManager;
import com.hospital.network.HospitalPayloads;
import com.hospital.objective.ObjectiveItemInstance;
import com.hospital.objective.ObjectiveItemType;
import com.hospital.objective.SurvivorInventoryManager;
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
 * 1:1 co-op healing & Medkit self-healing manager:
 * - Co-op heal (RMB toggle on injured teammate): +4 quarter-ticks/tick (16.0s = 320t = 1280qt)
 * - Medkit self-heal (RMB hold in Slot 1): +3 quarter-ticks/tick at 0.75x (427t = 21.35s),
 *   1 charge per 1/16 of the heal bar, preserving both remaining charges & saved heal progress on pause/drop
 * - Strictly prevents simultaneous mutual healing (A -> B and B -> A)
 */
public final class HealingManager {
	public static final double MOVE_CANCEL_DIST_SQ = 0.08 * 0.08;

	private static final Map<UUID, HealSession> BY_PATIENT = new HashMap<>();
	private static final Map<UUID, UUID> HEALER_TO_PATIENT = new HashMap<>();
	private static final Map<UUID, SelfHealSession> SELF_HEALERS = new HashMap<>();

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
		final int totalQuarterTicks;
		int syncTicker = 0;

		HealSession(UUID healerId, UUID patientId, double hx, double hz, double px, double pz, int totalTicks) {
			this.healerId = healerId;
			this.patientId = patientId;
			this.healerX = hx;
			this.healerZ = hz;
			this.patientX = px;
			this.patientZ = pz;
			this.totalTicks = Math.max(1, totalTicks);
			this.totalQuarterTicks = computeTotalQuarterTicks(this.totalTicks);
		}
	}

	private static final class SelfHealSession {
		final UUID playerId;
		final double startX;
		final double startZ;
		final int totalTicks;
		final int totalQuarterTicks;
		final int stepQuarterTicks;
		final int maxCharges;
		int accumulatedQuarterTicks = 0;
		int chargesConsumed = 0;
		int syncTicker = 0;

		SelfHealSession(
				UUID playerId,
				double startX,
				double startZ,
				int totalTicks,
				int stepQuarterTicks,
				int maxCharges
		) {
			this.playerId = playerId;
			this.startX = startX;
			this.startZ = startZ;
			this.totalTicks = Math.max(1, totalTicks);
			this.totalQuarterTicks = computeTotalQuarterTicks(this.totalTicks);
			this.stepQuarterTicks = Math.max(1, stepQuarterTicks);
			this.maxCharges = Math.max(1, maxCharges);
		}
	}

	public static int computeTotalQuarterTicks(int baseTicks) {
		return Math.max(1, baseTicks) * 4;
	}

	public static int computeSelfHealQuarterStep(double speedMultiplier) {
		return Math.max(1, (int) Math.round(4.0 * speedMultiplier));
	}

	public static int computeChargesConsumed(int accumulatedQuarterTicks, int totalQuarterTicks, int maxCharges) {
		if (accumulatedQuarterTicks <= 0 || totalQuarterTicks <= 0 || maxCharges <= 0) {
			return 0;
		}
		long scaled = ((long) accumulatedQuarterTicks * (long) maxCharges) / (long) totalQuarterTicks;
		return (int) Math.min(maxCharges, scaled);
	}

	public static boolean isHealingActive(UUID playerId) {
		return BY_PATIENT.containsKey(playerId)
				|| HEALER_TO_PATIENT.containsKey(playerId)
				|| SELF_HEALERS.containsKey(playerId);
	}

	public static boolean isSelfHealing(UUID playerId) {
		return SELF_HEALERS.containsKey(playerId);
	}

	public static boolean canStartHealing(
			SurvivorHealthState healerState,
			SurvivorHealthState patientState,
			boolean patientAlreadyBeingHealed,
			boolean healerBusy,
			boolean patientBusy
	) {
		return canStartHealing(
				healerState,
				patientState,
				patientAlreadyBeingHealed,
				false,
				false,
				false,
				healerBusy,
				patientBusy
		);
	}

	public static boolean canStartHealing(
			SurvivorHealthState healerState,
			SurvivorHealthState patientState,
			boolean patientAlreadyBeingHealed,
			boolean healerAlreadyBeingHealed,
			boolean patientAlreadyHealingSomeone,
			boolean healerAlreadyHealingSomeone,
			boolean healerBusy,
			boolean patientBusy
	) {
		if (healerState != SurvivorHealthState.HEALTHY && healerState != SurvivorHealthState.INJURED) {
			return false;
		}
		if (patientState != SurvivorHealthState.INJURED) {
			return false;
		}
		return !patientAlreadyBeingHealed
				&& !healerAlreadyBeingHealed
				&& !patientAlreadyHealingSomeone
				&& !healerAlreadyHealingSomeone
				&& !healerBusy
				&& !patientBusy;
	}

	public static int advanceProgress(int currentTicks, int totalTicks) {
		return Math.min(totalTicks, currentTicks + 1);
	}

	public static void handleToggleRequest(ServerPlayer healer, UUID patientId) {
		if (healer == null || patientId == null || healer.getUUID().equals(patientId)
				|| healer.isSpectator() || !healer.isAlive()) {
			return;
		}
		if (HospitalMod.getMatchManager().getState() != MatchState.ACTIVE) {
			return;
		}
		MinecraftServer server = healer.getServer();
		if (server == null) {
			return;
		}
		UUID healerId = healer.getUUID();

		// Manual toggle pause if healer presses RMB while already healing someone
		UUID existingPatient = HEALER_TO_PATIENT.get(healerId);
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

		PlayerRole healerRole = HospitalMod.getMatchManager().getRoleManager().getRole(healerId);
		PlayerRole patientRole = HospitalMod.getMatchManager().getRoleManager().getRole(patientId);
		if (healerRole != PlayerRole.SURVIVOR || patientRole != PlayerRole.SURVIVOR) {
			return;
		}

		PlayerMatchData hData = HospitalMod.getMatchManager().getRoleManager().getData(healerId);
		PlayerMatchData pData = HospitalMod.getMatchManager().getRoleManager().getData(patientId);

		boolean patientBeingHealed = BY_PATIENT.containsKey(patientId);
		boolean healerBeingHealed = BY_PATIENT.containsKey(healerId);
		boolean patientHealingSomeone = HEALER_TO_PATIENT.containsKey(patientId);
		boolean healerHealingSomeone = HEALER_TO_PATIENT.containsKey(healerId);
		if (patientBeingHealed || healerBeingHealed || patientHealingSomeone || healerHealingSomeone) {
			NotificationService.sendPrompt(healer, "hospital.heal.already_healing");
			return;
		}

		boolean healerBusy = SELF_HEALERS.containsKey(healerId)
				|| ElectricChairManager.isRescuing(healerId)
				|| VaultManager.isVaulting(healerId)
				|| hData.isInVent()
				|| HelicopterManager.isPlayerInHelicopter(healerId);
		boolean patientBusy = SELF_HEALERS.containsKey(patientId)
				|| ElectricChairManager.isRescuing(patientId)
				|| VaultManager.isVaulting(patientId)
				|| pData.isInVent()
				|| HelicopterManager.isPlayerInHelicopter(patientId);
		if (!canStartHealing(
				hData.getHealthState(),
				pData.getHealthState(),
				patientBeingHealed,
				healerBeingHealed,
				patientHealingSomeone,
				healerHealingSomeone,
				healerBusy,
				patientBusy)) {
			return;
		}

		HospitalConfig cfg = HospitalMod.getConfig();
		int totalTicks = HospitalConfig.secondsToTicks(cfg.healDurationSeconds);
		HealSession session = new HealSession(
				healerId, patientId,
				healer.getX(), healer.getZ(),
				patient.getX(), patient.getZ(),
				totalTicks
		);
		BY_PATIENT.put(patientId, session);
		HEALER_TO_PATIENT.put(healerId, patientId);
		sendProgress(healer, patient, session, true, pData.getHealProgressTicks());
		PlayerAnimBroadcaster.broadcast(healer, HospitalAnimClips.SURVIVOR_HEAL_GIVE, 0, false);
		PlayerAnimBroadcaster.broadcast(patient, HospitalAnimClips.SURVIVOR_HEAL_RECEIVE, 0, false);
	}

	public static void handleSelfHealHold(ServerPlayer player, boolean holding) {
		if (player == null) {
			return;
		}
		MinecraftServer server = player.getServer();
		if (server == null) {
			return;
		}
		UUID id = player.getUUID();
		if (!holding) {
			pauseSelfHeal(server, id);
			return;
		}
		if (SELF_HEALERS.containsKey(id)) {
			return;
		}
		if (HospitalMod.getMatchManager().getState() != MatchState.ACTIVE
				|| !player.isAlive() || player.isSpectator()) {
			return;
		}
		if (HospitalMod.getMatchManager().getRoleManager().getRole(id) != PlayerRole.SURVIVOR) {
			return;
		}
		PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(id);
		if (data.getHealthState() != SurvivorHealthState.INJURED) {
			return;
		}
		if (BY_PATIENT.containsKey(id) || HEALER_TO_PATIENT.containsKey(id)
				|| ElectricChairManager.isRescuing(id)
				|| VaultManager.isVaulting(id)
				|| data.isInVent()
				|| HelicopterManager.isPlayerInHelicopter(id)) {
			return;
		}
		if (SurvivorInventoryManager.getSelectedSlot(id) != 0) {
			return;
		}
		ObjectiveItemInstance special = SurvivorInventoryManager.getSpecialItem(id);
		if (special == null || special.type() != ObjectiveItemType.MEDKIT || special.charges() <= 0) {
			return;
		}

		HospitalConfig cfg = HospitalMod.getConfig();
		int totalTicks = HospitalConfig.secondsToTicks(cfg.healDurationSeconds);
		int stepQuarter = computeSelfHealQuarterStep(cfg.medkitSelfHealSpeedMultiplier);
		int maxCharges = special.maxCharges() > 0 ? special.maxCharges() : cfg.medkitMaxCharges;

		SelfHealSession session = new SelfHealSession(
				id, player.getX(), player.getZ(), totalTicks, stepQuarter, maxCharges
		);
		SELF_HEALERS.put(id, session);
		ServerPlayNetworking.send(player, new HospitalPayloads.HealProgressPayload(
				id, id, true, data.getHealProgressTicks(), totalTicks
		));
		PlayerAnimBroadcaster.broadcast(player, HospitalAnimClips.SURVIVOR_HEAL_GIVE, 0, false);
	}

	public static void tick(MinecraftServer server) {
		if (HospitalMod.getMatchManager().getState() != MatchState.ACTIVE) {
			return;
		}

		// 1. Tick co-op healing sessions
		if (!BY_PATIENT.isEmpty()) {
			Iterator<Map.Entry<UUID, HealSession>> it = BY_PATIENT.entrySet().iterator();
			while (it.hasNext()) {
				HealSession s = it.next().getValue();
				ServerPlayer healer = server.getPlayerList().getPlayer(s.healerId);
				ServerPlayer patient = server.getPlayerList().getPlayer(s.patientId);

				// Defensive invariant: two mutually referencing sessions can NEVER advance
				HealSession reciprocal = BY_PATIENT.get(s.healerId);
				if (reciprocal != null && reciprocal.healerId.equals(s.patientId)) {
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
						|| SELF_HEALERS.containsKey(s.healerId)
						|| SELF_HEALERS.containsKey(s.patientId)
						|| ElectricChairManager.isRescuing(s.healerId)
						|| ElectricChairManager.isRescuing(s.patientId)
						|| VaultManager.isVaulting(s.healerId)
						|| VaultManager.isVaulting(s.patientId)
						|| hData.isInVent()
						|| pData.isInVent()
						|| HelicopterManager.isPlayerInHelicopter(s.healerId)
						|| HelicopterManager.isPlayerInHelicopter(s.patientId);

				if (moved || invalid) {
					it.remove();
					HEALER_TO_PATIENT.remove(s.healerId);
					sendProgress(healer, patient, s, false, pData.getHealProgressTicks());
					PlayerAnimBroadcaster.clear(healer);
					PlayerAnimBroadcaster.clear(patient);
					continue;
				}

				int nextQuarter = Math.min(s.totalQuarterTicks, pData.getHealProgressQuarterTicks() + 4);
				pData.setHealProgressQuarterTicks(nextQuarter);
				int displayTicks = pData.getHealProgressTicks();

				s.syncTicker++;
				if (s.syncTicker % 2 == 0) {
					sendProgress(healer, patient, s, true, displayTicks);
				}
				if (s.syncTicker % 20 == 0) {
					patient.serverLevel().playSound(null, patient.getX(), patient.getY() + 1.0, patient.getZ(),
							SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.35f, 1.15f);
				}

				if (nextQuarter >= s.totalQuarterTicks) {
					it.remove();
					HEALER_TO_PATIENT.remove(s.healerId);
					completeHealing(server, patient, pData);
					sendProgress(healer, patient, s, false, 0);
					PlayerAnimBroadcaster.clear(healer);
					PlayerAnimBroadcaster.clear(patient);
				}
			}
		}

		// 2. Tick Medkit self-healing sessions (quarter-tick precision, exact 0.75x default speed)
		if (!SELF_HEALERS.isEmpty()) {
			Iterator<Map.Entry<UUID, SelfHealSession>> it = SELF_HEALERS.entrySet().iterator();
			while (it.hasNext()) {
				SelfHealSession sh = it.next().getValue();
				ServerPlayer player = server.getPlayerList().getPlayer(sh.playerId);
				if (player == null || !player.isAlive() || player.isSpectator()) {
					it.remove();
					if (player != null) {
						ServerPlayNetworking.send(player, new HospitalPayloads.HealProgressPayload(sh.playerId, sh.playerId, false, 0, sh.totalTicks));
						PlayerAnimBroadcaster.clear(player);
					}
					continue;
				}

				PlayerMatchData pData = HospitalMod.getMatchManager().getRoleManager().getData(sh.playerId);
				ObjectiveItemInstance special = SurvivorInventoryManager.getSpecialItem(sh.playerId);
				boolean hasMedkit = SurvivorInventoryManager.getSelectedSlot(sh.playerId) == 0
						&& special != null
						&& special.type() == ObjectiveItemType.MEDKIT
						&& special.charges() > 0;
				boolean moved = distSq(player.getX(), player.getZ(), sh.startX, sh.startZ) > MOVE_CANCEL_DIST_SQ;
				boolean invalid = pData.getHealthState() != SurvivorHealthState.INJURED
						|| !hasMedkit
						|| BY_PATIENT.containsKey(sh.playerId)
						|| HEALER_TO_PATIENT.containsKey(sh.playerId)
						|| ElectricChairManager.isRescuing(sh.playerId)
						|| VaultManager.isVaulting(sh.playerId)
						|| pData.isInVent()
						|| HelicopterManager.isPlayerInHelicopter(sh.playerId);

				if (moved || invalid) {
					it.remove();
					ServerPlayNetworking.send(player, new HospitalPayloads.HealProgressPayload(
							sh.playerId, sh.playerId, false, pData.getHealProgressTicks(), sh.totalTicks
					));
					PlayerAnimBroadcaster.clear(player);
					continue;
				}

				int prevQ = pData.getHealProgressQuarterTicks();
				int nextQ = Math.min(sh.totalQuarterTicks, prevQ + sh.stepQuarterTicks);
				int deltaQ = nextQ - prevQ;
				pData.setHealProgressQuarterTicks(nextQ);
				sh.accumulatedQuarterTicks += deltaQ;

				int targetConsumed = computeChargesConsumed(sh.accumulatedQuarterTicks, sh.totalQuarterTicks, sh.maxCharges);
				if (nextQ >= sh.totalQuarterTicks && sh.accumulatedQuarterTicks > 0 && targetConsumed == sh.chargesConsumed) {
					targetConsumed = Math.min(sh.maxCharges, sh.chargesConsumed + 1);
				}
				if (targetConsumed > sh.chargesConsumed) {
					int spend = targetConsumed - sh.chargesConsumed;
					sh.chargesConsumed = targetConsumed;
					int remaining = Math.max(0, special.charges() - spend);
					SurvivorInventoryManager.updateSpecialItemCharges(player, remaining);
					if (remaining <= 0 && nextQ < sh.totalQuarterTicks) {
						it.remove();
						ServerPlayNetworking.send(player, new HospitalPayloads.HealProgressPayload(
								sh.playerId, sh.playerId, false, pData.getHealProgressTicks(), sh.totalTicks
						));
						PlayerAnimBroadcaster.clear(player);
						continue;
					}
				}

				sh.syncTicker++;
				if (sh.syncTicker % 2 == 0) {
					ServerPlayNetworking.send(player, new HospitalPayloads.HealProgressPayload(
							sh.playerId, sh.playerId, true, pData.getHealProgressTicks(), sh.totalTicks
					));
				}
				if (sh.syncTicker % 20 == 0) {
					player.serverLevel().playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
							SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.35f, 1.15f);
				}

				if (nextQ >= sh.totalQuarterTicks) {
					it.remove();
					completeHealing(server, player, pData);
					ServerPlayNetworking.send(player, new HospitalPayloads.HealProgressPayload(
							sh.playerId, sh.playerId, false, 0, sh.totalTicks
					));
					PlayerAnimBroadcaster.clear(player);
				}
			}
		}
	}

	private static void completeHealing(MinecraftServer server, ServerPlayer patient, PlayerMatchData pData) {
		pData.setHealProgressQuarterTicks(0);
		pData.setHealthState(SurvivorHealthState.HEALTHY);
		patient.serverLevel().playSound(null, patient.getX(), patient.getY() + 1.0, patient.getZ(),
				SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 1.2f);
		patient.serverLevel().sendParticles(
				ParticleTypes.HEART,
				patient.getX(), patient.getY() + 1.3, patient.getZ(),
				6, 0.3, 0.3, 0.3, 0.02
		);
		CombatManager.syncHealthState(server, patient);
	}

	public static void interruptForPlayer(MinecraftServer server, UUID playerId) {
		if (BY_PATIENT.containsKey(playerId)) {
			pauseSession(server, playerId);
		}
		UUID pat = HEALER_TO_PATIENT.get(playerId);
		if (pat != null) {
			pauseSession(server, pat);
		}
		if (SELF_HEALERS.containsKey(playerId)) {
			pauseSelfHeal(server, playerId);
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

	private static void pauseSelfHeal(MinecraftServer server, UUID playerId) {
		SelfHealSession sh = SELF_HEALERS.remove(playerId);
		if (sh == null) {
			return;
		}
		ServerPlayer player = server.getPlayerList().getPlayer(playerId);
		if (player != null) {
			int saved = HospitalMod.getMatchManager().getRoleManager().getData(playerId).getHealProgressTicks();
			ServerPlayNetworking.send(player, new HospitalPayloads.HealProgressPayload(
					playerId, playerId, false, saved, sh.totalTicks
			));
			PlayerAnimBroadcaster.clear(player);
		}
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
		SELF_HEALERS.clear();
	}

	public static void resetAll(MinecraftServer server) {
		BY_PATIENT.clear();
		HEALER_TO_PATIENT.clear();
		SELF_HEALERS.clear();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, new HospitalPayloads.HealProgressPayload(
					p.getUUID(), p.getUUID(), false, 0, 1
			));
		}
	}
}
