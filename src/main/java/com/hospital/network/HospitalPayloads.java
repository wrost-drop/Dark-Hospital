package com.hospital.network;

import com.hospital.HospitalMod;
import com.hospital.config.HospitalConfig.CombatSettings;
import com.hospital.config.HospitalConfig.DoctorSettings;
import com.hospital.config.HospitalConfig.EscapeSettings;
import com.hospital.config.HospitalConfig.PalletSettings;
import com.hospital.config.HospitalConfig.WindowSettings;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class HospitalPayloads {
	public static final StreamCodec<RegistryFriendlyByteBuf, WindowSettings> WINDOW_SETTINGS_CODEC = StreamCodec.of(
			(buf, s) -> {
				buf.writeDouble(s.fastVaultSeconds());
				buf.writeDouble(s.mediumVaultSeconds());
				buf.writeDouble(s.slowVaultSeconds());
				buf.writeDouble(s.doctorVaultSeconds());
				buf.writeDouble(s.coneHalfAngleDeg());
				buf.writeVarInt(s.minSprintTicks());
				buf.writeDouble(s.coneGraceBlocks());
				buf.writeDouble(s.reachBlocks());
				buf.writeDouble(s.loudNoiseRadiusBlocks());
				buf.writeDouble(s.loudNoiseDurationSeconds());
				buf.writeVarInt(s.lockThreshold());
				buf.writeDouble(s.lockSeconds());
				buf.writeBoolean(s.lockAffectsDoctor());
				buf.writeBoolean(s.disableVanillaJumpInMatch());
			},
			buf -> new WindowSettings(
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readVarInt(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readVarInt(),
					buf.readDouble(),
					buf.readBoolean(),
					buf.readBoolean()
			)
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, PalletSettings> PALLET_SETTINGS_CODEC = StreamCodec.of(
			(buf, s) -> {
				buf.writeDouble(s.stunSeconds());
				buf.writeDouble(s.blindnessSeconds());
				buf.writeDouble(s.stunWidthBlocks());
				buf.writeDouble(s.stunLengthBlocks());
				buf.writeDouble(s.breakSeconds());
				buf.writeDouble(s.slowVaultSeconds());
				buf.writeDouble(s.fastVaultSeconds());
				buf.writeDouble(s.interactReachBlocks());
				buf.writeVarInt(s.dropAnimTicks());
				buf.writeBoolean(s.loudNoiseOnDrop());
				buf.writeBoolean(s.loudNoiseOnFastVault());
			},
			buf -> new PalletSettings(
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readVarInt(),
					buf.readBoolean(),
					buf.readBoolean()
			)
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, CombatSettings> COMBAT_SETTINGS_CODEC = StreamCodec.of(
			(buf, s) -> {
				buf.writeDouble(s.lungeDistanceBlocks());
				buf.writeVarInt(s.lungeDurationTicks());
				buf.writeDouble(s.lungeForwardReachBlocks());
				buf.writeDouble(s.lungeHalfWidthBlocks());
				buf.writeDouble(s.doctorHitLockSeconds());
				buf.writeDouble(s.doctorMissSlowSeconds());
				buf.writeDouble(s.doctorMissSlowFraction());
				buf.writeDouble(s.survivorHitBoostSeconds());
				buf.writeDouble(s.survivorHitBoostMultiplier());
				buf.writeBoolean(s.enforceRoleCameraInMatch());
				buf.writeDouble(s.survivorCameraDistanceBlocks());
				buf.writeDouble(s.bloodTrailDurationSeconds());
				buf.writeDouble(s.bloodTrailBroadcastRangeBlocks());
				buf.writeDouble(s.groanIntervalMinSeconds());
				buf.writeDouble(s.groanIntervalMaxSeconds());
				buf.writeDouble(s.healDurationSeconds());
				buf.writeDouble(s.healReachBlocks());
				buf.writeDouble(s.chairStageSeconds());
				buf.writeDouble(s.chairRescueSeconds());
				buf.writeDouble(s.chairRescueReachBlocks());
				buf.writeDouble(s.chairExecutionSeconds());
				buf.writeDouble(s.postRescueInvulnerabilitySeconds());
				buf.writeDouble(s.chairSkillCheckIntervalMinSeconds());
				buf.writeDouble(s.chairSkillCheckIntervalMaxSeconds());
				buf.writeDouble(s.chairSkillCheckFailPenaltySeconds());
				buf.writeDouble(s.skillCheckSweepSeconds());
				buf.writeDouble(s.skillCheckZoneWidth());
				buf.writeDouble(s.skillCheckLatencyGrace());
				buf.writeDouble(s.chairCorpseDurationSeconds());
				buf.writeDouble(s.chairDissolveSeconds());
			},
			buf -> new CombatSettings(
					buf.readDouble(),
					buf.readVarInt(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readBoolean(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble()
			)
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, DoctorSettings> DOCTOR_SETTINGS_CODEC = StreamCodec.of(
			(buf, s) -> {
				buf.writeDouble(s.dischargeChargeSeconds());
				buf.writeDouble(s.dischargeRangeBlocks());
				buf.writeDouble(s.dischargeWidthBlocks());
				buf.writeDouble(s.dischargeChargeSlowFraction());
				buf.writeDouble(s.dischargeCancelSlowSeconds());
				buf.writeDouble(s.dischargePostFireSlowSeconds());
				buf.writeDouble(s.dischargeCooldownSeconds());
				buf.writeDouble(s.wailingScreamChargeSeconds());
				buf.writeDouble(s.wailingScreamChargeSlowFraction());
				buf.writeDouble(s.wailingScreamCooldownSeconds());
				buf.writeDouble(s.wailingScreamAuraSeconds());
				buf.writeDouble(s.wailingScreamLoudNoiseSeconds());
				buf.writeDouble(s.terrorRadiusBlocks());
				buf.writeBoolean(s.visualHeartbeatEnabled());
				buf.writeDouble(s.scratchMarkDurationSeconds());
				buf.writeBoolean(s.scratchMarksDoctorOnly());
				buf.writeBoolean(s.enableSurvivorChaseAuras());
				buf.writeDouble(s.survivorChaseAuraRadiusBlocks());
				buf.writeBoolean(s.showDefaultAbilityHud());
				buf.writeBoolean(s.enforceHospitalAtmosphere());
				buf.writeDouble(s.survivorWalkSpeedMultiplier());
				buf.writeDouble(s.doctorSpeedMultiplierOverSprint());
				buf.writeDouble(s.basementToFloor1MidpointY());
				buf.writeDouble(s.floor1ToFloor2MidpointY());
				buf.writeDouble(s.floor2ToRoofMidpointY());
				buf.writeBoolean(s.redStainEnabled());
				buf.writeDouble(s.redStainLengthBlocks());
				buf.writeDouble(s.redStainWidthBlocks());
				buf.writeDouble(s.redStainOpacity());
				buf.writeBoolean(s.redStainVisibleToDoctor());
				buf.writeDouble(s.dischargeBlockInteractSeconds());
			},
			buf -> new DoctorSettings(
					buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
					buf.readDouble(), buf.readDouble(),
					buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
					buf.readDouble(), buf.readBoolean(), buf.readDouble(), buf.readBoolean(), buf.readBoolean(),
					buf.readDouble(), buf.readBoolean(), buf.readBoolean(), buf.readDouble(), buf.readDouble(),
					buf.readDouble(), buf.readDouble(), buf.readDouble(),
					buf.readBoolean(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readBoolean(),
					buf.readDouble()
			)
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, EscapeSettings> ESCAPE_SETTINGS_CODEC = StreamCodec.of(
			(buf, s) -> {
				buf.writeVarInt(s.survivorMaxObjectiveItems());
				buf.writeDouble(s.rareTier1DirectDropChance());
				buf.writeBoolean(s.consumeKeysOnUnlock());
				buf.writeDouble(s.elevatorTravelSeconds());
				buf.writeVarInt(s.helicopterFuelRequired());
				buf.writeDouble(s.helicopterInstallSeconds());
				buf.writeDouble(s.helicopterTakeoffDelaySeconds());
				buf.writeDouble(s.helicopterEjectHoldSeconds());
				buf.writeBoolean(s.helicopterEjectInjuresSurvivors());
				buf.writeDouble(s.helicopterScreamBlockRadiusBlocks());
				buf.writeDouble(s.helicopterScreamBlockSeconds());
				buf.writeDouble(s.sewerActionSeconds());
				buf.writeDouble(s.ventTravelSeconds());
				buf.writeDouble(s.groundItemPickupReachBlocks());
				buf.writeDouble(s.groundItemGlowRadiusBlocks());
				buf.writeBoolean(s.autoEndMatchWhenAllResolved());
				buf.writeDouble(s.matchEndingDurationSeconds());
				buf.writeLong(s.escapeSeedOverride());
				buf.writeVarInt(s.medkitMaxCharges());
				buf.writeDouble(s.medkitSelfHealSpeedMultiplier());
				buf.writeVarInt(s.medkitSpawnCount());
				buf.writeVarInt(s.pebbleSpawnCount());
				buf.writeDouble(s.pebbleStunSeconds());
				buf.writeDouble(s.pebbleThrowSpeed());
			},
			buf -> new EscapeSettings(
					buf.readVarInt(), buf.readDouble(), buf.readBoolean(), buf.readDouble(),
					buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
					buf.readBoolean(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
					buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readBoolean(),
					buf.readDouble(), buf.readLong(),
					buf.readVarInt(), buf.readDouble(), buf.readVarInt(), buf.readVarInt(),
					buf.readDouble(), buf.readDouble()
			)
	);

	private HospitalPayloads() {
	}

	public static void register() {
		// S2C
		PayloadTypeRegistry.playS2C().register(SyncMatchStatePayload.TYPE, SyncMatchStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(GlobalNotificationPayload.TYPE, GlobalNotificationPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(VaultStartPayload.TYPE, VaultStartPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(VaultEndPayload.TYPE, VaultEndPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(WindowLockSyncPayload.TYPE, WindowLockSyncPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ClearWindowLocksPayload.TYPE, ClearWindowLocksPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(LoudNoiseAlertPayload.TYPE, LoudNoiseAlertPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SyncWindowConfigPayload.TYPE, SyncWindowConfigPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(OpenWindowConfigScreenPayload.TYPE, OpenWindowConfigScreenPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PalletDropAnimPayload.TYPE, PalletDropAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PalletLockStatePayload.TYPE, PalletLockStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SyncPalletConfigPayload.TYPE, SyncPalletConfigPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(OpenPalletConfigScreenPayload.TYPE, OpenPalletConfigScreenPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SyncHealthStatePayload.TYPE, SyncHealthStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(DoctorAttackStatePayload.TYPE, DoctorAttackStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(BloodTrailSpawnPayload.TYPE, BloodTrailSpawnPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(HealProgressPayload.TYPE, HealProgressPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ChairStateSyncPayload.TYPE, ChairStateSyncPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ChairRescueProgressPayload.TYPE, ChairRescueProgressPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(EyeTransitionPayload.TYPE, EyeTransitionPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SkillCheckStartPayload.TYPE, SkillCheckStartPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SkillCheckResultPayload.TYPE, SkillCheckResultPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SyncCombatConfigPayload.TYPE, SyncCombatConfigPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(OpenCombatConfigScreenPayload.TYPE, OpenCombatConfigScreenPayload.CODEC);
		// Phase 4 S2C
		PayloadTypeRegistry.playS2C().register(SyncDoctorConfigPayload.TYPE, SyncDoctorConfigPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(OpenDoctorConfigScreenPayload.TYPE, OpenDoctorConfigScreenPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SyncRosterPayload.TYPE, SyncRosterPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SyncExitMarkersPayload.TYPE, SyncExitMarkersPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(DoctorAbilityStatePayload.TYPE, DoctorAbilityStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(DischargeWavePayload.TYPE, DischargeWavePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ScreamWavePayload.TYPE, ScreamWavePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(AuraRevealPayload.TYPE, AuraRevealPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(TerrorRadiusSyncPayload.TYPE, TerrorRadiusSyncPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ScratchMarkSpawnPayload.TYPE, ScratchMarkSpawnPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PlayerAnimEventPayload.TYPE, PlayerAnimEventPayload.CODEC);
		// Phase 5 S2C
		PayloadTypeRegistry.playS2C().register(SyncEscapeConfigPayload.TYPE, SyncEscapeConfigPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(OpenEscapeConfigScreenPayload.TYPE, OpenEscapeConfigScreenPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SyncGroundItemsPayload.TYPE, SyncGroundItemsPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(GroundItemDeltaPayload.TYPE, GroundItemDeltaPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SyncInventoryPayload.TYPE, SyncInventoryPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SyncObjectiveProgressPayload.TYPE, SyncObjectiveProgressPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(HelicopterStatePayload.TYPE, HelicopterStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ElevatorStatePayload.TYPE, ElevatorStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SewerStatePayload.TYPE, SewerStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(VentTransitPayload.TYPE, VentTransitPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(GlobalSoundEventPayload.TYPE, GlobalSoundEventPayload.CODEC);
		// Phase 6 S2C
		PayloadTypeRegistry.playS2C().register(SyncLobbyStatePayload.TYPE, SyncLobbyStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(OpenConfigHubPayload.TYPE, OpenConfigHubPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(MatchEndPayload.TYPE, MatchEndPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PebbleProjectileSyncPayload.TYPE, PebbleProjectileSyncPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SoloEscapeStatePayload.TYPE, SoloEscapeStatePayload.CODEC);

		// C2S
		PayloadTypeRegistry.playC2S().register(VaultRequestPayload.TYPE, VaultRequestPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(UpdateWindowConfigPayload.TYPE, UpdateWindowConfigPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(PalletInteractRequestPayload.TYPE, PalletInteractRequestPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(UpdatePalletConfigPayload.TYPE, UpdatePalletConfigPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(DoctorAttackRequestPayload.TYPE, DoctorAttackRequestPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(HealToggleRequestPayload.TYPE, HealToggleRequestPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ChairRescueHoldPayload.TYPE, ChairRescueHoldPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ChairSkillCheckInputPayload.TYPE, ChairSkillCheckInputPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(UpdateCombatConfigPayload.TYPE, UpdateCombatConfigPayload.CODEC);
		// Phase 4 C2S
		PayloadTypeRegistry.playC2S().register(DoctorAbilityInputPayload.TYPE, DoctorAbilityInputPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(UpdateDoctorConfigPayload.TYPE, UpdateDoctorConfigPayload.CODEC);
		// Phase 5 C2S
		PayloadTypeRegistry.playC2S().register(UpdateEscapeConfigPayload.TYPE, UpdateEscapeConfigPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(PickupObjectiveItemPayload.TYPE, PickupObjectiveItemPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(DropObjectiveItemPayload.TYPE, DropObjectiveItemPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(SelectInventorySlotPayload.TYPE, SelectInventorySlotPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(HelicopterActionPayload.TYPE, HelicopterActionPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(HelicopterEjectHoldPayload.TYPE, HelicopterEjectHoldPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ObjectiveHoldPayload.TYPE, ObjectiveHoldPayload.CODEC);
		// Phase 6 C2S
		PayloadTypeRegistry.playC2S().register(OpenConfigScreenRequestPayload.TYPE, OpenConfigScreenRequestPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(SpecialItemUsePayload.TYPE, SpecialItemUsePayload.CODEC);
	}

	public record SyncMatchStatePayload(String matchState, String playerRole) implements CustomPacketPayload {
		public static final Type<SyncMatchStatePayload> TYPE = new Type<>(HospitalMod.id("sync_match_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SyncMatchStatePayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, SyncMatchStatePayload::matchState,
				ByteBufCodecs.STRING_UTF8, SyncMatchStatePayload::playerRole,
				SyncMatchStatePayload::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record GlobalNotificationPayload(
			String translationKey,
			List<String> args,
			int durationTicks
	) implements CustomPacketPayload {
		public static final Type<GlobalNotificationPayload> TYPE = new Type<>(HospitalMod.id("global_notification"));
		public static final StreamCodec<RegistryFriendlyByteBuf, GlobalNotificationPayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, GlobalNotificationPayload::translationKey,
				ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), GlobalNotificationPayload::args,
				ByteBufCodecs.VAR_INT, GlobalNotificationPayload::durationTicks,
				GlobalNotificationPayload::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record VaultRequestPayload(
			BlockPos windowPos,
			boolean ctrlHeld,
			float approachX,
			float approachZ,
			int sprintRunUpTicks
	) implements CustomPacketPayload {
		public static final Type<VaultRequestPayload> TYPE = new Type<>(HospitalMod.id("vault_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, VaultRequestPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeBlockPos(p.windowPos());
					buf.writeBoolean(p.ctrlHeld());
					buf.writeFloat(p.approachX());
					buf.writeFloat(p.approachZ());
					buf.writeVarInt(p.sprintRunUpTicks());
				},
				buf -> new VaultRequestPayload(
						buf.readBlockPos(),
						buf.readBoolean(),
						buf.readFloat(),
						buf.readFloat(),
						buf.readVarInt()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record VaultStartPayload(
			UUID playerId,
			BlockPos masterPos,
			String vaultType,
			double startX,
			double startY,
			double startZ,
			double apexX,
			double apexY,
			double apexZ,
			double endX,
			double endY,
			double endZ,
			int durationTicks,
			float exitDirX,
			float exitDirZ
	) implements CustomPacketPayload {
		public static final Type<VaultStartPayload> TYPE = new Type<>(HospitalMod.id("vault_start"));
		public static final StreamCodec<RegistryFriendlyByteBuf, VaultStartPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeUUID(p.playerId());
					buf.writeBlockPos(p.masterPos());
					buf.writeUtf(p.vaultType());
					buf.writeDouble(p.startX());
					buf.writeDouble(p.startY());
					buf.writeDouble(p.startZ());
					buf.writeDouble(p.apexX());
					buf.writeDouble(p.apexY());
					buf.writeDouble(p.apexZ());
					buf.writeDouble(p.endX());
					buf.writeDouble(p.endY());
					buf.writeDouble(p.endZ());
					buf.writeVarInt(p.durationTicks());
					buf.writeFloat(p.exitDirX());
					buf.writeFloat(p.exitDirZ());
				},
				buf -> new VaultStartPayload(
						buf.readUUID(),
						buf.readBlockPos(),
						buf.readUtf(),
						buf.readDouble(),
						buf.readDouble(),
						buf.readDouble(),
						buf.readDouble(),
						buf.readDouble(),
						buf.readDouble(),
						buf.readDouble(),
						buf.readDouble(),
						buf.readDouble(),
						buf.readVarInt(),
						buf.readFloat(),
						buf.readFloat()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record VaultEndPayload(
			UUID playerId,
			double finalX,
			double finalY,
			double finalZ,
			boolean preserveSprint,
			float exitDirX,
			float exitDirZ
	) implements CustomPacketPayload {
		public static final Type<VaultEndPayload> TYPE = new Type<>(HospitalMod.id("vault_end"));
		public static final StreamCodec<RegistryFriendlyByteBuf, VaultEndPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeUUID(p.playerId());
					buf.writeDouble(p.finalX());
					buf.writeDouble(p.finalY());
					buf.writeDouble(p.finalZ());
					buf.writeBoolean(p.preserveSprint());
					buf.writeFloat(p.exitDirX());
					buf.writeFloat(p.exitDirZ());
				},
				buf -> new VaultEndPayload(
						buf.readUUID(),
						buf.readDouble(),
						buf.readDouble(),
						buf.readDouble(),
						buf.readBoolean(),
						buf.readFloat(),
						buf.readFloat()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record WindowLockSyncPayload(
			BlockPos masterPos,
			int remainingLockTicks,
			int currentVaultCount
	) implements CustomPacketPayload {
		public static final Type<WindowLockSyncPayload> TYPE = new Type<>(HospitalMod.id("window_lock_sync"));
		public static final StreamCodec<RegistryFriendlyByteBuf, WindowLockSyncPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeBlockPos(p.masterPos());
					buf.writeVarInt(p.remainingLockTicks());
					buf.writeVarInt(p.currentVaultCount());
				},
				buf -> new WindowLockSyncPayload(
						buf.readBlockPos(),
						buf.readVarInt(),
						buf.readVarInt()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record ClearWindowLocksPayload() implements CustomPacketPayload {
		public static final Type<ClearWindowLocksPayload> TYPE = new Type<>(HospitalMod.id("clear_window_locks"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ClearWindowLocksPayload> CODEC = StreamCodec.of(
				(buf, p) -> {},
				buf -> new ClearWindowLocksPayload()
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record LoudNoiseAlertPayload(
			double x,
			double y,
			double z,
			int durationTicks,
			String sourceType
	) implements CustomPacketPayload {
		public static final Type<LoudNoiseAlertPayload> TYPE = new Type<>(HospitalMod.id("loud_noise_alert"));
		public static final StreamCodec<RegistryFriendlyByteBuf, LoudNoiseAlertPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeDouble(p.x());
					buf.writeDouble(p.y());
					buf.writeDouble(p.z());
					buf.writeVarInt(p.durationTicks());
					buf.writeUtf(p.sourceType());
				},
				buf -> new LoudNoiseAlertPayload(
						buf.readDouble(),
						buf.readDouble(),
						buf.readDouble(),
						buf.readVarInt(),
						buf.readUtf()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record SyncWindowConfigPayload(WindowSettings settings) implements CustomPacketPayload {
		public static final Type<SyncWindowConfigPayload> TYPE = new Type<>(HospitalMod.id("sync_window_config"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SyncWindowConfigPayload> CODEC = StreamCodec.of(
				(buf, p) -> WINDOW_SETTINGS_CODEC.encode(buf, p.settings()),
				buf -> new SyncWindowConfigPayload(WINDOW_SETTINGS_CODEC.decode(buf))
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record UpdateWindowConfigPayload(WindowSettings settings) implements CustomPacketPayload {
		public static final Type<UpdateWindowConfigPayload> TYPE = new Type<>(HospitalMod.id("update_window_config"));
		public static final StreamCodec<RegistryFriendlyByteBuf, UpdateWindowConfigPayload> CODEC = StreamCodec.of(
				(buf, p) -> WINDOW_SETTINGS_CODEC.encode(buf, p.settings()),
				buf -> new UpdateWindowConfigPayload(WINDOW_SETTINGS_CODEC.decode(buf))
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record OpenWindowConfigScreenPayload() implements CustomPacketPayload {
		public static final Type<OpenWindowConfigScreenPayload> TYPE = new Type<>(HospitalMod.id("open_window_config_screen"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenWindowConfigScreenPayload> CODEC = StreamCodec.of(
				(buf, p) -> {},
				buf -> new OpenWindowConfigScreenPayload()
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record PalletInteractRequestPayload(
			BlockPos palletPos,
			boolean sprintHeld
	) implements CustomPacketPayload {
		public static final Type<PalletInteractRequestPayload> TYPE = new Type<>(HospitalMod.id("pallet_interact_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PalletInteractRequestPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeBlockPos(p.palletPos());
					buf.writeBoolean(p.sprintHeld());
				},
				buf -> new PalletInteractRequestPayload(
						buf.readBlockPos(),
						buf.readBoolean()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record PalletDropAnimPayload(
			BlockPos centerPos,
			int durationTicks
	) implements CustomPacketPayload {
		public static final Type<PalletDropAnimPayload> TYPE = new Type<>(HospitalMod.id("pallet_drop_anim"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PalletDropAnimPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeBlockPos(p.centerPos());
					buf.writeVarInt(p.durationTicks());
				},
				buf -> new PalletDropAnimPayload(
						buf.readBlockPos(),
						buf.readVarInt()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record PalletLockStatePayload(
			int stunTicks,
			int breakTicks,
			int breakTotalTicks,
			double lockX,
			double lockZ
	) implements CustomPacketPayload {
		public static final Type<PalletLockStatePayload> TYPE = new Type<>(HospitalMod.id("pallet_lock_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PalletLockStatePayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeVarInt(p.stunTicks());
					buf.writeVarInt(p.breakTicks());
					buf.writeVarInt(p.breakTotalTicks());
					buf.writeDouble(p.lockX());
					buf.writeDouble(p.lockZ());
				},
				buf -> new PalletLockStatePayload(
						buf.readVarInt(),
						buf.readVarInt(),
						buf.readVarInt(),
						buf.readDouble(),
						buf.readDouble()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record SyncPalletConfigPayload(PalletSettings settings) implements CustomPacketPayload {
		public static final Type<SyncPalletConfigPayload> TYPE = new Type<>(HospitalMod.id("sync_pallet_config"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SyncPalletConfigPayload> CODEC = StreamCodec.of(
				(buf, p) -> PALLET_SETTINGS_CODEC.encode(buf, p.settings()),
				buf -> new SyncPalletConfigPayload(PALLET_SETTINGS_CODEC.decode(buf))
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record UpdatePalletConfigPayload(PalletSettings settings) implements CustomPacketPayload {
		public static final Type<UpdatePalletConfigPayload> TYPE = new Type<>(HospitalMod.id("update_pallet_config"));
		public static final StreamCodec<RegistryFriendlyByteBuf, UpdatePalletConfigPayload> CODEC = StreamCodec.of(
				(buf, p) -> PALLET_SETTINGS_CODEC.encode(buf, p.settings()),
				buf -> new UpdatePalletConfigPayload(PALLET_SETTINGS_CODEC.decode(buf))
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record OpenPalletConfigScreenPayload() implements CustomPacketPayload {
		public static final Type<OpenPalletConfigScreenPayload> TYPE = new Type<>(HospitalMod.id("open_pallet_config_screen"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenPalletConfigScreenPayload> CODEC = StreamCodec.of(
				(buf, p) -> {},
				buf -> new OpenPalletConfigScreenPayload()
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	// ---- Phase 3: Combat, Health, Healing, Electric Chair & Camera ----

	public record DoctorAttackRequestPayload() implements CustomPacketPayload {
		public static final Type<DoctorAttackRequestPayload> TYPE = new Type<>(HospitalMod.id("doctor_attack_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, DoctorAttackRequestPayload> CODEC = StreamCodec.of(
				(buf, p) -> {},
				buf -> new DoctorAttackRequestPayload()
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record HealToggleRequestPayload(UUID targetId) implements CustomPacketPayload {
		public static final Type<HealToggleRequestPayload> TYPE = new Type<>(HospitalMod.id("heal_toggle_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, HealToggleRequestPayload> CODEC = StreamCodec.of(
				(buf, p) -> buf.writeUUID(p.targetId()),
				buf -> new HealToggleRequestPayload(buf.readUUID())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record ChairRescueHoldPayload(BlockPos chairPos, boolean holding) implements CustomPacketPayload {
		public static final Type<ChairRescueHoldPayload> TYPE = new Type<>(HospitalMod.id("chair_rescue_hold"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ChairRescueHoldPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeBlockPos(p.chairPos());
					buf.writeBoolean(p.holding());
				},
				buf -> new ChairRescueHoldPayload(buf.readBlockPos(), buf.readBoolean())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record ChairSkillCheckInputPayload(int checkId, float cursorProgress) implements CustomPacketPayload {
		public static final Type<ChairSkillCheckInputPayload> TYPE = new Type<>(HospitalMod.id("chair_skill_check_input"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ChairSkillCheckInputPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeVarInt(p.checkId());
					buf.writeFloat(p.cursorProgress());
				},
				buf -> new ChairSkillCheckInputPayload(buf.readVarInt(), buf.readFloat())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record SyncHealthStatePayload(
			UUID playerId,
			String healthState,
			int chairStages,
			int stageTimerTicks,
			int invulnTicks,
			int healProgressTicks,
			int healTotalTicks
	) implements CustomPacketPayload {
		public static final Type<SyncHealthStatePayload> TYPE = new Type<>(HospitalMod.id("sync_health_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SyncHealthStatePayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeUUID(p.playerId());
					buf.writeUtf(p.healthState());
					buf.writeVarInt(p.chairStages());
					buf.writeVarInt(p.stageTimerTicks());
					buf.writeVarInt(p.invulnTicks());
					buf.writeVarInt(p.healProgressTicks());
					buf.writeVarInt(p.healTotalTicks());
				},
				buf -> new SyncHealthStatePayload(
						buf.readUUID(),
						buf.readUtf(),
						buf.readVarInt(),
						buf.readVarInt(),
						buf.readVarInt(),
						buf.readVarInt(),
						buf.readVarInt()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record DoctorAttackStatePayload(String state, int durationTicks) implements CustomPacketPayload {
		public static final Type<DoctorAttackStatePayload> TYPE = new Type<>(HospitalMod.id("doctor_attack_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, DoctorAttackStatePayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeUtf(p.state());
					buf.writeVarInt(p.durationTicks());
				},
				buf -> new DoctorAttackStatePayload(buf.readUtf(), buf.readVarInt())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record BloodTrailSpawnPayload(
			double x,
			double y,
			double z,
			int durationTicks,
			byte variant
	) implements CustomPacketPayload {
		public static final Type<BloodTrailSpawnPayload> TYPE = new Type<>(HospitalMod.id("blood_trail_spawn"));
		public static final StreamCodec<RegistryFriendlyByteBuf, BloodTrailSpawnPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeDouble(p.x());
					buf.writeDouble(p.y());
					buf.writeDouble(p.z());
					buf.writeVarInt(p.durationTicks());
					buf.writeByte(p.variant());
				},
				buf -> new BloodTrailSpawnPayload(
						buf.readDouble(),
						buf.readDouble(),
						buf.readDouble(),
						buf.readVarInt(),
						buf.readByte()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record HealProgressPayload(
			UUID healerId,
			UUID patientId,
			boolean active,
			int progressTicks,
			int totalTicks
	) implements CustomPacketPayload {
		public static final Type<HealProgressPayload> TYPE = new Type<>(HospitalMod.id("heal_progress"));
		public static final StreamCodec<RegistryFriendlyByteBuf, HealProgressPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeUUID(p.healerId());
					buf.writeUUID(p.patientId());
					buf.writeBoolean(p.active());
					buf.writeVarInt(p.progressTicks());
					buf.writeVarInt(p.totalTicks());
				},
				buf -> new HealProgressPayload(
						buf.readUUID(),
						buf.readUUID(),
						buf.readBoolean(),
						buf.readVarInt(),
						buf.readVarInt()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record ChairStateSyncPayload(
			BlockPos basePos,
			String occupancy,
			boolean hasOccupant,
			UUID occupantId,
			int stage,
			int stageTimerTicks,
			int corpseRemainingTicks,
			int dissolveTicks,
			int dissolveTotalTicks,
			int sparkTicks,
			boolean executing
	) implements CustomPacketPayload {
		public static final Type<ChairStateSyncPayload> TYPE = new Type<>(HospitalMod.id("chair_state_sync"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ChairStateSyncPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeBlockPos(p.basePos());
					buf.writeUtf(p.occupancy());
					buf.writeBoolean(p.hasOccupant());
					if (p.hasOccupant()) {
						buf.writeUUID(p.occupantId());
					}
					buf.writeVarInt(p.stage());
					buf.writeVarInt(p.stageTimerTicks());
					buf.writeVarInt(p.corpseRemainingTicks());
					buf.writeVarInt(p.dissolveTicks());
					buf.writeVarInt(p.dissolveTotalTicks());
					buf.writeVarInt(p.sparkTicks());
					buf.writeBoolean(p.executing());
				},
				buf -> {
					BlockPos pos = buf.readBlockPos();
					String occ = buf.readUtf();
					boolean hasOcc = buf.readBoolean();
					UUID occId = hasOcc ? buf.readUUID() : new UUID(0L, 0L);
					return new ChairStateSyncPayload(
							pos, occ, hasOcc, occId,
							buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
							buf.readVarInt(), buf.readVarInt(),
							buf.readVarInt(), buf.readBoolean()
					);
				}
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record ChairRescueProgressPayload(
			BlockPos basePos,
			boolean active,
			int progressTicks,
			int totalTicks
	) implements CustomPacketPayload {
		public static final Type<ChairRescueProgressPayload> TYPE = new Type<>(HospitalMod.id("chair_rescue_progress"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ChairRescueProgressPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeBlockPos(p.basePos());
					buf.writeBoolean(p.active());
					buf.writeVarInt(p.progressTicks());
					buf.writeVarInt(p.totalTicks());
				},
				buf -> new ChairRescueProgressPayload(
						buf.readBlockPos(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record EyeTransitionPayload(
			int closeTicks,
			int holdTicks,
			int openTicks,
			String mode
	) implements CustomPacketPayload {
		public static final Type<EyeTransitionPayload> TYPE = new Type<>(HospitalMod.id("eye_transition"));
		public static final StreamCodec<RegistryFriendlyByteBuf, EyeTransitionPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeVarInt(p.closeTicks());
					buf.writeVarInt(p.holdTicks());
					buf.writeVarInt(p.openTicks());
					buf.writeUtf(p.mode());
				},
				buf -> new EyeTransitionPayload(
						buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readUtf()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record SkillCheckStartPayload(
			int checkId,
			int warningTicks,
			int sweepTicks,
			float zoneStart,
			float zoneWidth
	) implements CustomPacketPayload {
		public static final Type<SkillCheckStartPayload> TYPE = new Type<>(HospitalMod.id("skill_check_start"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SkillCheckStartPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeVarInt(p.checkId());
					buf.writeVarInt(p.warningTicks());
					buf.writeVarInt(p.sweepTicks());
					buf.writeFloat(p.zoneStart());
					buf.writeFloat(p.zoneWidth());
				},
				buf -> new SkillCheckStartPayload(
						buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readFloat(), buf.readFloat()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record SkillCheckResultPayload(
			int checkId,
			boolean success,
			int newStageTimerTicks
	) implements CustomPacketPayload {
		public static final Type<SkillCheckResultPayload> TYPE = new Type<>(HospitalMod.id("skill_check_result"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SkillCheckResultPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeVarInt(p.checkId());
					buf.writeBoolean(p.success());
					buf.writeVarInt(p.newStageTimerTicks());
				},
				buf -> new SkillCheckResultPayload(buf.readVarInt(), buf.readBoolean(), buf.readVarInt())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record SyncCombatConfigPayload(CombatSettings settings) implements CustomPacketPayload {
		public static final Type<SyncCombatConfigPayload> TYPE = new Type<>(HospitalMod.id("sync_combat_config"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SyncCombatConfigPayload> CODEC = StreamCodec.of(
				(buf, p) -> COMBAT_SETTINGS_CODEC.encode(buf, p.settings()),
				buf -> new SyncCombatConfigPayload(COMBAT_SETTINGS_CODEC.decode(buf))
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record UpdateCombatConfigPayload(CombatSettings settings) implements CustomPacketPayload {
		public static final Type<UpdateCombatConfigPayload> TYPE = new Type<>(HospitalMod.id("update_combat_config"));
		public static final StreamCodec<RegistryFriendlyByteBuf, UpdateCombatConfigPayload> CODEC = StreamCodec.of(
				(buf, p) -> COMBAT_SETTINGS_CODEC.encode(buf, p.settings()),
				buf -> new UpdateCombatConfigPayload(COMBAT_SETTINGS_CODEC.decode(buf))
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record OpenCombatConfigScreenPayload() implements CustomPacketPayload {
		public static final Type<OpenCombatConfigScreenPayload> TYPE = new Type<>(HospitalMod.id("open_combat_config_screen"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenCombatConfigScreenPayload> CODEC = StreamCodec.of(
				(buf, p) -> {},
				buf -> new OpenCombatConfigScreenPayload()
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	// ---- Phase 4: Doctor Abilities, Roster, Exit Auras, Terror Radius & Scratch Marks ----

	public record RosterEntry(
			UUID playerId,
			String name,
			String role,
			String healthState,
			int chairStages,
			int stageTimerTicks,
			int invulnTicks,
			int healProgressTicks,
			int healTotalTicks,
			int dischargeSlowTicks,
			int hitBoostTicks
	) {
	}

	public record SyncRosterPayload(List<RosterEntry> entries) implements CustomPacketPayload {
		public static final Type<SyncRosterPayload> TYPE = new Type<>(HospitalMod.id("sync_roster"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SyncRosterPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeVarInt(p.entries().size());
					for (RosterEntry e : p.entries()) {
						buf.writeUUID(e.playerId());
						buf.writeUtf(e.name());
						buf.writeUtf(e.role());
						buf.writeUtf(e.healthState());
						buf.writeVarInt(e.chairStages());
						buf.writeVarInt(e.stageTimerTicks());
						buf.writeVarInt(e.invulnTicks());
						buf.writeVarInt(e.healProgressTicks());
						buf.writeVarInt(e.healTotalTicks());
						buf.writeVarInt(e.dischargeSlowTicks());
						buf.writeVarInt(e.hitBoostTicks());
					}
				},
				buf -> {
					int n = buf.readVarInt();
					java.util.ArrayList<RosterEntry> list = new java.util.ArrayList<>(n);
					for (int i = 0; i < n; i++) {
						list.add(new RosterEntry(
								buf.readUUID(), buf.readUtf(), buf.readUtf(), buf.readUtf(),
								buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
								buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()
						));
					}
					return new SyncRosterPayload(list);
				}
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record ExitMarkerEntry(BlockPos pos, String exitType, String status) {
	}

	public record SyncExitMarkersPayload(List<ExitMarkerEntry> entries) implements CustomPacketPayload {
		public static final Type<SyncExitMarkersPayload> TYPE = new Type<>(HospitalMod.id("sync_exit_markers"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SyncExitMarkersPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeVarInt(p.entries().size());
					for (ExitMarkerEntry e : p.entries()) {
						buf.writeBlockPos(e.pos());
						buf.writeUtf(e.exitType());
						buf.writeUtf(e.status());
					}
				},
				buf -> {
					int n = buf.readVarInt();
					java.util.ArrayList<ExitMarkerEntry> list = new java.util.ArrayList<>(n);
					for (int i = 0; i < n; i++) {
						list.add(new ExitMarkerEntry(buf.readBlockPos(), buf.readUtf(), buf.readUtf()));
					}
					return new SyncExitMarkersPayload(list);
				}
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record DoctorAbilityInputPayload(String abilityId, boolean holding) implements CustomPacketPayload {
		public static final Type<DoctorAbilityInputPayload> TYPE = new Type<>(HospitalMod.id("doctor_ability_input"));
		public static final StreamCodec<RegistryFriendlyByteBuf, DoctorAbilityInputPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeUtf(p.abilityId());
					buf.writeBoolean(p.holding());
				},
				buf -> new DoctorAbilityInputPayload(buf.readUtf(), buf.readBoolean())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record DoctorAbilityStatePayload(
			String state,
			int chargeTicks,
			int chargeMaxTicks,
			int slowRecoveryTicks,
			int dischargeCdTicks,
			int dischargeCdMaxTicks,
			int screamCdTicks,
			int screamCdMaxTicks,
			String lockReason
	) implements CustomPacketPayload {
		public static final Type<DoctorAbilityStatePayload> TYPE = new Type<>(HospitalMod.id("doctor_ability_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, DoctorAbilityStatePayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeUtf(p.state());
					buf.writeVarInt(p.chargeTicks());
					buf.writeVarInt(p.chargeMaxTicks());
					buf.writeVarInt(p.slowRecoveryTicks());
					buf.writeVarInt(p.dischargeCdTicks());
					buf.writeVarInt(p.dischargeCdMaxTicks());
					buf.writeVarInt(p.screamCdTicks());
					buf.writeVarInt(p.screamCdMaxTicks());
					buf.writeUtf(p.lockReason());
				},
				buf -> new DoctorAbilityStatePayload(
						buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
						buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
						buf.readUtf()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record DischargeWavePayload(
			double originX,
			double originY,
			double originZ,
			float dirX,
			float dirZ,
			float effectiveRange,
			float width,
			int durationTicks
	) implements CustomPacketPayload {
		public static final Type<DischargeWavePayload> TYPE = new Type<>(HospitalMod.id("discharge_wave"));
		public static final StreamCodec<RegistryFriendlyByteBuf, DischargeWavePayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeDouble(p.originX());
					buf.writeDouble(p.originY());
					buf.writeDouble(p.originZ());
					buf.writeFloat(p.dirX());
					buf.writeFloat(p.dirZ());
					buf.writeFloat(p.effectiveRange());
					buf.writeFloat(p.width());
					buf.writeVarInt(p.durationTicks());
				},
				buf -> new DischargeWavePayload(
						buf.readDouble(), buf.readDouble(), buf.readDouble(),
						buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
						buf.readVarInt()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record ScreamWavePayload(
			double originX,
			double originY,
			double originZ,
			float maxRadius,
			int durationTicks
	) implements CustomPacketPayload {
		public static final Type<ScreamWavePayload> TYPE = new Type<>(HospitalMod.id("scream_wave"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ScreamWavePayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeDouble(p.originX());
					buf.writeDouble(p.originY());
					buf.writeDouble(p.originZ());
					buf.writeFloat(p.maxRadius());
					buf.writeVarInt(p.durationTicks());
				},
				buf -> new ScreamWavePayload(
						buf.readDouble(), buf.readDouble(), buf.readDouble(),
						buf.readFloat(), buf.readVarInt()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record AuraRevealPayload(
			UUID targetPlayerId,
			int durationTicks,
			int rgbColor,
			String source
	) implements CustomPacketPayload {
		public static final Type<AuraRevealPayload> TYPE = new Type<>(HospitalMod.id("aura_reveal"));
		public static final StreamCodec<RegistryFriendlyByteBuf, AuraRevealPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeUUID(p.targetPlayerId());
					buf.writeVarInt(p.durationTicks());
					buf.writeInt(p.rgbColor());
					buf.writeUtf(p.source());
				},
				buf -> new AuraRevealPayload(buf.readUUID(), buf.readVarInt(), buf.readInt(), buf.readUtf())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record TerrorRadiusSyncPayload(float intensity, float distanceBlocks) implements CustomPacketPayload {
		public static final Type<TerrorRadiusSyncPayload> TYPE = new Type<>(HospitalMod.id("terror_radius_sync"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TerrorRadiusSyncPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeFloat(p.intensity());
					buf.writeFloat(p.distanceBlocks());
				},
				buf -> new TerrorRadiusSyncPayload(buf.readFloat(), buf.readFloat())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record ScratchMarkSpawnPayload(
			double x,
			double y,
			double z,
			float yawRad,
			int durationTicks,
			byte variant,
			byte face
	) implements CustomPacketPayload {
		public static final Type<ScratchMarkSpawnPayload> TYPE = new Type<>(HospitalMod.id("scratch_mark_spawn"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ScratchMarkSpawnPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeDouble(p.x());
					buf.writeDouble(p.y());
					buf.writeDouble(p.z());
					buf.writeFloat(p.yawRad());
					buf.writeVarInt(p.durationTicks());
					buf.writeByte(p.variant());
					buf.writeByte(p.face());
				},
				buf -> new ScratchMarkSpawnPayload(
						buf.readDouble(), buf.readDouble(), buf.readDouble(),
						buf.readFloat(), buf.readVarInt(), buf.readByte(), buf.readByte()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record SyncDoctorConfigPayload(DoctorSettings settings) implements CustomPacketPayload {
		public static final Type<SyncDoctorConfigPayload> TYPE = new Type<>(HospitalMod.id("sync_doctor_config"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SyncDoctorConfigPayload> CODEC = StreamCodec.of(
				(buf, p) -> DOCTOR_SETTINGS_CODEC.encode(buf, p.settings()),
				buf -> new SyncDoctorConfigPayload(DOCTOR_SETTINGS_CODEC.decode(buf))
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record UpdateDoctorConfigPayload(DoctorSettings settings) implements CustomPacketPayload {
		public static final Type<UpdateDoctorConfigPayload> TYPE = new Type<>(HospitalMod.id("update_doctor_config"));
		public static final StreamCodec<RegistryFriendlyByteBuf, UpdateDoctorConfigPayload> CODEC = StreamCodec.of(
				(buf, p) -> DOCTOR_SETTINGS_CODEC.encode(buf, p.settings()),
				buf -> new UpdateDoctorConfigPayload(DOCTOR_SETTINGS_CODEC.decode(buf))
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record OpenDoctorConfigScreenPayload() implements CustomPacketPayload {
		public static final Type<OpenDoctorConfigScreenPayload> TYPE = new Type<>(HospitalMod.id("open_doctor_config_screen"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenDoctorConfigScreenPayload> CODEC = StreamCodec.of(
				(buf, p) -> {},
				buf -> new OpenDoctorConfigScreenPayload()
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record PlayerAnimEventPayload(
			UUID playerId,
			String clipId,
			int durationTicks,
			boolean holdLastFrame
	) implements CustomPacketPayload {
		public static final Type<PlayerAnimEventPayload> TYPE = new Type<>(HospitalMod.id("player_anim_event"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PlayerAnimEventPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeUUID(p.playerId());
					buf.writeUtf(p.clipId());
					buf.writeVarInt(p.durationTicks());
					buf.writeBoolean(p.holdLastFrame());
				},
				buf -> new PlayerAnimEventPayload(
						buf.readUUID(), buf.readUtf(), buf.readVarInt(), buf.readBoolean()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	// ---- Phase 5 Records & Payloads ----

	public record GroundItemNetEntry(
			UUID instanceId,
			String itemTypeId,
			String targetRoomId,
			String displayKey,
			String displayArg,
			double x,
			double y,
			double z,
			float yawDeg,
			int charges,
			int maxCharges
	) {
		public static void write(RegistryFriendlyByteBuf buf, GroundItemNetEntry e) {
			buf.writeUUID(e.instanceId());
			buf.writeUtf(e.itemTypeId());
			buf.writeUtf(e.targetRoomId());
			buf.writeUtf(e.displayKey());
			buf.writeUtf(e.displayArg());
			buf.writeDouble(e.x());
			buf.writeDouble(e.y());
			buf.writeDouble(e.z());
			buf.writeFloat(e.yawDeg());
			buf.writeVarInt(e.charges());
			buf.writeVarInt(e.maxCharges());
		}

		public static GroundItemNetEntry read(RegistryFriendlyByteBuf buf) {
			return new GroundItemNetEntry(
					buf.readUUID(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(),
					buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(),
					buf.readVarInt(), buf.readVarInt()
			);
		}
	}

	public record InventorySlotNetEntry(
			boolean occupied,
			UUID instanceId,
			String itemTypeId,
			String targetRoomId,
			String displayKey,
			String displayArg,
			int charges,
			int maxCharges
	) {
		public static final InventorySlotNetEntry EMPTY =
				new InventorySlotNetEntry(false, new UUID(0L, 0L), "", "", "", "", 0, 0);

		public static void write(RegistryFriendlyByteBuf buf, InventorySlotNetEntry e) {
			buf.writeBoolean(e.occupied());
			if (e.occupied()) {
				buf.writeUUID(e.instanceId());
				buf.writeUtf(e.itemTypeId());
				buf.writeUtf(e.targetRoomId());
				buf.writeUtf(e.displayKey());
				buf.writeUtf(e.displayArg());
				buf.writeVarInt(e.charges());
				buf.writeVarInt(e.maxCharges());
			}
		}

		public static InventorySlotNetEntry read(RegistryFriendlyByteBuf buf) {
			if (!buf.readBoolean()) {
				return EMPTY;
			}
			return new InventorySlotNetEntry(
					true, buf.readUUID(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(),
					buf.readVarInt(), buf.readVarInt()
			);
		}
	}

	public record SyncEscapeConfigPayload(EscapeSettings settings) implements CustomPacketPayload {
		public static final Type<SyncEscapeConfigPayload> TYPE = new Type<>(HospitalMod.id("sync_escape_config"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SyncEscapeConfigPayload> CODEC = StreamCodec.of(
				(buf, p) -> ESCAPE_SETTINGS_CODEC.encode(buf, p.settings()),
				buf -> new SyncEscapeConfigPayload(ESCAPE_SETTINGS_CODEC.decode(buf))
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record UpdateEscapeConfigPayload(EscapeSettings settings) implements CustomPacketPayload {
		public static final Type<UpdateEscapeConfigPayload> TYPE = new Type<>(HospitalMod.id("update_escape_config"));
		public static final StreamCodec<RegistryFriendlyByteBuf, UpdateEscapeConfigPayload> CODEC = StreamCodec.of(
				(buf, p) -> ESCAPE_SETTINGS_CODEC.encode(buf, p.settings()),
				buf -> new UpdateEscapeConfigPayload(ESCAPE_SETTINGS_CODEC.decode(buf))
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record OpenEscapeConfigScreenPayload() implements CustomPacketPayload {
		public static final Type<OpenEscapeConfigScreenPayload> TYPE = new Type<>(HospitalMod.id("open_escape_config_screen"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenEscapeConfigScreenPayload> CODEC = StreamCodec.of(
				(buf, p) -> {},
				buf -> new OpenEscapeConfigScreenPayload()
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record SyncGroundItemsPayload(List<GroundItemNetEntry> items) implements CustomPacketPayload {
		public static final Type<SyncGroundItemsPayload> TYPE = new Type<>(HospitalMod.id("sync_ground_items"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SyncGroundItemsPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeVarInt(p.items().size());
					for (GroundItemNetEntry e : p.items()) {
						GroundItemNetEntry.write(buf, e);
					}
				},
				buf -> {
					int n = buf.readVarInt();
					List<GroundItemNetEntry> list = new java.util.ArrayList<>(Math.max(0, Math.min(n, 256)));
					for (int i = 0; i < n; i++) {
						list.add(GroundItemNetEntry.read(buf));
					}
					return new SyncGroundItemsPayload(list);
				}
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record GroundItemDeltaPayload(
			boolean added,
			UUID removeId,
			GroundItemNetEntry entry
	) implements CustomPacketPayload {
		public static final Type<GroundItemDeltaPayload> TYPE = new Type<>(HospitalMod.id("ground_item_delta"));
		public static final StreamCodec<RegistryFriendlyByteBuf, GroundItemDeltaPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeBoolean(p.added());
					if (p.added()) {
						GroundItemNetEntry.write(buf, p.entry());
					} else {
						buf.writeUUID(p.removeId());
					}
				},
				buf -> {
					if (buf.readBoolean()) {
						GroundItemNetEntry e = GroundItemNetEntry.read(buf);
						return new GroundItemDeltaPayload(true, e.instanceId(), e);
					}
					return new GroundItemDeltaPayload(false, buf.readUUID(), null);
				}
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record SyncInventoryPayload(
			int selectedSlot,
			List<InventorySlotNetEntry> slots
	) implements CustomPacketPayload {
		public static final Type<SyncInventoryPayload> TYPE = new Type<>(HospitalMod.id("sync_inventory"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SyncInventoryPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeVarInt(p.selectedSlot());
					buf.writeVarInt(p.slots().size());
					for (InventorySlotNetEntry e : p.slots()) {
						InventorySlotNetEntry.write(buf, e);
					}
				},
				buf -> {
					int sel = buf.readVarInt();
					int n = buf.readVarInt();
					List<InventorySlotNetEntry> list = new java.util.ArrayList<>(Math.max(0, Math.min(n, 8)));
					for (int i = 0; i < n; i++) {
						list.add(InventorySlotNetEntry.read(buf));
					}
					return new SyncInventoryPayload(sel, list);
				}
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record SyncObjectiveProgressPayload(
			boolean active,
			String labelKey,
			int progressTicks,
			int totalTicks
	) implements CustomPacketPayload {
		public static final Type<SyncObjectiveProgressPayload> TYPE = new Type<>(HospitalMod.id("sync_objective_progress"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SyncObjectiveProgressPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeBoolean(p.active());
					buf.writeUtf(p.labelKey());
					buf.writeVarInt(p.progressTicks());
					buf.writeVarInt(p.totalTicks());
				},
				buf -> new SyncObjectiveProgressPayload(
						buf.readBoolean(), buf.readUtf(), buf.readVarInt(), buf.readVarInt()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record HelicopterStatePayload(
			BlockPos pos,
			boolean placed,
			String phase,
			boolean bladeInstalled,
			boolean windshieldInstalled,
			int fuelInstalled,
			int fuelRequired,
			int countdownTicks,
			int countdownTotalTicks,
			int screamBlockTicks,
			int flyTicks,
			boolean ejectShaking,
			List<UUID> passengers
	) implements CustomPacketPayload {
		public static final Type<HelicopterStatePayload> TYPE = new Type<>(HospitalMod.id("helicopter_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, HelicopterStatePayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeBlockPos(p.pos());
					buf.writeBoolean(p.placed());
					buf.writeUtf(p.phase());
					buf.writeBoolean(p.bladeInstalled());
					buf.writeBoolean(p.windshieldInstalled());
					buf.writeVarInt(p.fuelInstalled());
					buf.writeVarInt(p.fuelRequired());
					buf.writeVarInt(p.countdownTicks());
					buf.writeVarInt(p.countdownTotalTicks());
					buf.writeVarInt(p.screamBlockTicks());
					buf.writeVarInt(p.flyTicks());
					buf.writeBoolean(p.ejectShaking());
					buf.writeVarInt(p.passengers().size());
					for (UUID u : p.passengers()) {
						buf.writeUUID(u);
					}
				},
				buf -> {
					BlockPos pos = buf.readBlockPos();
					boolean placed = buf.readBoolean();
					String phase = buf.readUtf();
					boolean blade = buf.readBoolean();
					boolean wind = buf.readBoolean();
					int fuel = buf.readVarInt();
					int fuelReq = buf.readVarInt();
					int cd = buf.readVarInt();
					int cdTot = buf.readVarInt();
					int sb = buf.readVarInt();
					int ft = buf.readVarInt();
					boolean shake = buf.readBoolean();
					int n = buf.readVarInt();
					List<UUID> pax = new java.util.ArrayList<>(Math.max(0, Math.min(n, 8)));
					for (int i = 0; i < n; i++) {
						pax.add(buf.readUUID());
					}
					return new HelicopterStatePayload(pos, placed, phase, blade, wind, fuel, fuelReq, cd, cdTot, sb, ft, shake, pax);
				}
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record ElevatorStatePayload(
			boolean powerRestored,
			boolean fuseInserted,
			boolean boardInserted,
			boolean westUnlocked,
			String westPhase,
			int westRemainingTicks,
			boolean eastUnlocked,
			String eastPhase,
			int eastRemainingTicks
	) implements CustomPacketPayload {
		public static final Type<ElevatorStatePayload> TYPE = new Type<>(HospitalMod.id("elevator_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ElevatorStatePayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeBoolean(p.powerRestored());
					buf.writeBoolean(p.fuseInserted());
					buf.writeBoolean(p.boardInserted());
					buf.writeBoolean(p.westUnlocked());
					buf.writeUtf(p.westPhase());
					buf.writeVarInt(p.westRemainingTicks());
					buf.writeBoolean(p.eastUnlocked());
					buf.writeUtf(p.eastPhase());
					buf.writeVarInt(p.eastRemainingTicks());
				},
				buf -> new ElevatorStatePayload(
						buf.readBoolean(), buf.readBoolean(), buf.readBoolean(),
						buf.readBoolean(), buf.readUtf(), buf.readVarInt(),
						buf.readBoolean(), buf.readUtf(), buf.readVarInt()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record SewerStatePayload(
			boolean boardsCleared,
			boolean barCleared,
			boolean hatchCleared
	) implements CustomPacketPayload {
		public static final Type<SewerStatePayload> TYPE = new Type<>(HospitalMod.id("sewer_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SewerStatePayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeBoolean(p.boardsCleared());
					buf.writeBoolean(p.barCleared());
					buf.writeBoolean(p.hatchCleared());
				},
				buf -> new SewerStatePayload(buf.readBoolean(), buf.readBoolean(), buf.readBoolean())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record VentTransitPayload(UUID playerId, boolean inVent) implements CustomPacketPayload {
		public static final Type<VentTransitPayload> TYPE = new Type<>(HospitalMod.id("vent_transit"));
		public static final StreamCodec<RegistryFriendlyByteBuf, VentTransitPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeUUID(p.playerId());
					buf.writeBoolean(p.inVent());
				},
				buf -> new VentTransitPayload(buf.readUUID(), buf.readBoolean())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record GlobalSoundEventPayload(String soundId, float volume, float pitch) implements CustomPacketPayload {
		public static final Type<GlobalSoundEventPayload> TYPE = new Type<>(HospitalMod.id("global_sound_event"));
		public static final StreamCodec<RegistryFriendlyByteBuf, GlobalSoundEventPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeUtf(p.soundId());
					buf.writeFloat(p.volume());
					buf.writeFloat(p.pitch());
				},
				buf -> new GlobalSoundEventPayload(buf.readUtf(), buf.readFloat(), buf.readFloat())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	// ---- Phase 5 C2S Payloads ----

	public record PickupObjectiveItemPayload(UUID instanceId) implements CustomPacketPayload {
		public static final Type<PickupObjectiveItemPayload> TYPE = new Type<>(HospitalMod.id("pickup_objective_item"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PickupObjectiveItemPayload> CODEC = StreamCodec.of(
				(buf, p) -> buf.writeUUID(p.instanceId()),
				buf -> new PickupObjectiveItemPayload(buf.readUUID())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record DropObjectiveItemPayload(int slotIndex) implements CustomPacketPayload {
		public static final Type<DropObjectiveItemPayload> TYPE = new Type<>(HospitalMod.id("drop_objective_item"));
		public static final StreamCodec<RegistryFriendlyByteBuf, DropObjectiveItemPayload> CODEC = StreamCodec.of(
				(buf, p) -> buf.writeVarInt(p.slotIndex()),
				buf -> new DropObjectiveItemPayload(buf.readVarInt())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record SelectInventorySlotPayload(int slotIndex) implements CustomPacketPayload {
		public static final Type<SelectInventorySlotPayload> TYPE = new Type<>(HospitalMod.id("select_inventory_slot"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SelectInventorySlotPayload> CODEC = StreamCodec.of(
				(buf, p) -> buf.writeVarInt(p.slotIndex()),
				buf -> new SelectInventorySlotPayload(buf.readVarInt())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record HelicopterActionPayload(String action) implements CustomPacketPayload {
		public static final Type<HelicopterActionPayload> TYPE = new Type<>(HospitalMod.id("helicopter_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, HelicopterActionPayload> CODEC = StreamCodec.of(
				(buf, p) -> buf.writeUtf(p.action()),
				buf -> new HelicopterActionPayload(buf.readUtf())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record HelicopterEjectHoldPayload(boolean holding) implements CustomPacketPayload {
		public static final Type<HelicopterEjectHoldPayload> TYPE = new Type<>(HospitalMod.id("helicopter_eject_hold"));
		public static final StreamCodec<RegistryFriendlyByteBuf, HelicopterEjectHoldPayload> CODEC = StreamCodec.of(
				(buf, p) -> buf.writeBoolean(p.holding()),
				buf -> new HelicopterEjectHoldPayload(buf.readBoolean())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record ObjectiveHoldPayload(String targetKind, BlockPos pos, boolean holding) implements CustomPacketPayload {
		public static final Type<ObjectiveHoldPayload> TYPE = new Type<>(HospitalMod.id("objective_hold"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ObjectiveHoldPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeUtf(p.targetKind());
					buf.writeBlockPos(p.pos());
					buf.writeBoolean(p.holding());
				},
				buf -> new ObjectiveHoldPayload(buf.readUtf(), buf.readBlockPos(), buf.readBoolean())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	// ---- Phase 6 S2C & C2S Payloads ----

	public record SyncLobbyStatePayload(
			UUID selectedDoctorId,
			String selectedDoctorName,
			int maxSurvivors,
			int countdownTicks,
			int onlineCount
	) implements CustomPacketPayload {
		public static final UUID RANDOM_DOCTOR_UUID = new UUID(0L, 0L);
		public static final Type<SyncLobbyStatePayload> TYPE = new Type<>(HospitalMod.id("sync_lobby_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SyncLobbyStatePayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeUUID(p.selectedDoctorId() == null ? RANDOM_DOCTOR_UUID : p.selectedDoctorId());
					buf.writeUtf(p.selectedDoctorName() == null ? "" : p.selectedDoctorName());
					buf.writeVarInt(p.maxSurvivors());
					buf.writeVarInt(p.countdownTicks());
					buf.writeVarInt(p.onlineCount());
				},
				buf -> new SyncLobbyStatePayload(
						buf.readUUID(),
						buf.readUtf(),
						buf.readVarInt(),
						buf.readVarInt(),
						buf.readVarInt()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record OpenConfigHubPayload() implements CustomPacketPayload {
		public static final Type<OpenConfigHubPayload> TYPE = new Type<>(HospitalMod.id("open_config_hub"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenConfigHubPayload> CODEC = StreamCodec.of(
				(buf, p) -> {},
				buf -> new OpenConfigHubPayload()
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record MatchEndPlayerEntry(
			UUID id,
			String name,
			String role,
			String healthState,
			int chairStages,
			String escapeRoute
	) {
	}

	public record MatchEndPayload(
			String outcome,
			int durationTicks,
			int escapedCount,
			int deadCount,
			int totalSurvivors,
			int returnCountdownTicks,
			List<MatchEndPlayerEntry> players
	) implements CustomPacketPayload {
		public static final Type<MatchEndPayload> TYPE = new Type<>(HospitalMod.id("match_end"));
		public static final StreamCodec<RegistryFriendlyByteBuf, MatchEndPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeUtf(p.outcome() == null ? "DRAW" : p.outcome());
					buf.writeVarInt(p.durationTicks());
					buf.writeVarInt(p.escapedCount());
					buf.writeVarInt(p.deadCount());
					buf.writeVarInt(p.totalSurvivors());
					buf.writeVarInt(p.returnCountdownTicks());
					List<MatchEndPlayerEntry> list = p.players() == null ? List.of() : p.players();
					buf.writeVarInt(list.size());
					for (MatchEndPlayerEntry e : list) {
						buf.writeUUID(e.id());
						buf.writeUtf(e.name() == null ? "" : e.name());
						buf.writeUtf(e.role() == null ? "spectator" : e.role());
						buf.writeUtf(e.healthState() == null ? "HEALTHY" : e.healthState());
						buf.writeVarInt(e.chairStages());
						buf.writeUtf(e.escapeRoute() == null ? "" : e.escapeRoute());
					}
				},
				buf -> {
					String outcome = buf.readUtf();
					int dur = buf.readVarInt();
					int esc = buf.readVarInt();
					int dead = buf.readVarInt();
					int total = buf.readVarInt();
					int ret = buf.readVarInt();
					int count = buf.readVarInt();
					List<MatchEndPlayerEntry> list = new ArrayList<>(Math.max(0, count));
					for (int i = 0; i < count; i++) {
						list.add(new MatchEndPlayerEntry(
								buf.readUUID(),
								buf.readUtf(),
								buf.readUtf(),
								buf.readUtf(),
								buf.readVarInt(),
								buf.readUtf()
						));
					}
					return new MatchEndPayload(outcome, dur, esc, dead, total, ret, list);
				}
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record OpenConfigScreenRequestPayload(String configId) implements CustomPacketPayload {
		public static final Type<OpenConfigScreenRequestPayload> TYPE = new Type<>(HospitalMod.id("open_config_screen_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenConfigScreenRequestPayload> CODEC = StreamCodec.of(
				(buf, p) -> buf.writeUtf(p.configId() == null ? "" : p.configId()),
				buf -> new OpenConfigScreenRequestPayload(buf.readUtf())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record SpecialItemUsePayload(boolean holding) implements CustomPacketPayload {
		public static final Type<SpecialItemUsePayload> TYPE = new Type<>(HospitalMod.id("special_item_use"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SpecialItemUsePayload> CODEC = StreamCodec.of(
				(buf, p) -> buf.writeBoolean(p.holding()),
				buf -> new SpecialItemUsePayload(buf.readBoolean())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record PebbleProjectileSyncPayload(
			UUID id,
			double x,
			double y,
			double z,
			double vx,
			double vy,
			double vz,
			boolean active
	) implements CustomPacketPayload {
		public static final Type<PebbleProjectileSyncPayload> TYPE = new Type<>(HospitalMod.id("pebble_projectile_sync"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PebbleProjectileSyncPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeUUID(p.id());
					buf.writeDouble(p.x());
					buf.writeDouble(p.y());
					buf.writeDouble(p.z());
					buf.writeDouble(p.vx());
					buf.writeDouble(p.vy());
					buf.writeDouble(p.vz());
					buf.writeBoolean(p.active());
				},
				buf -> new PebbleProjectileSyncPayload(
						buf.readUUID(),
						buf.readDouble(), buf.readDouble(), buf.readDouble(),
						buf.readDouble(), buf.readDouble(), buf.readDouble(),
						buf.readBoolean()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record SoloEscapeStatePayload(
			String routeType,
			String phase,
			boolean hasPos,
			BlockPos pos,
			String facing,
			float ambientRadius
	) implements CustomPacketPayload {
		public static final Type<SoloEscapeStatePayload> TYPE = new Type<>(HospitalMod.id("solo_escape_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SoloEscapeStatePayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeUtf(p.routeType() == null ? "NONE" : p.routeType());
					buf.writeUtf(p.phase() == null ? "DORMANT" : p.phase());
					buf.writeBoolean(p.hasPos());
					buf.writeBlockPos(p.pos() == null ? BlockPos.ZERO : p.pos());
					buf.writeUtf(p.facing() == null ? "north" : p.facing());
					buf.writeFloat(p.ambientRadius());
				},
				buf -> new SoloEscapeStatePayload(
						buf.readUtf(),
						buf.readUtf(),
						buf.readBoolean(),
						buf.readBlockPos(),
						buf.readUtf(),
						buf.readFloat()
				)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
