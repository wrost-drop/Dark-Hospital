package com.hospital.client;

import com.hospital.HospitalMod;
import com.hospital.block.ModBlockEntities;
import com.hospital.block.ModBlocks;
import com.hospital.aura.ExitStatus;
import com.hospital.aura.ExitType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.minecraft.client.renderer.RenderType;
import com.hospital.client.anim.ClientPlayerAnimRegistry;
import com.hospital.client.aura.ClientAuraManager;
import com.hospital.client.camera.ClientCameraController;
import com.hospital.client.chair.ClientChairController;
import com.hospital.client.combat.ClientCombatController;
import com.hospital.client.combat.ClientHealthController;
import com.hospital.client.doctor.ClientDoctorAbilityController;
import com.hospital.client.hud.EyeTransitionOverlay;
import com.hospital.client.hud.SkillCheckOverlay;
import com.hospital.client.pallet.ClientPalletController;
import com.hospital.client.render.BloodTrailRenderer;
import com.hospital.client.render.DischargeWaveRenderer;
import com.hospital.client.render.ElectricChairBlockEntityRenderer;
import com.hospital.client.render.LoudNoiseRenderer;
import com.hospital.client.render.PalletBlockEntityRenderer;
import com.hospital.client.render.ScreamWaveRenderer;
import com.hospital.client.render.ScratchMarkRenderer;
import com.hospital.client.render.TerrorHeartRenderer;
import com.hospital.client.render.WindowBlockEntityRenderer;
import com.hospital.client.render.WorldAuraRenderer;
import com.hospital.client.screen.CombatConfigScreen;
import com.hospital.client.screen.DoctorConfigScreen;
import com.hospital.client.screen.PalletConfigScreen;
import com.hospital.client.screen.WindowConfigScreen;
import com.hospital.client.state.ClientGameState;
import com.hospital.client.terror.ClientTerrorController;
import com.hospital.client.window.ClientVaultController;
import com.hospital.combat.DoctorAttackState;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.doctor.DoctorAbilityState;
import com.hospital.network.HospitalPayloads;
import com.hospital.window.JumpGuard;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

public class HospitalModClient implements ClientModInitializer {
	public static KeyMapping pickupKey;
	public static KeyMapping wailingScreamKey;
	public static KeyMapping sharedMenuKey;

	private static MatchState matchState = MatchState.LOBBY;
	private static PlayerRole playerRole = PlayerRole.SPECTATOR;

	private static Component bannerText = null;
	private static int bannerTicksRemaining = 0;

	public static MatchState getMatchState() {
		return matchState;
	}

	public static PlayerRole getPlayerRole() {
		return playerRole;
	}

