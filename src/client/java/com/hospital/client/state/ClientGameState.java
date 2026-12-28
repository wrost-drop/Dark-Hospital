package com.hospital.client.state;

import com.hospital.aura.ExitStatus;
import com.hospital.aura.ExitType;
import com.hospital.config.HospitalConfig;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.doctor.DoctorAbilityState;
import com.hospital.network.HospitalPayloads;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Single Source of Truth for Phase 6 HUDs, shared E menu, and config screens.
 * Clean immutable snapshot records + pure state mutation methods (unit-testable headless).
 */
public final class ClientGameState {
	private static final HospitalConfig DOCTOR_CONFIG = new HospitalConfig();
	private static final HospitalConfig ESCAPE_CONFIG = new HospitalConfig();
	private static final Map<UUID, PlayerHudSnapshot> ROSTER = new LinkedHashMap<>();
	private static final List<ExitMarkerSnapshot> EXIT_MARKERS = new ArrayList<>();
	private static final Map<UUID, HospitalPayloads.GroundItemNetEntry> GROUND_ITEMS = new LinkedHashMap<>();
	private static final List<HospitalPayloads.InventorySlotNetEntry> INVENTORY_SLOTS = new ArrayList<>();
	private static final java.util.Set<UUID> PLAYERS_IN_VENT = new java.util.HashSet<>();

	private static int selectedSlot = 0;
	private static boolean objectiveProgressActive = false;
	private static String objectiveProgressLabelKey = "";
	private static int objectiveProgressTicks = 0;
	private static int objectiveProgressTotalTicks = 1;
	private static HospitalPayloads.HelicopterStatePayload helicopterState = null;
	private static HospitalPayloads.ElevatorStatePayload elevatorState = null;
	private static HospitalPayloads.SewerStatePayload sewerState = null;
	private static SoloEscapeSnapshot soloEscapeState = SoloEscapeSnapshot.DORMANT;

	private static DoctorAbilitySnapshot doctorAbility = DoctorAbilitySnapshot.IDLE;
	private static TerrorRadiusSnapshot terrorRadius = TerrorRadiusSnapshot.NONE;
	private static final List<PlayerHudSnapshot> CACHED_SURVIVORS = new ArrayList<>();
	private static int cachedTotalChairStages = 0;
	private static int cachedMaxChairStages = 0;
	private static LobbyStateSnapshot lobbyState = LobbyStateSnapshot.DEFAULT;
	private static HospitalPayloads.MatchEndPayload matchEndPayload = null;
	private static int matchEndTicksRemaining = 0;

	private ClientGameState() {
	}

	public record PlayerHudSnapshot(
			UUID id,
			String name,
			PlayerRole role,
			SurvivorHealthState healthState,
			int chairStages,
			int stageTimerTicks,
			int invulnTicks,
			int healProgressTicks,
			int healTotalTicks,
			int dischargeSlowTicks,
			int hitBoostTicks
	) {
		public float healProgress() {
			return healTotalTicks <= 0 ? 0.0f : Math.max(0.0f, Math.min(1.0f, healProgressTicks / (float) healTotalTicks));
		}
	}

	public record DoctorAbilitySnapshot(
			DoctorAbilityState state,
			int chargeTicks,
			int chargeMaxTicks,
			int slowRecoveryTicks,
			int dischargeCdTicks,
			int dischargeCdMaxTicks,
			int screamCdTicks,
			int screamCdMaxTicks,
			String lockReason
	) {
		public static final DoctorAbilitySnapshot IDLE =
				new DoctorAbilitySnapshot(DoctorAbilityState.IDLE, 0, 1, 0, 0, 120, 0, 800, "");

		public float chargeProgress() {
			return chargeMaxTicks <= 0 ? 0.0f : Math.max(0.0f, Math.min(1.0f, chargeTicks / (float) chargeMaxTicks));
		}

		public float dischargeCooldownProgress() {
			return dischargeCdMaxTicks <= 0 ? 0.0f : Math.max(0.0f, Math.min(1.0f, dischargeCdTicks / (float) dischargeCdMaxTicks));
		}

		public float screamCooldownProgress() {
			return screamCdMaxTicks <= 0 ? 0.0f : Math.max(0.0f, Math.min(1.0f, screamCdTicks / (float) screamCdMaxTicks));
		}
	}

	public record TerrorRadiusSnapshot(float intensity, float distanceBlocks, float heartbeatPulse) {
		public static final TerrorRadiusSnapshot NONE = new TerrorRadiusSnapshot(0.0f, -1.0f, 0.0f);
	}

	public record ExitMarkerSnapshot(BlockPos pos, ExitType exitType, ExitStatus status) {
	}

