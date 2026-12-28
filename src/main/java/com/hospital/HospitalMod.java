package com.hospital;

import com.hospital.block.ModBlockEntities;
import com.hospital.block.ModBlocks;
import com.hospital.chair.ElectricChairManager;
import com.hospital.combat.CombatManager;
import com.hospital.combat.HealingManager;
import com.hospital.command.HospitalCommands;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchManager;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.doctor.DoctorAbilityManager;
import com.hospital.item.ModItemGroups;
import com.hospital.item.ModItems;
import com.hospital.network.HospitalPayloads;
import com.hospital.pallet.PalletManager;
import com.hospital.sound.ModSounds;
import com.hospital.window.JumpGuard;
import com.hospital.window.VaultManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.world.InteractionResult;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

public class HospitalMod implements ModInitializer {
	public static final String MOD_ID = "hospital";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static HospitalConfig config;
	private static MatchManager matchManager;

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}

	public static HospitalConfig getConfig() {
		return config;
	}

	public static void reloadConfig() {
		config = config.reload();
		LOGGER.info("Reloaded Hospital config from {}", config.getSourcePath());
	}

	public static MatchManager getMatchManager() {
		return matchManager;
	}

	public static void broadcastWindowConfig(MinecraftServer server) {
		if (server == null) {
			return;
		}
		HospitalPayloads.SyncWindowConfigPayload payload =
				new HospitalPayloads.SyncWindowConfigPayload(config.snapshotWindowSettings());
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	public static void broadcastPalletConfig(MinecraftServer server) {
		if (server == null) {
			return;
		}
		HospitalPayloads.SyncPalletConfigPayload payload =
				new HospitalPayloads.SyncPalletConfigPayload(config.snapshotPalletSettings());
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	public static void broadcastCombatConfig(MinecraftServer server) {
		if (server == null) {
			return;
		}
		HospitalPayloads.SyncCombatConfigPayload payload =
				new HospitalPayloads.SyncCombatConfigPayload(config.snapshotCombatSettings());
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	public static void broadcastDoctorConfig(MinecraftServer server) {
		if (server == null) {
			return;
		}
		HospitalPayloads.SyncDoctorConfigPayload payload =
				new HospitalPayloads.SyncDoctorConfigPayload(config.snapshotDoctorSettings());
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	public static void broadcastEscapeConfig(MinecraftServer server) {
		if (server == null) {
			return;
		}
		HospitalPayloads.SyncEscapeConfigPayload payload =
				new HospitalPayloads.SyncEscapeConfigPayload(config.snapshotEscapeSettings());
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	@Override
	public void onInitialize() {
		Path configPath = FabricLoader.getInstance().getConfigDir().resolve("hospital.json");
		config = HospitalConfig.load(configPath);
		matchManager = new MatchManager();

		ModBlocks.register();
		ModBlockEntities.register();
		ModItems.register();
		ModItemGroups.register();
		ModSounds.register();
		HospitalPayloads.register();

		// Register C2S play handlers
		com.hospital.block.GarageGateBlock.serverIsDoctor = p ->
				matchManager != null
						&& matchManager.getState() == MatchState.ACTIVE
						&& matchManager.getRoleManager().getRole(p.getUUID()) == PlayerRole.DOCTOR;
		com.hospital.block.HelicopterPartBlock.serverIsGone =
				com.hospital.escape.helicopter.HelicopterManager::isHelicopterGone;
		com.hospital.block.HelicopterPartBlock.serverIsPassenger = p ->
				com.hospital.escape.helicopter.HelicopterManager.isPlayerInHelicopter(p.getUUID());

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.UpdateEscapeConfigPayload.TYPE,
				(payload, context) -> context.server().execute(() -> {
					ServerPlayer sender = context.player();
					if (!sender.hasPermissions(2)) {
						sender.sendSystemMessage(Component.translatable("hospital.escape.config.no_permission"));
						return;
					}
					config.applyEscapeSettings(payload.settings());
					config.save(config.getSourcePath());
					broadcastEscapeConfig(context.server());
					sender.sendSystemMessage(Component.translatable("hospital.escape.config.saved"));
				}));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.PickupObjectiveItemPayload.TYPE,
				(payload, context) -> context.server().execute(() ->
						com.hospital.objective.SurvivorInventoryManager.handlePickupRequest(context.player(), payload.instanceId())));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.DropObjectiveItemPayload.TYPE,
				(payload, context) -> context.server().execute(() ->
						com.hospital.objective.SurvivorInventoryManager.handleDropRequest(context.player(), payload.slotIndex())));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.SelectInventorySlotPayload.TYPE,
				(payload, context) -> context.server().execute(() ->
						com.hospital.objective.SurvivorInventoryManager.handleSelectSlot(context.player(), payload.slotIndex())));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.HelicopterActionPayload.TYPE,
				(payload, context) -> context.server().execute(() ->
						com.hospital.escape.helicopter.HelicopterManager.handleAction(context.player(), payload.action())));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.HelicopterEjectHoldPayload.TYPE,
				(payload, context) -> context.server().execute(() ->
						com.hospital.escape.helicopter.HelicopterManager.handleDoctorEjectHold(context.player(), payload.holding())));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.ObjectiveHoldPayload.TYPE,
				(payload, context) -> context.server().execute(() -> {
					if ("HELI".equals(payload.targetKind())) {
						com.hospital.escape.helicopter.HelicopterManager.handleInstallHold(context.player(), payload.holding());
					} else if ("SEWER".equals(payload.targetKind())) {
						com.hospital.escape.sewer.SewerManager.handleHold(context.player(), payload.pos(), payload.holding());
					} else if ("SOLO_ESCAPE".equals(payload.targetKind())) {
						com.hospital.escape.solo.SoloEscapeManager.handleHold(context.player(), payload.pos(), payload.holding());
					}
				}));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.OpenConfigScreenRequestPayload.TYPE,
				(payload, context) -> context.server().execute(() ->
						matchManager.requestOpenConfigScreen(context.player(), payload.configId())));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.SpecialItemUsePayload.TYPE,
				(payload, context) -> context.server().execute(() ->
						com.hospital.objective.SpecialItemManager.handleUseInput(context.player(), payload.holding())));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.VaultRequestPayload.TYPE,
				(payload, context) -> context.server().execute(() ->
						VaultManager.handleVaultRequest(context.player(), payload)));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.UpdateWindowConfigPayload.TYPE,
				(payload, context) -> context.server().execute(() -> {
					ServerPlayer sender = context.player();
					if (!sender.hasPermissions(2)) {
						sender.sendSystemMessage(Component.translatable("hospital.window.config.no_permission"));
						return;
					}
					config.applyWindowSettings(payload.settings());
					config.save(config.getSourcePath());
					broadcastWindowConfig(context.server());
					sender.sendSystemMessage(Component.translatable("hospital.window.config.saved"));
				}));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.PalletInteractRequestPayload.TYPE,
				(payload, context) -> context.server().execute(() ->
						PalletManager.handleInteractRequest(context.player(), payload)));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.UpdatePalletConfigPayload.TYPE,
				(payload, context) -> context.server().execute(() -> {
					ServerPlayer sender = context.player();
					if (!sender.hasPermissions(2)) {
						sender.sendSystemMessage(Component.translatable("hospital.pallet.config.no_permission"));
						return;
					}
					config.applyPalletSettings(payload.settings());
					config.save(config.getSourcePath());
					broadcastPalletConfig(context.server());
					sender.sendSystemMessage(Component.translatable("hospital.pallet.config.saved"));
				}));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.DoctorAttackRequestPayload.TYPE,
				(payload, context) -> context.server().execute(() ->
						CombatManager.handleAttackRequest(context.player())));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.HealToggleRequestPayload.TYPE,
				(payload, context) -> context.server().execute(() ->
						HealingManager.handleToggleRequest(context.player(), payload.targetId())));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.ChairRescueHoldPayload.TYPE,
				(payload, context) -> context.server().execute(() ->
						ElectricChairManager.handleRescueHold(context.player(), payload.chairPos(), payload.holding())));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.ChairSkillCheckInputPayload.TYPE,
				(payload, context) -> context.server().execute(() ->
						ElectricChairManager.handleSkillCheckInput(context.player(), payload.checkId(), payload.cursorProgress())));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.UpdateCombatConfigPayload.TYPE,
				(payload, context) -> context.server().execute(() -> {
					ServerPlayer sender = context.player();
					if (!sender.hasPermissions(2)) {
						sender.sendSystemMessage(Component.translatable("hospital.combat.config.no_permission"));
						return;
					}
					config.applyCombatSettings(payload.settings());
					config.save(config.getSourcePath());
					broadcastCombatConfig(context.server());
					sender.sendSystemMessage(Component.translatable("hospital.combat.config.saved"));
				}));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.DoctorAbilityInputPayload.TYPE,
				(payload, context) -> context.server().execute(() ->
						DoctorAbilityManager.handleInput(context.player(), payload.abilityId(), payload.holding())));

		ServerPlayNetworking.registerGlobalReceiver(HospitalPayloads.UpdateDoctorConfigPayload.TYPE,
				(payload, context) -> context.server().execute(() -> {
					ServerPlayer sender = context.player();
					if (!sender.hasPermissions(2)) {
						sender.sendSystemMessage(Component.translatable("hospital.doctor.config.no_permission"));
						return;
					}
					config.applyDoctorSettings(payload.settings());
					config.save(config.getSourcePath());
					broadcastDoctorConfig(context.server());
					sender.sendSystemMessage(Component.translatable("hospital.doctor.config.saved"));
				}));

		// Suppress vanilla melee damage during ACTIVE matches or with Scalpel
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
			if (!world.isClientSide && player instanceof ServerPlayer sp && CombatManager.shouldSuppressVanillaDamage(sp)) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});

		// Block ALL block/entity interactions for ghosts (SPECTATOR/DEAD) and seated Survivors,
		// AND block vanilla BlockItem placement during ACTIVE matches without blocking Hospital
		// interactive blocks (doors, panels, readers, buttons, vents) whose useWithoutItem consumes clicks.
		UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
			if (!world.isClientSide && isInteractionBlockedInMatch(player)) {
				return InteractionResult.FAIL;
			}
			if (!world.isClientSide && matchManager != null && matchManager.getState() == MatchState.ACTIVE
					&& player.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.BlockItem) {
				PlayerRole role = matchManager.getRoleManager().getRole(player.getUUID());
				if ((role == PlayerRole.SURVIVOR || role == PlayerRole.DOCTOR)
						&& !isServerConsumingInteractiveBlock(world.getBlockState(hitResult.getBlockPos()).getBlock())) {
					return InteractionResult.FAIL;
				}
			}
			return InteractionResult.PASS;
		});

		UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
			if (!world.isClientSide && isInteractionBlockedInMatch(player)) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});

		AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
			if (!world.isClientSide && isInteractionBlockedInMatch(player)) {
				return InteractionResult.FAIL;
			}
			// Intercept non-sneaking LMB on LobbySelectorBlock so Creative mode cycles -1 instead of breaking.
			// Shift + LMB breaks/removes normally.
			if (!player.isShiftKeyDown()
					&& world.getBlockState(pos).getBlock() instanceof com.hospital.block.LobbySelectorBlock selector) {
				if (!world.isClientSide && player instanceof ServerPlayer sp) {
					selector.cycle(sp, -1);
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});

		// Server-side vanilla jump suppression for ALL non-spectator, non-flying players during ACTIVE matches
		JumpGuard.setServerGuard(player -> {
			if (matchManager.getState() != MatchState.ACTIVE) {
				return false;
			}
			if (PalletManager.isDoctorLocked(player.getUUID())
					|| CombatManager.isDoctorActionLocked(player.getUUID())
					|| DoctorAbilityManager.isDoctorActionBlocked(player.getUUID())) {
				return true;
			}
			PlayerMatchData data = matchManager.getRoleManager().getData(player.getUUID());
			if (data.getHealthState() == SurvivorHealthState.ON_CHAIR || HealingManager.isHealingActive(player.getUUID())) {
				return true;
			}
			if (!config.disableVanillaJumpInMatch) {
				return false;
			}
			return !player.isSpectator() && !player.getAbilities().flying;
		});

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				HospitalCommands.register(dispatcher));

		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			com.hospital.core.HospitalWorldEnvironment.enforce(server, true);
			matchManager.hydrateFunctionalBlocks(server.overworld());
			LOGGER.info("Hospital mod initialized on server (state={})", matchManager.getState());
		});

		ServerLifecycleEvents.SERVER_STOPPING.register(server -> matchManager.onServerStopping());

		ServerTickEvents.END_SERVER_TICK.register(matchManager::tick);

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				matchManager.onPlayerJoin(handler.player));

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
				matchManager.onPlayerDisconnect(handler.player));

		LOGGER.info("Hospital v0.6.3-beta.1 initialized.");
	}

	private static boolean isServerConsumingInteractiveBlock(net.minecraft.world.level.block.Block block) {
		return block instanceof com.hospital.block.LockedDoorBlock
				|| block instanceof com.hospital.block.ElectricalPanelBlock
				|| block instanceof com.hospital.block.ElevatorReaderBlock
				|| block instanceof com.hospital.block.ElevatorButtonBlock
				|| block instanceof com.hospital.block.VentHatchBlock
				|| block instanceof com.hospital.block.SoloHatchBlock
				|| block instanceof com.hospital.block.SoloEscapeWindowBlock;
	}

	private static boolean isInteractionBlockedInMatch(net.minecraft.world.entity.player.Player player) {
		if (player == null || matchManager == null || matchManager.getState() != MatchState.ACTIVE) {
			return false;
		}
		if (player.isSpectator()) {
			return true;
		}
		PlayerRole role = matchManager.getRoleManager().getRole(player.getUUID());
		if (role == PlayerRole.SPECTATOR) {
			return true;
		}
		SurvivorHealthState hs = matchManager.getRoleManager().getData(player.getUUID()).getHealthState();
		return hs == SurvivorHealthState.DEAD || hs == SurvivorHealthState.ON_CHAIR;
	}
}