	@Override
	public void onInitializeClient() {
		pickupKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.hospital.pickup",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_F,
				"key.category.hospital"
		));
		// Default UNKNOWN so Shift stays bound to mc.options.keyShift;
		// ClientDoctorAbilityController polls keyShift directly when this binding is unbound.
		wailingScreamKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.hospital.wailing_scream",
				InputConstants.Type.KEYSYM,
				InputConstants.UNKNOWN.getValue(),
				"key.category.hospital"
		));
		sharedMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.hospital.shared_menu",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_E,
				"key.category.hospital"
		));

		JumpGuard.setClientGuard(ClientVaultController::shouldSuppressVanillaJump);

		BlockEntityRenderers.register(ModBlockEntities.WINDOW_BLOCK_ENTITY, WindowBlockEntityRenderer::new);
		BlockEntityRenderers.register(ModBlockEntities.PALLET_BLOCK_ENTITY, PalletBlockEntityRenderer::new);
		BlockEntityRenderers.register(ModBlockEntities.ELECTRIC_CHAIR_BLOCK_ENTITY, ElectricChairBlockEntityRenderer::new);
		BlockEntityRenderers.register(ModBlockEntities.HELICOPTER_BLOCK_ENTITY, com.hospital.client.render.HelicopterBlockEntityRenderer::new);
		BlockEntityRenderers.register(ModBlockEntities.LOBBY_PLAY_BUTTON_BLOCK_ENTITY, com.hospital.client.render.LobbyPlayButtonRenderer::new);
		BlockEntityRenderers.register(ModBlockEntities.LOBBY_SELECTOR_BLOCK_ENTITY, com.hospital.client.render.LobbySelectorRenderer::new);
		BlockEntityRenderers.register(ModBlockEntities.LOBBY_CONFIG_BUTTON_BLOCK_ENTITY, com.hospital.client.render.LobbyConfigButtonRenderer::new);

		// Cutout & Translucent render layers for Wave 3/4a/5 blocks (no black alpha boxes)
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(),
				ModBlocks.SIGN_EXIT,
				ModBlocks.SIGN_OR,
				ModBlocks.SIGN_MORGUE,
				ModBlocks.SIGN_B1,
				ModBlocks.SIGN_ROOF,
				ModBlocks.POSTER_NOTICE,
				ModBlocks.WINDOW_ASYLUM_BARS_VERT,
				ModBlocks.WINDOW_ASYLUM_BARS_GRID,
				ModBlocks.FENCE_CHAINLINK,
				ModBlocks.FENCE_CHAINLINK_TORN,
				ModBlocks.HOSPITAL_CEILING_GRATE,
				ModBlocks.SEWER_BARRIER,
				ModBlocks.SOLO_HATCH,
				ModBlocks.VENT_HATCH,
				ModBlocks.RUSTY_LADDER,
				ModBlocks.ELEVATOR_DOOR,
				ModBlocks.GARAGE_GATE,
				ModBlocks.HOSPITAL_BED,
				ModBlocks.HOSPITAL_GURNEY,
				ModBlocks.HOSPITAL_DESK,
				ModBlocks.METAL_SHELF,
				ModBlocks.OPERATING_TABLE,
				ModBlocks.KITCHEN_COUNTER,
				ModBlocks.HOSPITAL_CHAIR,
				ModBlocks.LOCKER_UNIT,
				ModBlocks.CREMATORIUM_FURNACE,
				ModBlocks.ELECTRICAL_GENERATOR,
				ModBlocks.HOSPITAL_CEILING_LAMP,
				ModBlocks.HOSPITAL_CEILING_LAMP_WARM,
				ModBlocks.ROOF_WARNING_BEACON,
				ModBlocks.OR_SURGICAL_LAMP,
				ModBlocks.HELIPAD_FLOODLIGHT,
				ModBlocks.HOSPITAL_BENCH,
				ModBlocks.RECEPTION_DESK,
				ModBlocks.CHAIR_PILE,
				ModBlocks.LOBBY_SPAWN_MARKER,
				ModBlocks.GAME_SPAWN_MARKER
		);
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.translucent(),
				ModBlocks.DECAL_BLOOD_SPLATTER,
				ModBlocks.DECAL_BLOOD_DRAG,
				ModBlocks.DECAL_WATER_PUDDLE,
				ModBlocks.DECAL_FLOOR_CRACKS,
				ModBlocks.DECAL_BLOOD_HANDPRINT,
				ModBlocks.DECAL_WALL_MOLD,
				ModBlocks.WINDOW_WARD_CRACKED,
				ModBlocks.WINDOW_WARD_SHATTERED,
				ModBlocks.SOLO_ESCAPE_WINDOW,
				ModBlocks.PARTITION_FROSTED_GLASS,
				ModBlocks.LOCKED_DOOR,
				ModBlocks.HOSPITAL_CABINET,
				ModBlocks.LAB_BENCH
		);
		com.hospital.block.GarageGateBlock.clientIsDoctor = p ->
				matchState == MatchState.ACTIVE && playerRole == PlayerRole.DOCTOR;
		com.hospital.block.HelicopterPartBlock.clientIsGone = () -> {
			HospitalPayloads.HelicopterStatePayload h = ClientGameState.getHelicopterState();
			return h != null && ("FLYING".equals(h.phase()) || "DEPARTED".equals(h.phase()));
		};
		com.hospital.block.HelicopterPartBlock.clientIsPassenger = p -> {
			HospitalPayloads.HelicopterStatePayload h = ClientGameState.getHelicopterState();
			return h != null && h.passengers().contains(p.getUUID());
		};
		WorldRenderEvents.LAST.register(LoudNoiseRenderer::render);
		WorldRenderEvents.LAST.register(BloodTrailRenderer::render);
		WorldRenderEvents.LAST.register(ScratchMarkRenderer::render);
		WorldRenderEvents.LAST.register(DischargeWaveRenderer::render);
		WorldRenderEvents.LAST.register(ScreamWaveRenderer::render);
		WorldRenderEvents.LAST.register(WorldAuraRenderer::render);
		WorldRenderEvents.LAST.register(TerrorHeartRenderer::render);
		WorldRenderEvents.LAST.register(com.hospital.client.render.RedStainRenderer::render);
		WorldRenderEvents.LAST.register(com.hospital.client.render.GroundItemRenderer::render);
		WorldRenderEvents.LAST.register(com.hospital.client.render.PebbleProjectileRenderer::render);

		// Co-op healing RMB toggle on injured teammate (ACTIVE match only, living Survivors only)
		UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
			if (world.isClientSide && hand == InteractionHand.MAIN_HAND && entity instanceof Player target
					&& matchState == MatchState.ACTIVE && playerRole == PlayerRole.SURVIVOR
					&& !player.isSpectator() && !target.isSpectator()) {
				SurvivorHealthState selfHealth = ClientHealthController.getInfo(player.getUUID()).state;
				if ((selfHealth == SurvivorHealthState.HEALTHY || selfHealth == SurvivorHealthState.INJURED)
						&& ClientHealthController.getInfo(target.getUUID()).state == SurvivorHealthState.INJURED) {
					ClientPlayNetworking.send(new HospitalPayloads.HealToggleRequestPayload(target.getUUID()));
					return InteractionResult.SUCCESS;
				}
			}
			return InteractionResult.PASS;
		});

		// S2C handlers
		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SyncMatchStatePayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
					MatchState prev = matchState;
					try {
						matchState = MatchState.valueOf(payload.matchState());
					} catch (IllegalArgumentException e) {
						matchState = MatchState.LOBBY;
					}
					playerRole = PlayerRole.fromId(payload.playerRole());
					if (prev != MatchState.LOBBY && matchState == MatchState.LOBBY) {
						ClientCombatController.resetOnDisconnect();
						ClientHealthController.resetOnDisconnect();
						ClientChairController.resetOnDisconnect();
						ClientVaultController.resetOnDisconnect();
						ClientDoctorAbilityController.resetOnDisconnect();
						ClientTerrorController.resetOnDisconnect();
						ClientAuraManager.resetOnDisconnect();
						ClientGameState.resetOnDisconnect();
						com.hospital.client.objective.ClientObjectiveController.resetOnDisconnect();
			com.hospital.client.objective.ClientSoloEscapeController.resetOnDisconnect();
						ClientPlayerAnimRegistry.clearAll();
						LoudNoiseRenderer.clear();
						BloodTrailRenderer.clear();
						ScratchMarkRenderer.clear();
						DischargeWaveRenderer.clear();
						ScreamWaveRenderer.clear();
						com.hospital.client.render.PebbleProjectileRenderer.clear();
						if (context.client().screen instanceof com.hospital.client.screen.SharedMenuScreen
								|| context.client().screen instanceof com.hospital.client.screen.GuideScreen
								|| context.client().screen instanceof com.hospital.client.screen.MatchEndScreen) {
							context.client().setScreen(null);
						}
					}
					ClientCameraController.enforceCurrentCamera(context.client());
				}));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.GlobalNotificationPayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
					Object[] args = payload.args().toArray();
					bannerText = Component.translatable(payload.translationKey(), args);
					bannerTicksRemaining = Math.max(1, payload.durationTicks());
				}));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.VaultStartPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientVaultController.onVaultStart(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.VaultEndPayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
					ClientVaultController.onVaultEnd(payload);
					ClientPlayerAnimRegistry.onVaultEnded(payload.playerId());
				}));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.WindowLockSyncPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientVaultController.updateLock(
						payload.masterPos(), payload.remainingLockTicks(), payload.currentVaultCount())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.ClearWindowLocksPayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
					ClientVaultController.clearAllLocks();
					LoudNoiseRenderer.clear();
				}));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.LoudNoiseAlertPayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
					LoudNoiseRenderer.addAlert(payload.x(), payload.y(), payload.z(), payload.durationTicks());
					Minecraft mc = context.client();
					if (mc.player != null) {
						mc.player.playSound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.9f, 0.7f);
					}
				}));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SyncWindowConfigPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientVaultController.applySyncedConfig(payload.settings())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.OpenWindowConfigScreenPayload.TYPE, (payload, context) ->
				context.client().execute(() -> context.client().setScreen(new WindowConfigScreen())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.PalletDropAnimPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientPalletController.onDropAnim(context.client(), payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.PalletLockStatePayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientPalletController.onLockState(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SyncPalletConfigPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientPalletController.applySyncedConfig(payload.settings())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.OpenPalletConfigScreenPayload.TYPE, (payload, context) ->
				context.client().execute(() -> context.client().setScreen(new PalletConfigScreen())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SyncHealthStatePayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientHealthController.onHealthSync(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.DoctorAttackStatePayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientCombatController.onAttackState(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.BloodTrailSpawnPayload.TYPE, (payload, context) ->
				context.client().execute(() -> BloodTrailRenderer.addDecal(
						payload.x(), payload.y(), payload.z(), payload.durationTicks(), payload.variant())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.HealProgressPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientHealthController.onHealProgress(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.ChairStateSyncPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientChairController.onChairSync(context.client(), payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.ChairRescueProgressPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientChairController.onRescueProgress(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.EyeTransitionPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientChairController.onEyeTransition(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SkillCheckStartPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientChairController.onSkillCheckStart(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SkillCheckResultPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientChairController.onSkillCheckResult(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SyncCombatConfigPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientCameraController.applySyncedConfig(payload.settings())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.OpenCombatConfigScreenPayload.TYPE, (payload, context) ->
				context.client().execute(() -> context.client().setScreen(new CombatConfigScreen())));

		// Phase 4 S2C handlers
		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SyncDoctorConfigPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientGameState.applyDoctorConfig(payload.settings())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.OpenDoctorConfigScreenPayload.TYPE, (payload, context) ->
				context.client().execute(() -> context.client().setScreen(new DoctorConfigScreen())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SyncRosterPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientGameState.applyRoster(payload.entries())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SyncExitMarkersPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientGameState.applyExitMarkers(payload.entries())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.DoctorAbilityStatePayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientGameState.applyDoctorAbilityState(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.DischargeWavePayload.TYPE, (payload, context) ->
				context.client().execute(() -> DischargeWaveRenderer.addWave(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.ScreamWavePayload.TYPE, (payload, context) ->
				context.client().execute(() -> ScreamWaveRenderer.addPulse(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.AuraRevealPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientAuraManager.onAuraReveal(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.TerrorRadiusSyncPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientTerrorController.onServerSync(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.ScratchMarkSpawnPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ScratchMarkRenderer.addMark(
						payload.x(), payload.y(), payload.z(),
						payload.yawRad(), payload.durationTicks(), payload.variant(), payload.face())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.PlayerAnimEventPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientPlayerAnimRegistry.onAnimEvent(payload)));

		// Phase 5 S2C handlers
		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SyncEscapeConfigPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientGameState.applyEscapeConfig(payload.settings())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.OpenEscapeConfigScreenPayload.TYPE, (payload, context) ->
				context.client().execute(() -> context.client().setScreen(new com.hospital.client.screen.EscapeConfigScreen())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SyncGroundItemsPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientGameState.applyGroundItemsFull(payload.items())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.GroundItemDeltaPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientGameState.applyGroundItemDelta(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SyncInventoryPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientGameState.applyInventory(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SyncObjectiveProgressPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientGameState.applyObjectiveProgress(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.HelicopterStatePayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientGameState.applyHelicopterState(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.ElevatorStatePayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientGameState.applyElevatorState(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SewerStatePayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientGameState.applySewerState(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SoloEscapeStatePayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientGameState.applySoloEscapeState(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.VentTransitPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientGameState.applyVentTransit(payload.playerId(), payload.inVent())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.GlobalSoundEventPayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
					Minecraft mc = context.client();
					if (mc.player != null) {
						net.minecraft.sounds.SoundEvent ev = switch (payload.soundId()) {
							case "power_restored" -> com.hospital.sound.ModSounds.POWER_RESTORED;
							case "elevator_unlock" -> com.hospital.sound.ModSounds.ELEVATOR_UNLOCK;
							case "lobby_button_click" -> com.hospital.sound.ModSounds.LOBBY_BUTTON_CLICK;
							case "lobby_countdown_tick" -> com.hospital.sound.ModSounds.LOBBY_COUNTDOWN_TICK;
							case "match_start_go" -> com.hospital.sound.ModSounds.MATCH_START_GO;
							case "match_end_fanfare" -> com.hospital.sound.ModSounds.MATCH_END_FANFARE;
							case "solo_escape_spawn" -> com.hospital.sound.ModSounds.SOLO_ESCAPE_SPAWN;
							default -> SoundEvents.NOTE_BLOCK_CHIME.value();
						};
						mc.player.playSound(ev, payload.volume(), payload.pitch());
					}
				}));

		// Phase 6 S2C handlers
		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.SyncLobbyStatePayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientGameState.applyLobbyState(payload)));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.OpenConfigHubPayload.TYPE, (payload, context) ->
				context.client().execute(() -> context.client().setScreen(new com.hospital.client.screen.ConfigHubScreen())));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.MatchEndPayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
					ClientGameState.applyMatchEnd(payload);
					context.client().setScreen(new com.hospital.client.screen.MatchEndScreen(payload));
				}));

		ClientPlayNetworking.registerGlobalReceiver(HospitalPayloads.PebbleProjectileSyncPayload.TYPE, (payload, context) ->
				context.client().execute(() -> com.hospital.client.render.PebbleProjectileRenderer.onSync(payload)));

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			matchState = MatchState.LOBBY;
			playerRole = PlayerRole.SPECTATOR;
			bannerText = null;
			bannerTicksRemaining = 0;
			ClientVaultController.resetOnDisconnect();
			ClientCombatController.resetOnDisconnect();
			ClientHealthController.resetOnDisconnect();
			ClientChairController.resetOnDisconnect();
			ClientDoctorAbilityController.resetOnDisconnect();
			ClientTerrorController.resetOnDisconnect();
			ClientAuraManager.resetOnDisconnect();
			ClientGameState.resetOnDisconnect();
			com.hospital.client.objective.ClientObjectiveController.resetOnDisconnect();
			com.hospital.client.objective.ClientSoloEscapeController.resetOnDisconnect();
			ClientPlayerAnimRegistry.clearAll();
			LoudNoiseRenderer.clear();
			BloodTrailRenderer.clear();
			ScratchMarkRenderer.clear();
			DischargeWaveRenderer.clear();
			ScreamWaveRenderer.clear();
			com.hospital.client.render.PebbleProjectileRenderer.clear();
		});

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (bannerTicksRemaining > 0) {
				bannerTicksRemaining--;
				if (bannerTicksRemaining == 0) {
					bannerText = null;
				}
			}
			ClientCameraController.enforceCurrentCamera(client);
			ClientDoctorAbilityController.tick(client);
			ClientCombatController.tick(client);
			ClientHealthController.tick(client);
			ClientChairController.tick(client);
			EyeTransitionOverlay.tick(); // Tick across all MatchStates so LOBBY return fades in cleanly!
			ClientVaultController.tick(client);
			ClientTerrorController.tick(client);
			ClientAuraManager.tick(client);
			com.hospital.client.objective.ClientObjectiveController.tick(client);
			com.hospital.client.objective.ClientSoloEscapeController.tick(client);
			ClientPlayerAnimRegistry.tick(client);
			LoudNoiseRenderer.tick();
			BloodTrailRenderer.tick();
			ScratchMarkRenderer.tick();
			DischargeWaveRenderer.tick();
			ScreamWaveRenderer.tick();
			com.hospital.client.render.PebbleProjectileRenderer.tick();
		});

		HudRenderCallback.EVENT.register((graphics, deltaTracker) ->
				com.hospital.client.hud.HospitalHudRenderer.render(graphics, deltaTracker, bannerText, bannerTicksRemaining));

		HospitalMod.LOGGER.info("Hospital client v0.6.3-beta.1 initialized.");
	}
}