	public record SoloEscapeSnapshot(
			String type,
			String phase,
			boolean hasPos,
			BlockPos pos,
			String facing,
			float ambientRadius
	) {
		public static final SoloEscapeSnapshot DORMANT =
				new SoloEscapeSnapshot("NONE", "DORMANT", false, BlockPos.ZERO, "north", 10.0f);
	}

	public record LobbyStateSnapshot(
			UUID selectedDoctorId,
			String selectedDoctorName,
			int maxSurvivors,
			int countdownTicks,
			int onlineCount
	) {
		public static final LobbyStateSnapshot DEFAULT =
				new LobbyStateSnapshot(HospitalPayloads.SyncLobbyStatePayload.RANDOM_DOCTOR_UUID, "", 4, 0, 0);

		public boolean isRandomDoctor() {
			return selectedDoctorName == null || selectedDoctorName.isEmpty()
					|| HospitalPayloads.SyncLobbyStatePayload.RANDOM_DOCTOR_UUID.equals(selectedDoctorId);
		}
	}

	public static HospitalConfig getDoctorConfig() {
		return DOCTOR_CONFIG;
	}

	public static void applyDoctorConfig(HospitalConfig.DoctorSettings settings) {
		DOCTOR_CONFIG.applyDoctorSettings(settings);
	}

	public static void applyRoster(List<HospitalPayloads.RosterEntry> entries) {
		ROSTER.clear();
		CACHED_SURVIVORS.clear();
		cachedTotalChairStages = 0;
		cachedMaxChairStages = 0;
		if (entries == null) {
			return;
		}
		for (HospitalPayloads.RosterEntry e : entries) {
			SurvivorHealthState hs;
			try {
				hs = SurvivorHealthState.valueOf(e.healthState());
			} catch (IllegalArgumentException ex) {
				hs = SurvivorHealthState.HEALTHY;
			}
			PlayerHudSnapshot snap = new PlayerHudSnapshot(
					e.playerId(),
					e.name(),
					PlayerRole.fromId(e.role()),
					hs,
					e.chairStages(),
					e.stageTimerTicks(),
					e.invulnTicks(),
					e.healProgressTicks(),
					Math.max(1, e.healTotalTicks()),
					e.dischargeSlowTicks(),
					e.hitBoostTicks()
			);
			ROSTER.put(e.playerId(), snap);
			if (snap.role() == PlayerRole.SURVIVOR) {
				CACHED_SURVIVORS.add(snap);
				cachedTotalChairStages += snap.chairStages();
				cachedMaxChairStages += 3;
			}
		}
	}

	public static void applyExitMarkers(List<HospitalPayloads.ExitMarkerEntry> entries) {
		EXIT_MARKERS.clear();
		if (entries == null) {
			return;
		}
		for (HospitalPayloads.ExitMarkerEntry e : entries) {
			EXIT_MARKERS.add(new ExitMarkerSnapshot(
					e.pos().immutable(),
					ExitType.fromName(e.exitType()),
					ExitStatus.fromName(e.status())
			));
		}
	}

	public static void applyDoctorAbilityState(HospitalPayloads.DoctorAbilityStatePayload p) {
		doctorAbility = new DoctorAbilitySnapshot(
				DoctorAbilityState.fromName(p.state()),
				Math.max(0, p.chargeTicks()),
				Math.max(1, p.chargeMaxTicks()),
				Math.max(0, p.slowRecoveryTicks()),
				Math.max(0, p.dischargeCdTicks()),
				Math.max(1, p.dischargeCdMaxTicks()),
				Math.max(0, p.screamCdTicks()),
				Math.max(1, p.screamCdMaxTicks()),
				p.lockReason() == null ? "" : p.lockReason()
		);
	}

	public static void updateTerrorRadius(float intensity, float distanceBlocks, float heartbeatPulse) {
		terrorRadius = new TerrorRadiusSnapshot(
				Math.max(0.0f, Math.min(1.0f, intensity)),
				distanceBlocks,
				Math.max(0.0f, Math.min(1.0f, heartbeatPulse))
		);
	}

	public static List<PlayerHudSnapshot> getSurvivors() {
		return Collections.unmodifiableList(CACHED_SURVIVORS);
	}

	public static int getTotalChairStages() {
		return cachedTotalChairStages;
	}

	public static int getMaxChairStages() {
		return cachedMaxChairStages;
	}

	public static void applyLobbyState(HospitalPayloads.SyncLobbyStatePayload p) {
		lobbyState = new LobbyStateSnapshot(
				p.selectedDoctorId() == null ? HospitalPayloads.SyncLobbyStatePayload.RANDOM_DOCTOR_UUID : p.selectedDoctorId(),
				p.selectedDoctorName() == null ? "" : p.selectedDoctorName(),
				Math.max(2, Math.min(6, p.maxSurvivors())),
				Math.max(0, p.countdownTicks()),
				Math.max(0, p.onlineCount())
		);
	}

