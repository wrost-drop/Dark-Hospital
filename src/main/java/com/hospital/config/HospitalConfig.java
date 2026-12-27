package com.hospital.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class HospitalConfig {
	public static final int CURRENT_CONFIG_VERSION = 2;
	private static final Logger LOGGER = LoggerFactory.getLogger("hospital/config");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public int configVersion = CURRENT_CONFIG_VERSION;

	// Movement (-30% global scaling: Survivors 70% vanilla, Doctor 1.15x faster than Survivor sprint = 80.5% vanilla sprint)
	public double survivorWalkSpeedMultiplier = 0.70;
	public double survivorSprintMultiplier = 1.30;
	public double doctorSpeedMultiplierOverSprint = 1.15;

	// Chase / Windows / Pallets
	public double survivorHitBoostSeconds = 3.0;
	public double palletStunSeconds = 2.0;
	public double palletStunBlindnessSeconds = 2.0;
	public double palletStunWidthBlocks = 1.8;
	public double palletStunLengthBlocks = 3.0;
	public double palletBreakSeconds = 1.5;
	public double palletSlowVaultSeconds = 2.0;
	public double palletFastVaultSeconds = 0.65;
	public double palletInteractReachBlocks = 1.85;
	public int palletDropAnimTicks = 5;
	public boolean palletLoudNoiseOnDrop = true;
	public boolean palletLoudNoiseOnFastVault = true;
	public int defaultPalletWidthBlocks = 3;

	// Window Vault Mechanics (Phase 2A)
	public double survivorFastVaultSeconds = 0.65;
	public double survivorMediumVaultSeconds = 1.0;
	public double survivorSlowVaultSeconds = 2.0;
	public double doctorVaultSeconds = 1.2;
	public double windowFastVaultHalfAngleDeg = 45.0;
	public int windowFastVaultMinSprintTicks = 4;
	public double windowFastVaultConeGraceBlocks = 0.35;
	public double windowVaultReachBlocks = 1.65;
	public double windowLoudNoiseRadiusBlocks = 40.0;
	public double windowLoudNoiseDurationSeconds = 3.0;
	public int windowVaultLockThreshold = 3;
	public double windowVaultLockSeconds = 30.0;
	public boolean windowLockAffectsDoctor = false;
	public boolean disableVanillaJumpInMatch = true;

	// Electric Chairs, Combat & Healing (Phase 3 — all constants exposed)
	public double lungeDistanceBlocks = 2.0;
	public int lungeDurationTicks = 6;
	public double lungeForwardReachBlocks = 2.15;
	public double lungeHalfWidthBlocks = 0.85;
	public double doctorHitLockSeconds = 2.5;
	public double doctorMissSlowSeconds = 0.7;
	public double doctorMissSlowFraction = 0.80;
	public double survivorHitBoostMultiplier = 1.50;
	public boolean enforceRoleCameraInMatch = true;
	public double survivorCameraDistanceBlocks = 2.8;
	public double bloodTrailDurationSeconds = 5.0;
	public double bloodTrailBroadcastRangeBlocks = 40.0;
	public double groanIntervalMinSeconds = 3.5;
	public double groanIntervalMaxSeconds = 5.5;
	public double chairStageSeconds = 90.0;
	public double chairRescueSeconds = 1.0;
	public double chairRescueReachBlocks = 2.25;
	public double chairExecutionSeconds = 2.0;
	public double postRescueInvulnerabilitySeconds = 5.0;
	public double healDurationSeconds = 16.0;
	public double healReachBlocks = 2.25;
	public double chairSkillCheckIntervalMinSeconds = 4.0;
	public double chairSkillCheckIntervalMaxSeconds = 6.0;
	public double chairSkillCheckFailPenaltySeconds = 10.0;
	public double skillCheckSweepSeconds = 1.10;
	public double skillCheckZoneWidth = 0.16;
	public double skillCheckLatencyGrace = 0.05;
	public double chairCorpseDurationSeconds = 300.0;
	public double chairDissolveSeconds = 2.0;
	public boolean autoExecuteWhenAllSurvivorsOnChair = true;

	// Doctor Abilities, Scratch Marks, Terror Radius & Auras (Phase 4)
	public double dischargeChargeSeconds = 1.0;
	public double dischargeRangeBlocks = 5.0;
	public double dischargeWidthBlocks = 1.4;
	public double dischargeChargeSlowFraction = 0.15;
	public double dischargeCancelSlowSeconds = 0.5;
	public double dischargePostFireSlowSeconds = 0.8;
	public double dischargeCooldownSeconds = 6.0;
	// Legacy fields retained for JSON/test compatibility; Discharge no longer splits healthy/injured or slows Survivors.
	public double dischargeHealthyHitCooldownSeconds = 12.0;
	public double dischargeInjuredSlowFraction = 0.30;
	public double dischargeInjuredSlowSeconds = 2.0;
	public double dischargeBlockInteractSeconds = 1.5;

	public double wailingScreamChargeSeconds = 3.0;
	public double wailingScreamChargeSlowFraction = 0.30;
	public double wailingScreamCooldownSeconds = 40.0;
	public double wailingScreamAuraSeconds = 2.0;
	public double wailingScreamLoudNoiseSeconds = 3.0;

	public double terrorRadiusBlocks = 15.0;
	public boolean visualHeartbeatEnabled = true;
	public double scratchMarkDurationSeconds = 5.0;
	public boolean scratchMarksDoctorOnly = true;
	public boolean enableSurvivorChaseAuras = true;
	public double survivorChaseAuraRadiusBlocks = 8.0;
	public boolean showDefaultAbilityHud = true;
	public boolean enforceHospitalAtmosphere = true;

	// Progression & Escapes (Phase 5)
	public int survivorMaxObjectiveItems = 3;
	public int requiredPrerequisiteDepth = 2;
	public double rareTier1DirectDropChance = 0.15;
	public boolean consumeKeysOnUnlock = true;
	public double elevatorTravelSeconds = 10.0;
	public double elevatorDoorOpenSeconds = 2.0;
	public int helicopterFuelRequired = 5;
	public double helicopterInstallSeconds = 1.0;
	public double helicopterTakeoffDelaySeconds = 2.5;
	public double helicopterEjectHoldSeconds = 2.0;
	public boolean helicopterEjectInjuresSurvivors = false;
	public double helicopterScreamBlockRadiusBlocks = 8.0;
	public double helicopterScreamBlockSeconds = 10.0;
	public double sewerActionSeconds = 2.0;
	public double ventTravelSeconds = 3.0;
	public double groundItemPickupReachBlocks = 2.6;
	public double groundItemGlowRadiusBlocks = 10.0;
	public boolean autoEndMatchWhenAllResolved = true;
	public double matchEndingDurationSeconds = 10.0;
	public long escapeSeedOverride = 0L;

	// Special Items (Medkit & Pebble — v0.6.2)
	public int medkitMaxCharges = 16;
	public double medkitSelfHealSpeedMultiplier = 0.75;
	public int medkitSpawnCount = 3;
	public int pebbleSpawnCount = 6;
	public double pebbleStunSeconds = 1.0;
	public double pebbleThrowSpeed = 1.35;

	// Lobby & Doctor Red Stain (Phase 6)
	public int lobbyMaxSurvivors = 4;
	public boolean hasCustomLobbySpawn = false;
	public double customLobbySpawnX = -152.5;
	public double customLobbySpawnY = 10.0;
	public double customLobbySpawnZ = 45.5;
	public float customLobbySpawnYaw = 180.0f;
	public boolean redStainEnabled = true;
	public double redStainLengthBlocks = 2.0;
	public double redStainWidthBlocks = 1.5;
	public double redStainOpacity = 0.65;
	public boolean redStainVisibleToDoctor = false;

	// Floor bands matching Hospital_Blockout feet Y (Sewer=-5, B1=1, F1=10, F2=19, Roof=28)
	public double basementToFloor1MidpointY = 5.5;
	public double floor1ToFloor2MidpointY = 14.5;
	public double floor2ToRoofMidpointY = 23.5;

	private transient Path sourcePath;

	public double getDoctorWalkSpeedMultiplier() {
		return this.survivorWalkSpeedMultiplier * this.survivorSprintMultiplier * this.doctorSpeedMultiplierOverSprint;
	}

	public void sanitize() {
		this.survivorFastVaultSeconds = clamp(this.survivorFastVaultSeconds, 0.20, 5.0);
		this.survivorMediumVaultSeconds = clamp(this.survivorMediumVaultSeconds, 0.20, 5.0);
		this.survivorSlowVaultSeconds = clamp(this.survivorSlowVaultSeconds, 0.20, 5.0);
		this.doctorVaultSeconds = clamp(this.doctorVaultSeconds, 0.20, 5.0);
		this.windowFastVaultHalfAngleDeg = clamp(this.windowFastVaultHalfAngleDeg, 10.0, 80.0);
		this.windowFastVaultMinSprintTicks = Math.max(0, Math.min(20, this.windowFastVaultMinSprintTicks));
		this.windowFastVaultConeGraceBlocks = clamp(this.windowFastVaultConeGraceBlocks, 0.0, 1.0);
		this.windowVaultReachBlocks = clamp(this.windowVaultReachBlocks, 0.8, 3.5);
		this.windowLoudNoiseRadiusBlocks = clamp(this.windowLoudNoiseRadiusBlocks, 5.0, 128.0);
		this.windowLoudNoiseDurationSeconds = clamp(this.windowLoudNoiseDurationSeconds, 0.5, 15.0);
		this.windowVaultLockThreshold = Math.max(1, Math.min(20, this.windowVaultLockThreshold));
		this.windowVaultLockSeconds = clamp(this.windowVaultLockSeconds, 3.0, 180.0);

		// Pallet bounds
		this.palletStunSeconds = clamp(this.palletStunSeconds, 0.25, 10.0);
		this.palletStunBlindnessSeconds = clamp(this.palletStunBlindnessSeconds, 0.0, 10.0);
		this.palletStunWidthBlocks = clamp(this.palletStunWidthBlocks, 1.0, 4.0);
		this.palletStunLengthBlocks = clamp(this.palletStunLengthBlocks, 2.0, 5.0);
		this.palletBreakSeconds = clamp(this.palletBreakSeconds, 0.30, 8.0);
		this.palletSlowVaultSeconds = clamp(this.palletSlowVaultSeconds, 0.20, 5.0);
		this.palletFastVaultSeconds = clamp(this.palletFastVaultSeconds, 0.20, 5.0);
		this.palletInteractReachBlocks = clamp(this.palletInteractReachBlocks, 1.0, 3.5);
		this.palletDropAnimTicks = Math.max(1, Math.min(20, this.palletDropAnimTicks));

		// Combat / Camera / Healing / Electric Chair bounds
		this.lungeDistanceBlocks = clamp(this.lungeDistanceBlocks, 0.5, 4.0);
		this.lungeDurationTicks = Math.max(3, Math.min(15, this.lungeDurationTicks));
		this.lungeForwardReachBlocks = clamp(this.lungeForwardReachBlocks, 0.8, 3.0);
		this.lungeHalfWidthBlocks = clamp(this.lungeHalfWidthBlocks, 0.25, 1.5);
		this.doctorHitLockSeconds = clamp(this.doctorHitLockSeconds, 0.5, 6.0);
		this.doctorMissSlowSeconds = clamp(this.doctorMissSlowSeconds, 0.2, 3.0);
		this.doctorMissSlowFraction = clamp(this.doctorMissSlowFraction, 0.10, 0.95);
		this.survivorHitBoostSeconds = clamp(this.survivorHitBoostSeconds, 0.5, 6.0);
		this.survivorHitBoostMultiplier = clamp(this.survivorHitBoostMultiplier, 1.05, 2.0);
		this.survivorCameraDistanceBlocks = clamp(this.survivorCameraDistanceBlocks, 1.5, 5.0);
		this.bloodTrailDurationSeconds = clamp(this.bloodTrailDurationSeconds, 1.0, 15.0);
		this.bloodTrailBroadcastRangeBlocks = clamp(this.bloodTrailBroadcastRangeBlocks, 10.0, 128.0);
		this.groanIntervalMinSeconds = clamp(this.groanIntervalMinSeconds, 1.0, 15.0);
		this.groanIntervalMaxSeconds = clamp(this.groanIntervalMaxSeconds, 1.0, 20.0);
		if (this.groanIntervalMaxSeconds < this.groanIntervalMinSeconds) {
			this.groanIntervalMaxSeconds = this.groanIntervalMinSeconds;
		}
		this.healDurationSeconds = clamp(this.healDurationSeconds, 3.0, 40.0);
		this.healReachBlocks = clamp(this.healReachBlocks, 1.2, 4.0);
		this.chairStageSeconds = clamp(this.chairStageSeconds, 15.0, 180.0);
		this.chairRescueSeconds = clamp(this.chairRescueSeconds, 0.2, 4.0);
		this.chairRescueReachBlocks = clamp(this.chairRescueReachBlocks, 1.2, 4.0);
		this.chairExecutionSeconds = clamp(this.chairExecutionSeconds, 0.5, 10.0);
		this.postRescueInvulnerabilitySeconds = clamp(this.postRescueInvulnerabilitySeconds, 0.0, 15.0);
		this.chairSkillCheckIntervalMinSeconds = clamp(this.chairSkillCheckIntervalMinSeconds, 2.0, 15.0);
		this.chairSkillCheckIntervalMaxSeconds = clamp(this.chairSkillCheckIntervalMaxSeconds, 2.0, 20.0);
		if (this.chairSkillCheckIntervalMaxSeconds < this.chairSkillCheckIntervalMinSeconds) {
			this.chairSkillCheckIntervalMaxSeconds = this.chairSkillCheckIntervalMinSeconds;
		}
		this.chairSkillCheckFailPenaltySeconds = clamp(this.chairSkillCheckFailPenaltySeconds, 1.0, 30.0);
		this.skillCheckSweepSeconds = clamp(this.skillCheckSweepSeconds, 0.5, 3.0);
		this.skillCheckZoneWidth = clamp(this.skillCheckZoneWidth, 0.06, 0.40);
		this.skillCheckLatencyGrace = clamp(this.skillCheckLatencyGrace, 0.0, 0.15);
		this.chairCorpseDurationSeconds = clamp(this.chairCorpseDurationSeconds, 10.0, 600.0);
		this.chairDissolveSeconds = clamp(this.chairDissolveSeconds, 0.5, 10.0);

		// Movement & Floor bands
		this.survivorWalkSpeedMultiplier = clamp(this.survivorWalkSpeedMultiplier, 0.40, 1.50);
		this.survivorSprintMultiplier = clamp(this.survivorSprintMultiplier, 1.0, 2.0);
		this.doctorSpeedMultiplierOverSprint = clamp(this.doctorSpeedMultiplierOverSprint, 0.80, 1.80);
		this.basementToFloor1MidpointY = clamp(this.basementToFloor1MidpointY, -50.0, 200.0);
		this.floor1ToFloor2MidpointY = clamp(this.floor1ToFloor2MidpointY, -50.0, 200.0);
		this.floor2ToRoofMidpointY = clamp(this.floor2ToRoofMidpointY, -50.0, 200.0);

		// Doctor abilities, terror radius, auras & scratch marks (Phase 4)
		this.dischargeChargeSeconds = clamp(this.dischargeChargeSeconds, 0.2, 5.0);
		this.dischargeRangeBlocks = clamp(this.dischargeRangeBlocks, 2.0, 15.0);
		this.dischargeWidthBlocks = clamp(this.dischargeWidthBlocks, 0.5, 4.0);
		this.dischargeChargeSlowFraction = clamp(this.dischargeChargeSlowFraction, 0.0, 0.80);
		this.dischargeCancelSlowSeconds = clamp(this.dischargeCancelSlowSeconds, 0.0, 3.0);
		this.dischargePostFireSlowSeconds = clamp(this.dischargePostFireSlowSeconds, 0.0, 3.0);
		this.dischargeCooldownSeconds = clamp(this.dischargeCooldownSeconds, 1.0, 60.0);
		this.dischargeHealthyHitCooldownSeconds = clamp(this.dischargeHealthyHitCooldownSeconds, 1.0, 60.0);
		this.dischargeInjuredSlowFraction = clamp(this.dischargeInjuredSlowFraction, 0.05, 0.80);
		this.dischargeInjuredSlowSeconds = clamp(this.dischargeInjuredSlowSeconds, 0.5, 10.0);
		this.dischargeBlockInteractSeconds = clamp(this.dischargeBlockInteractSeconds, 0.2, 6.0);

		this.wailingScreamChargeSeconds = clamp(this.wailingScreamChargeSeconds, 0.5, 10.0);
		this.wailingScreamChargeSlowFraction = clamp(this.wailingScreamChargeSlowFraction, 0.0, 0.80);
		this.wailingScreamCooldownSeconds = clamp(this.wailingScreamCooldownSeconds, 5.0, 180.0);
		this.wailingScreamAuraSeconds = clamp(this.wailingScreamAuraSeconds, 0.5, 15.0);
		this.wailingScreamLoudNoiseSeconds = clamp(this.wailingScreamLoudNoiseSeconds, 0.5, 15.0);

		this.terrorRadiusBlocks = clamp(this.terrorRadiusBlocks, 5.0, 40.0);
		this.scratchMarkDurationSeconds = clamp(this.scratchMarkDurationSeconds, 1.0, 20.0);
		this.survivorChaseAuraRadiusBlocks = clamp(this.survivorChaseAuraRadiusBlocks, 2.0, 24.0);

		// Phase 5 Escape Gameplay bounds
		this.survivorMaxObjectiveItems = Math.max(1, Math.min(6, this.survivorMaxObjectiveItems));
		this.requiredPrerequisiteDepth = Math.max(1, Math.min(2, this.requiredPrerequisiteDepth));
		this.rareTier1DirectDropChance = clamp(this.rareTier1DirectDropChance, 0.0, 0.5);
		this.elevatorTravelSeconds = clamp(this.elevatorTravelSeconds, 2.0, 30.0);
		this.elevatorDoorOpenSeconds = clamp(this.elevatorDoorOpenSeconds, 0.5, 10.0);
		this.helicopterFuelRequired = Math.max(1, Math.min(10, this.helicopterFuelRequired));
		this.helicopterInstallSeconds = clamp(this.helicopterInstallSeconds, 0.2, 5.0);
		this.helicopterTakeoffDelaySeconds = clamp(this.helicopterTakeoffDelaySeconds, 0.5, 10.0);
		this.helicopterEjectHoldSeconds = clamp(this.helicopterEjectHoldSeconds, 0.5, 6.0);
		this.helicopterScreamBlockRadiusBlocks = clamp(this.helicopterScreamBlockRadiusBlocks, 3.0, 24.0);
		this.helicopterScreamBlockSeconds = clamp(this.helicopterScreamBlockSeconds, 2.0, 30.0);
		this.sewerActionSeconds = clamp(this.sewerActionSeconds, 0.5, 8.0);
		this.ventTravelSeconds = clamp(this.ventTravelSeconds, 0.5, 10.0);
		this.groundItemPickupReachBlocks = clamp(this.groundItemPickupReachBlocks, 1.5, 4.5);
		this.groundItemGlowRadiusBlocks = clamp(this.groundItemGlowRadiusBlocks, 2.0, 32.0);
		this.matchEndingDurationSeconds = clamp(this.matchEndingDurationSeconds, 2.0, 20.0);

		// Special Items bounds
		this.medkitMaxCharges = Math.max(1, Math.min(64, this.medkitMaxCharges));
		this.medkitSelfHealSpeedMultiplier = clamp(this.medkitSelfHealSpeedMultiplier, 0.25, 2.0);
		this.medkitSpawnCount = Math.max(0, Math.min(12, this.medkitSpawnCount));
		this.pebbleSpawnCount = Math.max(0, Math.min(20, this.pebbleSpawnCount));
		this.pebbleStunSeconds = clamp(this.pebbleStunSeconds, 0.25, 5.0);
		this.pebbleThrowSpeed = clamp(this.pebbleThrowSpeed, 0.4, 3.0);

		// Phase 6 Lobby & Red Stain bounds
		this.lobbyMaxSurvivors = Math.max(2, Math.min(6, this.lobbyMaxSurvivors));
		this.redStainLengthBlocks = clamp(this.redStainLengthBlocks, 0.5, 6.0);
		this.redStainWidthBlocks = clamp(this.redStainWidthBlocks, 0.5, 5.0);
		this.redStainOpacity = clamp(this.redStainOpacity, 0.10, 1.0);
	}

	public CombatSettings snapshotCombatSettings() {
		return new CombatSettings(
				this.lungeDistanceBlocks,
				this.lungeDurationTicks,
				this.lungeForwardReachBlocks,
				this.lungeHalfWidthBlocks,
				this.doctorHitLockSeconds,
				this.doctorMissSlowSeconds,
				this.doctorMissSlowFraction,
				this.survivorHitBoostSeconds,
				this.survivorHitBoostMultiplier,
				this.enforceRoleCameraInMatch,
				this.survivorCameraDistanceBlocks,
				this.bloodTrailDurationSeconds,
				this.bloodTrailBroadcastRangeBlocks,
				this.groanIntervalMinSeconds,
				this.groanIntervalMaxSeconds,
				this.healDurationSeconds,
				this.healReachBlocks,
				this.chairStageSeconds,
				this.chairRescueSeconds,
				this.chairRescueReachBlocks,
				this.chairExecutionSeconds,
				this.postRescueInvulnerabilitySeconds,
				this.chairSkillCheckIntervalMinSeconds,
				this.chairSkillCheckIntervalMaxSeconds,
				this.chairSkillCheckFailPenaltySeconds,
				this.skillCheckSweepSeconds,
				this.skillCheckZoneWidth,
				this.skillCheckLatencyGrace,
				this.chairCorpseDurationSeconds,
				this.chairDissolveSeconds
		);
	}

	public void applyCombatSettings(CombatSettings s) {
		this.lungeDistanceBlocks = s.lungeDistanceBlocks();
		this.lungeDurationTicks = s.lungeDurationTicks();
		this.lungeForwardReachBlocks = s.lungeForwardReachBlocks();
		this.lungeHalfWidthBlocks = s.lungeHalfWidthBlocks();
		this.doctorHitLockSeconds = s.doctorHitLockSeconds();
		this.doctorMissSlowSeconds = s.doctorMissSlowSeconds();
		this.doctorMissSlowFraction = s.doctorMissSlowFraction();
		this.survivorHitBoostSeconds = s.survivorHitBoostSeconds();
		this.survivorHitBoostMultiplier = s.survivorHitBoostMultiplier();
		this.enforceRoleCameraInMatch = s.enforceRoleCameraInMatch();
		this.survivorCameraDistanceBlocks = s.survivorCameraDistanceBlocks();
		this.bloodTrailDurationSeconds = s.bloodTrailDurationSeconds();
		this.bloodTrailBroadcastRangeBlocks = s.bloodTrailBroadcastRangeBlocks();
		this.groanIntervalMinSeconds = s.groanIntervalMinSeconds();
		this.groanIntervalMaxSeconds = s.groanIntervalMaxSeconds();
		this.healDurationSeconds = s.healDurationSeconds();
		this.healReachBlocks = s.healReachBlocks();
		this.chairStageSeconds = s.chairStageSeconds();
		this.chairRescueSeconds = s.chairRescueSeconds();
		this.chairRescueReachBlocks = s.chairRescueReachBlocks();
		this.chairExecutionSeconds = s.chairExecutionSeconds();
		this.postRescueInvulnerabilitySeconds = s.postRescueInvulnerabilitySeconds();
		this.chairSkillCheckIntervalMinSeconds = s.chairSkillCheckIntervalMinSeconds();
		this.chairSkillCheckIntervalMaxSeconds = s.chairSkillCheckIntervalMaxSeconds();
		this.chairSkillCheckFailPenaltySeconds = s.chairSkillCheckFailPenaltySeconds();
		this.skillCheckSweepSeconds = s.skillCheckSweepSeconds();
		this.skillCheckZoneWidth = s.skillCheckZoneWidth();
		this.skillCheckLatencyGrace = s.skillCheckLatencyGrace();
		this.chairCorpseDurationSeconds = s.chairCorpseDurationSeconds();
		this.chairDissolveSeconds = s.chairDissolveSeconds();
		sanitize();
	}

	public boolean setCombatParamByName(String name, String rawValue) {
		try {
			switch (name) {
				case "lunge_distance_blocks" -> this.lungeDistanceBlocks = Double.parseDouble(rawValue);
				case "lunge_duration_ticks" -> this.lungeDurationTicks = Integer.parseInt(rawValue);
				case "lunge_forward_reach" -> this.lungeForwardReachBlocks = Double.parseDouble(rawValue);
				case "lunge_half_width" -> this.lungeHalfWidthBlocks = Double.parseDouble(rawValue);
				case "doctor_hit_lock_seconds" -> this.doctorHitLockSeconds = Double.parseDouble(rawValue);
				case "doctor_miss_slow_seconds" -> this.doctorMissSlowSeconds = Double.parseDouble(rawValue);
				case "doctor_miss_slow_fraction" -> this.doctorMissSlowFraction = Double.parseDouble(rawValue);
				case "survivor_hit_boost_seconds" -> this.survivorHitBoostSeconds = Double.parseDouble(rawValue);
				case "survivor_hit_boost_multiplier" -> this.survivorHitBoostMultiplier = Double.parseDouble(rawValue);
				case "enforce_role_camera" -> this.enforceRoleCameraInMatch = Boolean.parseBoolean(rawValue);
				case "survivor_camera_distance" -> this.survivorCameraDistanceBlocks = Double.parseDouble(rawValue);
				case "blood_trail_seconds" -> this.bloodTrailDurationSeconds = Double.parseDouble(rawValue);
				case "blood_broadcast_range" -> this.bloodTrailBroadcastRangeBlocks = Double.parseDouble(rawValue);
				case "groan_min_seconds" -> this.groanIntervalMinSeconds = Double.parseDouble(rawValue);
				case "groan_max_seconds" -> this.groanIntervalMaxSeconds = Double.parseDouble(rawValue);
				case "heal_duration_seconds" -> this.healDurationSeconds = Double.parseDouble(rawValue);
				case "heal_reach_blocks" -> this.healReachBlocks = Double.parseDouble(rawValue);
				case "chair_stage_seconds" -> this.chairStageSeconds = Double.parseDouble(rawValue);
				case "chair_rescue_seconds" -> this.chairRescueSeconds = Double.parseDouble(rawValue);
				case "chair_rescue_reach" -> this.chairRescueReachBlocks = Double.parseDouble(rawValue);
				case "chair_execution_seconds" -> this.chairExecutionSeconds = Double.parseDouble(rawValue);
				case "post_rescue_invuln_seconds" -> this.postRescueInvulnerabilitySeconds = Double.parseDouble(rawValue);
				case "skillcheck_min_seconds" -> this.chairSkillCheckIntervalMinSeconds = Double.parseDouble(rawValue);
				case "skillcheck_max_seconds" -> this.chairSkillCheckIntervalMaxSeconds = Double.parseDouble(rawValue);
				case "skillcheck_penalty_seconds" -> this.chairSkillCheckFailPenaltySeconds = Double.parseDouble(rawValue);
				case "skillcheck_sweep_seconds" -> this.skillCheckSweepSeconds = Double.parseDouble(rawValue);
				case "skillcheck_zone_width" -> this.skillCheckZoneWidth = Double.parseDouble(rawValue);
				case "skillcheck_latency_grace" -> this.skillCheckLatencyGrace = Double.parseDouble(rawValue);
				case "chair_corpse_seconds" -> this.chairCorpseDurationSeconds = Double.parseDouble(rawValue);
				case "chair_dissolve_seconds" -> this.chairDissolveSeconds = Double.parseDouble(rawValue);
				case "auto_execute_all_chaired" -> this.autoExecuteWhenAllSurvivorsOnChair = Boolean.parseBoolean(rawValue);
				default -> {
					return false;
				}
			}
			sanitize();
			return true;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	public DoctorSettings snapshotDoctorSettings() {
		return new DoctorSettings(
				this.dischargeChargeSeconds,
				this.dischargeRangeBlocks,
				this.dischargeWidthBlocks,
				this.dischargeChargeSlowFraction,
				this.dischargeCancelSlowSeconds,
				this.dischargePostFireSlowSeconds,
				this.dischargeCooldownSeconds,
				this.dischargeHealthyHitCooldownSeconds,
				this.dischargeInjuredSlowFraction,
				this.dischargeInjuredSlowSeconds,
				this.wailingScreamChargeSeconds,
				this.wailingScreamChargeSlowFraction,
				this.wailingScreamCooldownSeconds,
				this.wailingScreamAuraSeconds,
				this.wailingScreamLoudNoiseSeconds,
				this.terrorRadiusBlocks,
				this.visualHeartbeatEnabled,
				this.scratchMarkDurationSeconds,
				this.scratchMarksDoctorOnly,
				this.enableSurvivorChaseAuras,
				this.survivorChaseAuraRadiusBlocks,
				this.showDefaultAbilityHud,
				this.enforceHospitalAtmosphere,
				this.survivorWalkSpeedMultiplier,
				this.doctorSpeedMultiplierOverSprint,
				this.basementToFloor1MidpointY,
				this.floor1ToFloor2MidpointY,
				this.floor2ToRoofMidpointY,
				this.redStainEnabled,
				this.redStainLengthBlocks,
				this.redStainWidthBlocks,
				this.redStainOpacity,
				this.redStainVisibleToDoctor,
				this.dischargeBlockInteractSeconds
		);
	}

	public void applyDoctorSettings(DoctorSettings s) {
		this.dischargeChargeSeconds = s.dischargeChargeSeconds();
		this.dischargeRangeBlocks = s.dischargeRangeBlocks();
		this.dischargeWidthBlocks = s.dischargeWidthBlocks();
		this.dischargeChargeSlowFraction = s.dischargeChargeSlowFraction();
		this.dischargeCancelSlowSeconds = s.dischargeCancelSlowSeconds();
		this.dischargePostFireSlowSeconds = s.dischargePostFireSlowSeconds();
		this.dischargeCooldownSeconds = s.dischargeCooldownSeconds();
		this.dischargeHealthyHitCooldownSeconds = s.dischargeHealthyHitCooldownSeconds();
		this.dischargeInjuredSlowFraction = s.dischargeInjuredSlowFraction();
		this.dischargeInjuredSlowSeconds = s.dischargeInjuredSlowSeconds();
		this.wailingScreamChargeSeconds = s.wailingScreamChargeSeconds();
		this.wailingScreamChargeSlowFraction = s.wailingScreamChargeSlowFraction();
		this.wailingScreamCooldownSeconds = s.wailingScreamCooldownSeconds();
		this.wailingScreamAuraSeconds = s.wailingScreamAuraSeconds();
		this.wailingScreamLoudNoiseSeconds = s.wailingScreamLoudNoiseSeconds();
		this.terrorRadiusBlocks = s.terrorRadiusBlocks();
		this.visualHeartbeatEnabled = s.visualHeartbeatEnabled();
		this.scratchMarkDurationSeconds = s.scratchMarkDurationSeconds();
		this.scratchMarksDoctorOnly = s.scratchMarksDoctorOnly();
		this.enableSurvivorChaseAuras = s.enableSurvivorChaseAuras();
		this.survivorChaseAuraRadiusBlocks = s.survivorChaseAuraRadiusBlocks();
		this.showDefaultAbilityHud = s.showDefaultAbilityHud();
		this.enforceHospitalAtmosphere = s.enforceHospitalAtmosphere();
		this.survivorWalkSpeedMultiplier = s.survivorWalkSpeedMultiplier();
		this.doctorSpeedMultiplierOverSprint = s.doctorSpeedMultiplierOverSprint();
		this.basementToFloor1MidpointY = s.basementToFloor1MidpointY();
		this.floor1ToFloor2MidpointY = s.floor1ToFloor2MidpointY();
		this.floor2ToRoofMidpointY = s.floor2ToRoofMidpointY();
		this.redStainEnabled = s.redStainEnabled();
		this.redStainLengthBlocks = s.redStainLengthBlocks();
		this.redStainWidthBlocks = s.redStainWidthBlocks();
		this.redStainOpacity = s.redStainOpacity();
		this.redStainVisibleToDoctor = s.redStainVisibleToDoctor();
		this.dischargeBlockInteractSeconds = s.dischargeBlockInteractSeconds();
		sanitize();
	}

	public boolean setDoctorParamByName(String name, String rawValue) {
		try {
			switch (name) {
				case "discharge_charge_seconds" -> this.dischargeChargeSeconds = Double.parseDouble(rawValue);
				case "discharge_range_blocks" -> this.dischargeRangeBlocks = Double.parseDouble(rawValue);
				case "discharge_width_blocks" -> this.dischargeWidthBlocks = Double.parseDouble(rawValue);
				case "discharge_charge_slow" -> this.dischargeChargeSlowFraction = Double.parseDouble(rawValue);
				case "discharge_cancel_slow_seconds" -> this.dischargeCancelSlowSeconds = Double.parseDouble(rawValue);
				case "discharge_post_slow_seconds" -> this.dischargePostFireSlowSeconds = Double.parseDouble(rawValue);
				case "discharge_cooldown_seconds" -> this.dischargeCooldownSeconds = Double.parseDouble(rawValue);
				case "discharge_healthy_cd_seconds" -> this.dischargeHealthyHitCooldownSeconds = Double.parseDouble(rawValue);
				case "discharge_injured_slow" -> this.dischargeInjuredSlowFraction = Double.parseDouble(rawValue);
				case "discharge_injured_slow_seconds" -> this.dischargeInjuredSlowSeconds = Double.parseDouble(rawValue);
				case "discharge_block_interact_seconds" -> this.dischargeBlockInteractSeconds = Double.parseDouble(rawValue);
				case "scream_charge_seconds" -> this.wailingScreamChargeSeconds = Double.parseDouble(rawValue);
				case "scream_charge_slow" -> this.wailingScreamChargeSlowFraction = Double.parseDouble(rawValue);
				case "scream_cooldown_seconds" -> this.wailingScreamCooldownSeconds = Double.parseDouble(rawValue);
				case "scream_aura_seconds" -> this.wailingScreamAuraSeconds = Double.parseDouble(rawValue);
				case "scream_noise_seconds" -> this.wailingScreamLoudNoiseSeconds = Double.parseDouble(rawValue);
				case "terror_radius_blocks" -> this.terrorRadiusBlocks = Double.parseDouble(rawValue);
				case "visual_heartbeat_enabled" -> this.visualHeartbeatEnabled = Boolean.parseBoolean(rawValue);
				case "scratch_mark_seconds" -> this.scratchMarkDurationSeconds = Double.parseDouble(rawValue);
				case "scratch_marks_doctor_only" -> this.scratchMarksDoctorOnly = Boolean.parseBoolean(rawValue);
				case "enable_survivor_chase_auras" -> this.enableSurvivorChaseAuras = Boolean.parseBoolean(rawValue);
				case "chase_aura_radius_blocks" -> this.survivorChaseAuraRadiusBlocks = Double.parseDouble(rawValue);
				case "show_default_ability_hud" -> this.showDefaultAbilityHud = Boolean.parseBoolean(rawValue);
				case "enforce_hospital_atmosphere" -> this.enforceHospitalAtmosphere = Boolean.parseBoolean(rawValue);
				case "survivor_speed_multiplier" -> this.survivorWalkSpeedMultiplier = Double.parseDouble(rawValue);
				case "doctor_speed_over_sprint" -> this.doctorSpeedMultiplierOverSprint = Double.parseDouble(rawValue);
				case "floor_b1_f1_y" -> this.basementToFloor1MidpointY = Double.parseDouble(rawValue);
				case "floor_f1_f2_y" -> this.floor1ToFloor2MidpointY = Double.parseDouble(rawValue);
				case "floor_f2_roof_y" -> this.floor2ToRoofMidpointY = Double.parseDouble(rawValue);
				case "red_stain_enabled" -> this.redStainEnabled = Boolean.parseBoolean(rawValue);
				case "red_stain_length" -> this.redStainLengthBlocks = Double.parseDouble(rawValue);
				case "red_stain_width" -> this.redStainWidthBlocks = Double.parseDouble(rawValue);
				case "red_stain_opacity" -> this.redStainOpacity = Double.parseDouble(rawValue);
				case "red_stain_visible_to_doctor" -> this.redStainVisibleToDoctor = Boolean.parseBoolean(rawValue);
				default -> {
					return false;
				}
			}
			sanitize();
			return true;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	public PalletSettings snapshotPalletSettings() {
		return new PalletSettings(
				this.palletStunSeconds,
				this.palletStunBlindnessSeconds,
				this.palletStunWidthBlocks,
				this.palletStunLengthBlocks,
				this.palletBreakSeconds,
				this.palletSlowVaultSeconds,
				this.palletFastVaultSeconds,
				this.palletInteractReachBlocks,
				this.palletDropAnimTicks,
				this.palletLoudNoiseOnDrop,
				this.palletLoudNoiseOnFastVault
		);
	}

	public void applyPalletSettings(PalletSettings s) {
		this.palletStunSeconds = s.stunSeconds();
		this.palletStunBlindnessSeconds = s.blindnessSeconds();
		this.palletStunWidthBlocks = s.stunWidthBlocks();
		this.palletStunLengthBlocks = s.stunLengthBlocks();
		this.palletBreakSeconds = s.breakSeconds();
		this.palletSlowVaultSeconds = s.slowVaultSeconds();
		this.palletFastVaultSeconds = s.fastVaultSeconds();
		this.palletInteractReachBlocks = s.interactReachBlocks();
		this.palletDropAnimTicks = s.dropAnimTicks();
		this.palletLoudNoiseOnDrop = s.loudNoiseOnDrop();
		this.palletLoudNoiseOnFastVault = s.loudNoiseOnFastVault();
		sanitize();
	}

	public boolean setPalletParamByName(String name, String rawValue) {
		try {
			switch (name) {
				case "pallet_stun_seconds" -> this.palletStunSeconds = Double.parseDouble(rawValue);
				case "pallet_blindness_seconds" -> this.palletStunBlindnessSeconds = Double.parseDouble(rawValue);
				case "pallet_stun_width" -> this.palletStunWidthBlocks = Double.parseDouble(rawValue);
				case "pallet_stun_length" -> this.palletStunLengthBlocks = Double.parseDouble(rawValue);
				case "pallet_break_seconds" -> this.palletBreakSeconds = Double.parseDouble(rawValue);
				case "pallet_slow_vault_seconds" -> this.palletSlowVaultSeconds = Double.parseDouble(rawValue);
				case "pallet_fast_vault_seconds" -> this.palletFastVaultSeconds = Double.parseDouble(rawValue);
				case "pallet_reach_blocks" -> this.palletInteractReachBlocks = Double.parseDouble(rawValue);
				case "pallet_drop_anim_ticks" -> this.palletDropAnimTicks = Integer.parseInt(rawValue);
				case "pallet_noise_on_drop" -> this.palletLoudNoiseOnDrop = Boolean.parseBoolean(rawValue);
				case "pallet_noise_on_fast_vault" -> this.palletLoudNoiseOnFastVault = Boolean.parseBoolean(rawValue);
				default -> {
					return false;
				}
			}
			sanitize();
			return true;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	public WindowSettings snapshotWindowSettings() {
		return new WindowSettings(
				this.survivorFastVaultSeconds,
				this.survivorMediumVaultSeconds,
				this.survivorSlowVaultSeconds,
				this.doctorVaultSeconds,
				this.windowFastVaultHalfAngleDeg,
				this.windowFastVaultMinSprintTicks,
				this.windowFastVaultConeGraceBlocks,
				this.windowVaultReachBlocks,
				this.windowLoudNoiseRadiusBlocks,
				this.windowLoudNoiseDurationSeconds,
				this.windowVaultLockThreshold,
				this.windowVaultLockSeconds,
				this.windowLockAffectsDoctor,
				this.disableVanillaJumpInMatch
		);
	}

	public void applyWindowSettings(WindowSettings s) {
		this.survivorFastVaultSeconds = s.fastVaultSeconds();
		this.survivorMediumVaultSeconds = s.mediumVaultSeconds();
		this.survivorSlowVaultSeconds = s.slowVaultSeconds();
		this.doctorVaultSeconds = s.doctorVaultSeconds();
		this.windowFastVaultHalfAngleDeg = s.coneHalfAngleDeg();
		this.windowFastVaultMinSprintTicks = s.minSprintTicks();
		this.windowFastVaultConeGraceBlocks = s.coneGraceBlocks();
		this.windowVaultReachBlocks = s.reachBlocks();
		this.windowLoudNoiseRadiusBlocks = s.loudNoiseRadiusBlocks();
		this.windowLoudNoiseDurationSeconds = s.loudNoiseDurationSeconds();
		this.windowVaultLockThreshold = s.lockThreshold();
		this.windowVaultLockSeconds = s.lockSeconds();
		this.windowLockAffectsDoctor = s.lockAffectsDoctor();
		this.disableVanillaJumpInMatch = s.disableVanillaJumpInMatch();
		sanitize();
	}

	public boolean setWindowParamByName(String name, String rawValue) {
		try {
			switch (name) {
				case "fast_vault_seconds" -> this.survivorFastVaultSeconds = Double.parseDouble(rawValue);
				case "medium_vault_seconds" -> this.survivorMediumVaultSeconds = Double.parseDouble(rawValue);
				case "slow_vault_seconds" -> this.survivorSlowVaultSeconds = Double.parseDouble(rawValue);
				case "doctor_vault_seconds" -> this.doctorVaultSeconds = Double.parseDouble(rawValue);
				case "cone_half_angle_deg" -> this.windowFastVaultHalfAngleDeg = Double.parseDouble(rawValue);
				case "min_sprint_ticks" -> this.windowFastVaultMinSprintTicks = Integer.parseInt(rawValue);
				case "cone_grace_blocks" -> this.windowFastVaultConeGraceBlocks = Double.parseDouble(rawValue);
				case "vault_reach_blocks" -> this.windowVaultReachBlocks = Double.parseDouble(rawValue);
				case "loud_noise_radius" -> this.windowLoudNoiseRadiusBlocks = Double.parseDouble(rawValue);
				case "loud_noise_duration" -> this.windowLoudNoiseDurationSeconds = Double.parseDouble(rawValue);
				case "lock_threshold" -> this.windowVaultLockThreshold = Integer.parseInt(rawValue);
				case "lock_seconds" -> this.windowVaultLockSeconds = Double.parseDouble(rawValue);
				case "lock_affects_doctor" -> this.windowLockAffectsDoctor = Boolean.parseBoolean(rawValue);
				case "disable_vanilla_jump" -> this.disableVanillaJumpInMatch = Boolean.parseBoolean(rawValue);
				default -> {
					return false;
				}
			}
			sanitize();
			return true;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	private static double clamp(double value, double min, double max) {
		if (Double.isNaN(value) || Double.isInfinite(value)) {
			return min;
		}
		return Math.max(min, Math.min(max, value));
	}

	public static int secondsToTicks(double seconds) {
		return Math.max(1, (int) Math.round(seconds * 20.0));
	}

	public static HospitalConfig load(Path path) {
		HospitalConfig config = new HospitalConfig();
		boolean migrated = false;
		if (Files.exists(path)) {
			int rawVersion = 0;
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				com.google.gson.JsonElement parsed = com.google.gson.JsonParser.parseReader(reader);
				if (parsed != null && parsed.isJsonObject()) {
					com.google.gson.JsonObject obj = parsed.getAsJsonObject();
					if (obj.has("configVersion") && obj.get("configVersion").isJsonPrimitive()) {
						rawVersion = obj.get("configVersion").getAsInt();
					}
					HospitalConfig loaded = GSON.fromJson(obj, HospitalConfig.class);
					if (loaded != null) {
						config = loaded;
					}
				}
			} catch (Exception e) {
				LOGGER.error("Failed to read config from {}, using defaults", path, e);
			}
			// Auto-migrate stale v0.4/v0.5 configs (missing configVersion or < 2) to v0.5.1 defaults!
			if (rawVersion < CURRENT_CONFIG_VERSION) {
				LOGGER.info("Migrating Hospital config v{} -> v{} (3 inventory slots, 5 diesel fuel).",
						rawVersion, CURRENT_CONFIG_VERSION);
				config.survivorMaxObjectiveItems = 3;
				config.helicopterFuelRequired = 5;
				config.configVersion = CURRENT_CONFIG_VERSION;
				migrated = true;
			}
		} else {
			config.configVersion = CURRENT_CONFIG_VERSION;
		}
		config.sanitize();
		config.sourcePath = path;
		config.save(path);
		return config;
	}

	public void save(Path path) {
		if (path == null) {
			return;
		}
		try {
			Path parent = path.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
				GSON.toJson(this, writer);
			}
		} catch (IOException e) {
			LOGGER.error("Failed to write config to {}", path, e);
		}
	}

	public HospitalConfig reload() {
		if (this.sourcePath == null) {
			return this;
		}
		return load(this.sourcePath);
	}

	public Path getSourcePath() {
		return this.sourcePath;
	}

	public EscapeSettings snapshotEscapeSettings() {
		return new EscapeSettings(
				this.survivorMaxObjectiveItems,
				this.requiredPrerequisiteDepth,
				this.rareTier1DirectDropChance,
				this.consumeKeysOnUnlock,
				this.elevatorTravelSeconds,
				this.elevatorDoorOpenSeconds,
				this.helicopterFuelRequired,
				this.helicopterInstallSeconds,
				this.helicopterTakeoffDelaySeconds,
				this.helicopterEjectHoldSeconds,
				this.helicopterEjectInjuresSurvivors,
				this.helicopterScreamBlockRadiusBlocks,
				this.helicopterScreamBlockSeconds,
				this.sewerActionSeconds,
				this.ventTravelSeconds,
				this.groundItemPickupReachBlocks,
				this.groundItemGlowRadiusBlocks,
				this.autoEndMatchWhenAllResolved,
				this.matchEndingDurationSeconds,
				this.escapeSeedOverride
		);
	}

	public void applyEscapeSettings(EscapeSettings s) {
		this.survivorMaxObjectiveItems = s.survivorMaxObjectiveItems();
		this.requiredPrerequisiteDepth = s.requiredPrerequisiteDepth();
		this.rareTier1DirectDropChance = s.rareTier1DirectDropChance();
		this.consumeKeysOnUnlock = s.consumeKeysOnUnlock();
		this.elevatorTravelSeconds = s.elevatorTravelSeconds();
		this.elevatorDoorOpenSeconds = s.elevatorDoorOpenSeconds();
		this.helicopterFuelRequired = s.helicopterFuelRequired();
		this.helicopterInstallSeconds = s.helicopterInstallSeconds();
		this.helicopterTakeoffDelaySeconds = s.helicopterTakeoffDelaySeconds();
		this.helicopterEjectHoldSeconds = s.helicopterEjectHoldSeconds();
		this.helicopterEjectInjuresSurvivors = s.helicopterEjectInjuresSurvivors();
		this.helicopterScreamBlockRadiusBlocks = s.helicopterScreamBlockRadiusBlocks();
		this.helicopterScreamBlockSeconds = s.helicopterScreamBlockSeconds();
		this.sewerActionSeconds = s.sewerActionSeconds();
		this.ventTravelSeconds = s.ventTravelSeconds();
		this.groundItemPickupReachBlocks = s.groundItemPickupReachBlocks();
		this.groundItemGlowRadiusBlocks = s.groundItemGlowRadiusBlocks();
		this.autoEndMatchWhenAllResolved = s.autoEndMatchWhenAllResolved();
		this.matchEndingDurationSeconds = s.matchEndingDurationSeconds();
		this.escapeSeedOverride = s.escapeSeedOverride();
		sanitize();
	}

	public boolean setEscapeParamByName(String name, String rawValue) {
		try {
			switch (name) {
				case "survivor_max_items" -> this.survivorMaxObjectiveItems = Integer.parseInt(rawValue);
				case "prerequisite_depth" -> this.requiredPrerequisiteDepth = Integer.parseInt(rawValue);
				case "rare_tier1_chance" -> this.rareTier1DirectDropChance = Double.parseDouble(rawValue);
				case "consume_keys_on_unlock" -> this.consumeKeysOnUnlock = Boolean.parseBoolean(rawValue);
				case "elevator_travel_seconds" -> this.elevatorTravelSeconds = Double.parseDouble(rawValue);
				case "elevator_door_open_seconds" -> this.elevatorDoorOpenSeconds = Double.parseDouble(rawValue);
				case "helicopter_fuel_required" -> this.helicopterFuelRequired = Integer.parseInt(rawValue);
				case "helicopter_install_seconds" -> this.helicopterInstallSeconds = Double.parseDouble(rawValue);
				case "helicopter_takeoff_delay_seconds" -> this.helicopterTakeoffDelaySeconds = Double.parseDouble(rawValue);
				case "helicopter_eject_hold_seconds" -> this.helicopterEjectHoldSeconds = Double.parseDouble(rawValue);
				case "helicopter_eject_injures" -> this.helicopterEjectInjuresSurvivors = Boolean.parseBoolean(rawValue);
				case "helicopter_scream_block_radius" -> this.helicopterScreamBlockRadiusBlocks = Double.parseDouble(rawValue);
				case "helicopter_scream_block_seconds" -> this.helicopterScreamBlockSeconds = Double.parseDouble(rawValue);
				case "sewer_action_seconds" -> this.sewerActionSeconds = Double.parseDouble(rawValue);
				case "vent_travel_seconds" -> this.ventTravelSeconds = Double.parseDouble(rawValue);
				case "ground_item_pickup_reach" -> this.groundItemPickupReachBlocks = Double.parseDouble(rawValue);
				case "ground_item_glow_radius" -> this.groundItemGlowRadiusBlocks = Double.parseDouble(rawValue);
				case "auto_end_match" -> this.autoEndMatchWhenAllResolved = Boolean.parseBoolean(rawValue);
				case "match_ending_seconds" -> this.matchEndingDurationSeconds = Double.parseDouble(rawValue);
				case "escape_seed_override" -> this.escapeSeedOverride = Long.parseLong(rawValue);
				case "lobby_max_survivors" -> this.lobbyMaxSurvivors = Integer.parseInt(rawValue);
				case "medkit_max_charges" -> this.medkitMaxCharges = Integer.parseInt(rawValue);
				case "medkit_self_heal_speed" -> this.medkitSelfHealSpeedMultiplier = Double.parseDouble(rawValue);
				case "medkit_spawn_count" -> this.medkitSpawnCount = Integer.parseInt(rawValue);
				case "pebble_spawn_count" -> this.pebbleSpawnCount = Integer.parseInt(rawValue);
				case "pebble_stun_seconds" -> this.pebbleStunSeconds = Double.parseDouble(rawValue);
				case "pebble_throw_speed" -> this.pebbleThrowSpeed = Double.parseDouble(rawValue);
				default -> {
					return false;
				}
			}
			sanitize();
			return true;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	public record EscapeSettings(
			int survivorMaxObjectiveItems,
			int requiredPrerequisiteDepth,
			double rareTier1DirectDropChance,
			boolean consumeKeysOnUnlock,
			double elevatorTravelSeconds,
			double elevatorDoorOpenSeconds,
			int helicopterFuelRequired,
			double helicopterInstallSeconds,
			double helicopterTakeoffDelaySeconds,
			double helicopterEjectHoldSeconds,
			boolean helicopterEjectInjuresSurvivors,
			double helicopterScreamBlockRadiusBlocks,
			double helicopterScreamBlockSeconds,
			double sewerActionSeconds,
			double ventTravelSeconds,
			double groundItemPickupReachBlocks,
			double groundItemGlowRadiusBlocks,
			boolean autoEndMatchWhenAllResolved,
			double matchEndingDurationSeconds,
			long escapeSeedOverride
	) {
		public static EscapeSettings defaults() {
			return new HospitalConfig().snapshotEscapeSettings();
		}
	}

	public record WindowSettings(
			double fastVaultSeconds,
			double mediumVaultSeconds,
			double slowVaultSeconds,
			double doctorVaultSeconds,
			double coneHalfAngleDeg,
			int minSprintTicks,
			double coneGraceBlocks,
			double reachBlocks,
			double loudNoiseRadiusBlocks,
			double loudNoiseDurationSeconds,
			int lockThreshold,
			double lockSeconds,
			boolean lockAffectsDoctor,
			boolean disableVanillaJumpInMatch
	) {
		public static WindowSettings defaults() {
			return new HospitalConfig().snapshotWindowSettings();
		}
	}

	public record PalletSettings(
			double stunSeconds,
			double blindnessSeconds,
			double stunWidthBlocks,
			double stunLengthBlocks,
			double breakSeconds,
			double slowVaultSeconds,
			double fastVaultSeconds,
			double interactReachBlocks,
			int dropAnimTicks,
			boolean loudNoiseOnDrop,
			boolean loudNoiseOnFastVault
	) {
		public static PalletSettings defaults() {
			return new HospitalConfig().snapshotPalletSettings();
		}
	}

	public record CombatSettings(
			double lungeDistanceBlocks,
			int lungeDurationTicks,
			double lungeForwardReachBlocks,
			double lungeHalfWidthBlocks,
			double doctorHitLockSeconds,
			double doctorMissSlowSeconds,
			double doctorMissSlowFraction,
			double survivorHitBoostSeconds,
			double survivorHitBoostMultiplier,
			boolean enforceRoleCameraInMatch,
			double survivorCameraDistanceBlocks,
			double bloodTrailDurationSeconds,
			double bloodTrailBroadcastRangeBlocks,
			double groanIntervalMinSeconds,
			double groanIntervalMaxSeconds,
			double healDurationSeconds,
			double healReachBlocks,
			double chairStageSeconds,
			double chairRescueSeconds,
			double chairRescueReachBlocks,
			double chairExecutionSeconds,
			double postRescueInvulnerabilitySeconds,
			double chairSkillCheckIntervalMinSeconds,
			double chairSkillCheckIntervalMaxSeconds,
			double chairSkillCheckFailPenaltySeconds,
			double skillCheckSweepSeconds,
			double skillCheckZoneWidth,
			double skillCheckLatencyGrace,
			double chairCorpseDurationSeconds,
			double chairDissolveSeconds
	) {
		public static CombatSettings defaults() {
			return new HospitalConfig().snapshotCombatSettings();
		}
	}

	public record DoctorSettings(
			double dischargeChargeSeconds,
			double dischargeRangeBlocks,
			double dischargeWidthBlocks,
			double dischargeChargeSlowFraction,
			double dischargeCancelSlowSeconds,
			double dischargePostFireSlowSeconds,
			double dischargeCooldownSeconds,
			double dischargeHealthyHitCooldownSeconds,
			double dischargeInjuredSlowFraction,
			double dischargeInjuredSlowSeconds,
			double wailingScreamChargeSeconds,
			double wailingScreamChargeSlowFraction,
			double wailingScreamCooldownSeconds,
			double wailingScreamAuraSeconds,
			double wailingScreamLoudNoiseSeconds,
			double terrorRadiusBlocks,
			boolean visualHeartbeatEnabled,
			double scratchMarkDurationSeconds,
			boolean scratchMarksDoctorOnly,
			boolean enableSurvivorChaseAuras,
			double survivorChaseAuraRadiusBlocks,
			boolean showDefaultAbilityHud,
			boolean enforceHospitalAtmosphere,
			double survivorWalkSpeedMultiplier,
			double doctorSpeedMultiplierOverSprint,
			double basementToFloor1MidpointY,
			double floor1ToFloor2MidpointY,
			double floor2ToRoofMidpointY,
			boolean redStainEnabled,
			double redStainLengthBlocks,
			double redStainWidthBlocks,
			double redStainOpacity,
			boolean redStainVisibleToDoctor,
			double dischargeBlockInteractSeconds
	) {
		public static DoctorSettings defaults() {
			return new HospitalConfig().snapshotDoctorSettings();
		}
	}
}