	public static LobbyStateSnapshot getLobbyState() {
		return lobbyState;
	}

	public static void applyMatchEnd(HospitalPayloads.MatchEndPayload p) {
		matchEndPayload = p;
		matchEndTicksRemaining = p == null ? 0 : Math.max(0, p.returnCountdownTicks());
	}

	public static HospitalPayloads.MatchEndPayload getMatchEndPayload() {
		return matchEndPayload;
	}

	public static int getMatchEndTicksRemaining() {
		return matchEndTicksRemaining;
	}

	public static PlayerHudSnapshot getRosterEntry(UUID playerId) {
		return playerId == null ? null : ROSTER.get(playerId);
	}

	public static PlayerHudSnapshot getLocalEntry(UUID localPlayerId) {
		return getRosterEntry(localPlayerId);
	}

	public static DoctorAbilitySnapshot getDoctorAbility() {
		return doctorAbility;
	}

	public static TerrorRadiusSnapshot getTerrorRadius() {
		return terrorRadius;
	}

	public static List<ExitMarkerSnapshot> getExitMarkers() {
		return Collections.unmodifiableList(EXIT_MARKERS);
	}

	public static void tickLocalTimers() {
		if (lobbyState.countdownTicks() > 0) {
			lobbyState = new LobbyStateSnapshot(
					lobbyState.selectedDoctorId(),
					lobbyState.selectedDoctorName(),
					lobbyState.maxSurvivors(),
					lobbyState.countdownTicks() - 1,
					lobbyState.onlineCount()
			);
		}
		if (matchEndTicksRemaining > 0) {
			matchEndTicksRemaining--;
		}
		if (!ROSTER.isEmpty()) {
			boolean rosterChanged = false;
			for (Map.Entry<UUID, PlayerHudSnapshot> entry : ROSTER.entrySet()) {
				PlayerHudSnapshot s = entry.getValue();
				if (s.dischargeSlowTicks() > 0 || s.hitBoostTicks() > 0 || s.invulnTicks() > 0) {
					entry.setValue(new PlayerHudSnapshot(
							s.id(), s.name(), s.role(), s.healthState(),
							s.chairStages(), s.stageTimerTicks(),
							Math.max(0, s.invulnTicks() - 1),
							s.healProgressTicks(), s.healTotalTicks(),
							Math.max(0, s.dischargeSlowTicks() - 1),
							Math.max(0, s.hitBoostTicks() - 1)
					));
					rosterChanged = true;
				}
			}
			if (rosterChanged) {
				CACHED_SURVIVORS.clear();
				for (PlayerHudSnapshot s : ROSTER.values()) {
					if (s.role() == PlayerRole.SURVIVOR) {
						CACHED_SURVIVORS.add(s);
					}
				}
			}
		}
		DoctorAbilitySnapshot d = doctorAbility;
		if (d.dischargeCdTicks > 0 || d.screamCdTicks > 0 || d.slowRecoveryTicks > 0
				|| (d.state == DoctorAbilityState.CHARGING_DISCHARGE && d.chargeTicks < d.chargeMaxTicks)
				|| (d.state == DoctorAbilityState.CHARGING_SCREAM && d.chargeTicks < d.chargeMaxTicks)) {
			int nextCharge = (d.state == DoctorAbilityState.CHARGING_DISCHARGE || d.state == DoctorAbilityState.CHARGING_SCREAM)
					? Math.min(d.chargeMaxTicks, d.chargeTicks + 1)
					: d.chargeTicks;
			int nextSlow = Math.max(0, d.slowRecoveryTicks - 1);
			DoctorAbilityState nextState = ((d.state == DoctorAbilityState.DISCHARGE_CANCEL_SLOW
					|| d.state == DoctorAbilityState.DISCHARGE_POST_SLOW) && nextSlow == 0)
					? DoctorAbilityState.IDLE
					: d.state;
			doctorAbility = new DoctorAbilitySnapshot(
					nextState,
					nextCharge,
					d.chargeMaxTicks,
					nextSlow,
					Math.max(0, d.dischargeCdTicks - 1),
					d.dischargeCdMaxTicks,
					Math.max(0, d.screamCdTicks - 1),
					d.screamCdMaxTicks,
					d.lockReason
			);
		}
	}

	public static void resetOnDisconnect() {
		ROSTER.clear();
		CACHED_SURVIVORS.clear();
		cachedTotalChairStages = 0;
		cachedMaxChairStages = 0;
		EXIT_MARKERS.clear();
		GROUND_ITEMS.clear();
		INVENTORY_SLOTS.clear();
		PLAYERS_IN_VENT.clear();
		lobbyState = LobbyStateSnapshot.DEFAULT;
		matchEndPayload = null;
		matchEndTicksRemaining = 0;
		selectedSlot = 0;
		objectiveProgressActive = false;
		objectiveProgressLabelKey = "";
		objectiveProgressTicks = 0;
		objectiveProgressTotalTicks = 1;
		helicopterState = null;
		elevatorState = null;
		sewerState = null;
		soloEscapeState = SoloEscapeSnapshot.DORMANT;
		doctorAbility = DoctorAbilitySnapshot.IDLE;
		terrorRadius = TerrorRadiusSnapshot.NONE;
	}

	// ---- Phase 5 Escape State Accessors & Mutators ----

	public static HospitalConfig getEscapeConfig() {
		return ESCAPE_CONFIG;
	}

	public static void applyEscapeConfig(HospitalConfig.EscapeSettings s) {
		ESCAPE_CONFIG.applyEscapeSettings(s);
	}

	public static void applyGroundItemsFull(List<HospitalPayloads.GroundItemNetEntry> items) {
		GROUND_ITEMS.clear();
		if (items != null) {
			for (HospitalPayloads.GroundItemNetEntry e : items) {
				GROUND_ITEMS.put(e.instanceId(), e);
			}
		}
	}

	public static void applyGroundItemDelta(HospitalPayloads.GroundItemDeltaPayload p) {
		if (p.added() && p.entry() != null) {
			GROUND_ITEMS.put(p.entry().instanceId(), p.entry());
		} else if (!p.added() && p.removeId() != null) {
			GROUND_ITEMS.remove(p.removeId());
		}
	}

	public static java.util.Collection<HospitalPayloads.GroundItemNetEntry> getGroundItems() {
		return Collections.unmodifiableCollection(GROUND_ITEMS.values());
	}

	public static void applyInventory(HospitalPayloads.SyncInventoryPayload p) {
		selectedSlot = Math.max(0, p.selectedSlot());
		INVENTORY_SLOTS.clear();
		if (p.slots() != null) {
			INVENTORY_SLOTS.addAll(p.slots());
		}
	}

	public static int getSelectedSlot() {
		return selectedSlot;
	}

	public static List<HospitalPayloads.InventorySlotNetEntry> getInventorySlots() {
		return Collections.unmodifiableList(INVENTORY_SLOTS);
	}

	public static void applyObjectiveProgress(HospitalPayloads.SyncObjectiveProgressPayload p) {
		objectiveProgressActive = p.active();
		objectiveProgressLabelKey = p.labelKey() == null ? "" : p.labelKey();
		objectiveProgressTicks = Math.max(0, p.progressTicks());
		objectiveProgressTotalTicks = Math.max(1, p.totalTicks());
	}

	public static boolean isObjectiveProgressActive() {
		return objectiveProgressActive;
	}

	public static String getObjectiveProgressLabelKey() {
		return objectiveProgressLabelKey;
	}

	public static float getObjectiveProgressFraction() {
		return Math.max(0.0f, Math.min(1.0f, objectiveProgressTicks / (float) objectiveProgressTotalTicks));
	}

	public static void applyHelicopterState(HospitalPayloads.HelicopterStatePayload p) {
		helicopterState = p;
	}

	public static HospitalPayloads.HelicopterStatePayload getHelicopterState() {
		return helicopterState;
	}

	public static void applyElevatorState(HospitalPayloads.ElevatorStatePayload p) {
		elevatorState = p;
	}

	public static HospitalPayloads.ElevatorStatePayload getElevatorState() {
		return elevatorState;
	}

	public static void applySewerState(HospitalPayloads.SewerStatePayload p) {
		sewerState = p;
	}

	public static HospitalPayloads.SewerStatePayload getSewerState() {
		return sewerState;
	}

	public static void applySoloEscapeState(HospitalPayloads.SoloEscapeStatePayload p) {
		if (p == null) {
			soloEscapeState = SoloEscapeSnapshot.DORMANT;
			return;
		}
		soloEscapeState = new SoloEscapeSnapshot(
				p.routeType() == null ? "NONE" : p.routeType(),
				p.phase() == null ? "DORMANT" : p.phase(),
				p.hasPos(),
				p.pos() == null ? BlockPos.ZERO : p.pos().immutable(),
				p.facing() == null ? "north" : p.facing(),
				p.ambientRadius()
		);
	}

	public static SoloEscapeSnapshot getSoloEscapeState() {
		return soloEscapeState;
	}

	public static void applyVentTransit(UUID playerId, boolean inVent) {
		if (playerId == null) {
			return;
		}
		if (inVent) {
			PLAYERS_IN_VENT.add(playerId);
		} else {
			PLAYERS_IN_VENT.remove(playerId);
		}
	}

	public static boolean isPlayerInVent(UUID playerId) {
		return playerId != null && PLAYERS_IN_VENT.contains(playerId);
	}
}
