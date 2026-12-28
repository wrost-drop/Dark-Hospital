package com.hospital.command;

import com.hospital.HospitalMod;
import com.hospital.combat.CombatManager;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchManager;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.door.LockedDoorManager;
import com.hospital.escape.elevator.ElevatorManager;
import com.hospital.escape.elevator.ElevatorStateMachine.Side;
import com.hospital.escape.helicopter.HelicopterManager;
import com.hospital.escape.sewer.SewerManager;
import com.hospital.item.ModItems;
import com.hospital.network.HospitalPayloads;
import com.hospital.objective.ObjectiveItemInstance;
import com.hospital.objective.ObjectiveItemType;
import com.hospital.objective.SurvivorInventoryManager;
import com.hospital.spawn.RoomDefinition;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;

public final class HospitalCommands {
	private static final List<String> WINDOW_CONFIG_KEYS = List.of(
			"fast_vault_seconds",
			"medium_vault_seconds",
			"slow_vault_seconds",
			"doctor_vault_seconds",
			"cone_half_angle_deg",
			"min_sprint_ticks",
			"cone_grace_blocks",
			"vault_reach_blocks",
			"loud_noise_radius",
			"loud_noise_duration",
			"lock_threshold",
			"lock_seconds",
			"lock_affects_doctor",
			"disable_vanilla_jump",
			"pallet_stun_seconds",
			"pallet_blindness_seconds",
			"pallet_stun_width",
			"pallet_stun_length",
			"pallet_break_seconds",
			"pallet_slow_vault_seconds",
			"pallet_fast_vault_seconds",
			"pallet_reach_blocks",
			"pallet_drop_anim_ticks",
			"pallet_noise_on_drop",
			"pallet_noise_on_fast_vault",
			"lunge_distance_blocks",
			"lunge_duration_ticks",
			"lunge_forward_reach",
			"lunge_half_width",
			"doctor_hit_lock_seconds",
			"doctor_miss_slow_seconds",
			"doctor_miss_slow_fraction",
			"survivor_hit_boost_seconds",
			"survivor_hit_boost_multiplier",
			"enforce_role_camera",
			"survivor_camera_distance",
			"blood_trail_seconds",
			"blood_broadcast_range",
			"groan_min_seconds",
			"groan_max_seconds",
			"heal_duration_seconds",
			"heal_reach_blocks",
			"chair_stage_seconds",
			"chair_rescue_seconds",
			"chair_rescue_reach",
			"chair_execution_seconds",
			"post_rescue_invuln_seconds",
			"skillcheck_min_seconds",
			"skillcheck_max_seconds",
			"skillcheck_penalty_seconds",
			"skillcheck_sweep_seconds",
			"skillcheck_zone_width",
			"skillcheck_latency_grace",
			"chair_corpse_seconds",
			"chair_dissolve_seconds",
			"auto_execute_all_chaired",
			"discharge_charge_seconds",
			"discharge_range_blocks",
			"discharge_width_blocks",
			"discharge_charge_slow",
			"discharge_cancel_slow_seconds",
			"discharge_post_slow_seconds",
			"discharge_cooldown_seconds",
			"discharge_block_interact_seconds",
			"scream_charge_seconds",
			"scream_charge_slow",
			"scream_cooldown_seconds",
			"scream_aura_seconds",
			"scream_noise_seconds",
			"terror_radius_blocks",
			"visual_heartbeat_enabled",
			"scratch_mark_seconds",
			"scratch_marks_doctor_only",
			"enable_survivor_chase_auras",
			"chase_aura_radius_blocks",
			"show_default_ability_hud",
			"enforce_hospital_atmosphere",
			"survivor_speed_multiplier",
			"doctor_speed_over_sprint",
			"floor_b1_f1_y",
			"floor_f1_f2_y",
			"floor_f2_roof_y",
			"survivor_max_items",
			"rare_tier1_chance",
			"consume_keys_on_unlock",
			"elevator_travel_seconds",
			"helicopter_fuel_required",
			"helicopter_install_seconds",
			"helicopter_takeoff_delay_seconds",
			"helicopter_eject_hold_seconds",
			"helicopter_eject_injures",
			"helicopter_scream_block_radius",
			"helicopter_scream_block_seconds",
			"sewer_action_seconds",
			"vent_travel_seconds",
			"ground_item_pickup_reach",
			"ground_item_glow_radius",
			"auto_end_match",
			"match_ending_seconds",
			"escape_seed_override",
			"red_stain_enabled",
			"red_stain_length",
			"red_stain_width",
			"red_stain_opacity",
			"red_stain_visible_to_doctor",
			"lobby_max_survivors",
			"medkit_max_charges",
			"medkit_self_heal_speed",
			"medkit_spawn_count",
			"pebble_spawn_count",
			"pebble_stun_seconds",
			"pebble_throw_speed",
			"solo_escape_enabled",
			"solo_escape_survivor_seconds",
			"solo_escape_doctor_close_seconds",
			"solo_escape_ambient_radius"
	);

	private HospitalCommands() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("hospital")
				.requires(source -> source.hasPermission(2))
				.then(Commands.literal("start").executes(HospitalCommands::startMatch))
				.then(Commands.literal("stop").executes(HospitalCommands::stopMatch))
				.then(Commands.literal("reset").executes(HospitalCommands::resetMatch))
				.then(Commands.literal("status").executes(HospitalCommands::status))
				.then(Commands.literal("setlobbyspawn").executes(HospitalCommands::setLobbySpawn))
				.then(Commands.literal("link").executes(HospitalCommands::giveLinker))
				.then(Commands.literal("give")
						.then(Commands.literal("scalpel").executes(HospitalCommands::giveScalpel))
						.then(Commands.argument("item_id", StringArgumentType.word())
								.suggests((ctx, builder) -> {
									for (ObjectiveItemType t : ObjectiveItemType.values()) {
										builder.suggest(t.getId());
									}
									return builder.buildFuture();
								})
								.executes(HospitalCommands::giveObjectiveItem)
								.then(Commands.argument("room_id", StringArgumentType.word())
										.suggests((ctx, builder) -> {
											for (RoomDefinition r : HospitalMod.getMatchManager().getRoomCatalog().getRooms()) {
												builder.suggest(r.roomId());
											}
											return builder.buildFuture();
										})
										.executes(HospitalCommands::giveObjectiveItemWithRoom))))
				.then(Commands.literal("seed")
						.then(Commands.argument("value", LongArgumentType.longArg())
								.executes(HospitalCommands::setSeed)))
				.then(Commands.literal("reroll").executes(HospitalCommands::reroll))
				.then(Commands.literal("escape_status").executes(HospitalCommands::escapeStatus))
				.then(Commands.literal("solo_escape")
						.executes(ctx -> runSoloEscape(ctx, "random"))
						.then(Commands.argument("mode", StringArgumentType.word())
								.suggests((ctx, builder) -> {
									builder.suggest("random");
									builder.suggest("window");
									builder.suggest("hatch");
									builder.suggest("close");
									builder.suggest("reset");
									return builder.buildFuture();
								})
								.executes(ctx -> runSoloEscape(ctx, StringArgumentType.getString(ctx, "mode")))))
				.then(Commands.literal("unlock_all").executes(HospitalCommands::unlockAll))
				.then(Commands.literal("verify_map").executes(HospitalCommands::verifyMap))
				.then(Commands.literal("escapeconfig").executes(HospitalCommands::openEscapeConfig))
				.then(Commands.literal("health")
						.then(Commands.argument("player", EntityArgument.player())
								.then(Commands.argument("state", StringArgumentType.word())
										.suggests((ctx, builder) -> {
											builder.suggest("healthy");
											builder.suggest("injured");
											return builder.buildFuture();
										})
										.executes(HospitalCommands::setHealth))))
				.then(Commands.literal("windowconfig").executes(HospitalCommands::openWindowConfig))
				.then(Commands.literal("palletconfig").executes(HospitalCommands::openPalletConfig))
				.then(Commands.literal("combatconfig").executes(HospitalCommands::openCombatConfig))
				.then(Commands.literal("doctorconfig").executes(HospitalCommands::openDoctorConfig))
				.then(Commands.literal("config")
						.then(Commands.literal("reload").executes(HospitalCommands::reloadConfig))
						.then(Commands.literal("get").executes(HospitalCommands::getWindowConfig))
						.then(Commands.literal("set")
								.then(Commands.argument("param", StringArgumentType.word())
										.suggests((ctx, builder) -> {
											for (String key : WINDOW_CONFIG_KEYS) {
												builder.suggest(key);
											}
											return builder.buildFuture();
										})
										.then(Commands.argument("value", StringArgumentType.word())
												.executes(HospitalCommands::setWindowConfig)))))
				.then(Commands.literal("role")
						.then(Commands.argument("player", EntityArgument.player())
								.then(Commands.argument("role", StringArgumentType.word())
										.suggests((ctx, builder) -> {
											builder.suggest("doctor");
											builder.suggest("survivor");
											builder.suggest("spectator");
											return builder.buildFuture();
										})
										.executes(HospitalCommands::setRole)))));
	}

	private static int startMatch(CommandContext<CommandSourceStack> ctx) {
		HospitalMod.getMatchManager().startMatch(ctx.getSource().getServer());
		return 1;
	}

	private static int stopMatch(CommandContext<CommandSourceStack> ctx) {
		HospitalMod.getMatchManager().stopMatch(ctx.getSource().getServer());
		return 1;
	}

	private static int resetMatch(CommandContext<CommandSourceStack> ctx) {
		HospitalMod.getMatchManager().resetMatch(ctx.getSource().getServer());
		return 1;
	}

	private static int setLobbySpawn(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		HospitalMod.getMatchManager().setCustomLobbySpawn(player);
		ctx.getSource().sendSuccess(() -> Component.translatable(
				"hospital.cmd.setlobbyspawn.ok",
				String.format(Locale.ROOT, "%.1f", player.getX()),
				String.format(Locale.ROOT, "%.1f", player.getY()),
				String.format(Locale.ROOT, "%.1f", player.getZ())
		), true);
		return 1;
	}

	private static int status(CommandContext<CommandSourceStack> ctx) {
		MatchManager manager = HospitalMod.getMatchManager();
		int doctors = manager.getRoleManager().getPlayersByRole(ctx.getSource().getServer(), PlayerRole.DOCTOR).size();
		int survivors = manager.getRoleManager().getPlayersByRole(ctx.getSource().getServer(), PlayerRole.SURVIVOR).size();
		int resettables = manager.getResetRegistry().size();
		ctx.getSource().sendSuccess(() -> Component.translatable(
				"hospital.cmd.status",
				Component.translatable(manager.getState().getTranslationKey()),
				doctors,
				survivors,
				resettables
		), false);
		return 1;
	}

	private static int setRole(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
		String rawRole = StringArgumentType.getString(ctx, "role").toLowerCase(Locale.ROOT);
		PlayerRole role = switch (rawRole) {
			case "doctor" -> PlayerRole.DOCTOR;
			case "survivor" -> PlayerRole.SURVIVOR;
			case "spectator" -> PlayerRole.SPECTATOR;
			default -> null;
		};
		if (role == null) {
			ctx.getSource().sendFailure(Component.translatable("hospital.cmd.role.invalid", rawRole));
			return 0;
		}
		MatchManager manager = HospitalMod.getMatchManager();
		manager.getRoleManager().setRole(target, role, manager.getState());
		ctx.getSource().sendSuccess(() -> Component.translatable(
				"hospital.cmd.role.set",
				target.getDisplayName(),
				Component.translatable(role.getTranslationKey())
		), true);
		return 1;
	}

	private static int giveLinker(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ItemStack linker = new ItemStack(ModItems.ADMIN_LINKER);
		if (!player.getInventory().add(linker)) {
			player.drop(linker, false);
		}
		ctx.getSource().sendSuccess(() -> Component.translatable("hospital.cmd.link.given"), false);
		return 1;
	}

	private static int openWindowConfig(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ServerPlayNetworking.send(player,
				new HospitalPayloads.SyncWindowConfigPayload(HospitalMod.getConfig().snapshotWindowSettings()));
		ServerPlayNetworking.send(player, new HospitalPayloads.OpenWindowConfigScreenPayload());
		return 1;
	}

	private static int openPalletConfig(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ServerPlayNetworking.send(player,
				new HospitalPayloads.SyncPalletConfigPayload(HospitalMod.getConfig().snapshotPalletSettings()));
		ServerPlayNetworking.send(player, new HospitalPayloads.OpenPalletConfigScreenPayload());
		return 1;
	}

	private static int openCombatConfig(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ServerPlayNetworking.send(player,
				new HospitalPayloads.SyncCombatConfigPayload(HospitalMod.getConfig().snapshotCombatSettings()));
		ServerPlayNetworking.send(player, new HospitalPayloads.OpenCombatConfigScreenPayload());
		return 1;
	}

	private static int openDoctorConfig(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ServerPlayNetworking.send(player,
				new HospitalPayloads.SyncDoctorConfigPayload(HospitalMod.getConfig().snapshotDoctorSettings()));
		ServerPlayNetworking.send(player, new HospitalPayloads.OpenDoctorConfigScreenPayload());
		return 1;
	}

	private static int giveScalpel(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ItemStack scalpel = new ItemStack(ModItems.SCALPEL);
		if (!player.getInventory().add(scalpel)) {
			player.drop(scalpel, false);
		}
		ctx.getSource().sendSuccess(() -> Component.translatable("hospital.cmd.scalpel.given"), false);
		return 1;
	}

	private static int setHealth(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
		String raw = StringArgumentType.getString(ctx, "state").toLowerCase(Locale.ROOT);
		SurvivorHealthState state = switch (raw) {
			case "healthy" -> SurvivorHealthState.HEALTHY;
			case "injured" -> SurvivorHealthState.INJURED;
			default -> null;
		};
		if (state == null) {
			ctx.getSource().sendFailure(Component.translatable("hospital.cmd.health.invalid", raw));
			return 0;
		}
		PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(target.getUUID());
		data.setHealthState(state);
		if (state == SurvivorHealthState.HEALTHY) {
			data.setHealProgressTicks(0);
		}
		CombatManager.syncHealthState(ctx.getSource().getServer(), target);
		ctx.getSource().sendSuccess(() -> Component.translatable(
				"hospital.cmd.health.set",
				target.getDisplayName(),
				Component.translatable(state.getTranslationKey())
		), true);
		return 1;
	}

	private static int getWindowConfig(CommandContext<CommandSourceStack> ctx) {
		HospitalConfig cfg = HospitalMod.getConfig();
		ctx.getSource().sendSuccess(() -> Component.translatable(
				"hospital.cmd.config.window_dump",
				String.format(Locale.ROOT, "%.2f", cfg.survivorFastVaultSeconds),
				String.format(Locale.ROOT, "%.2f", cfg.survivorMediumVaultSeconds),
				String.format(Locale.ROOT, "%.2f", cfg.survivorSlowVaultSeconds),
				String.format(Locale.ROOT, "%.2f", cfg.doctorVaultSeconds),
				String.format(Locale.ROOT, "%.2f", cfg.windowVaultReachBlocks),
				String.format(Locale.ROOT, "%.0f", cfg.windowLoudNoiseRadiusBlocks),
				cfg.windowVaultLockThreshold,
				String.format(Locale.ROOT, "%.0f", cfg.windowVaultLockSeconds)
		), false);
		return 1;
	}

	private static int setWindowConfig(CommandContext<CommandSourceStack> ctx) {
		String param = StringArgumentType.getString(ctx, "param").toLowerCase(Locale.ROOT);
		String rawValue = StringArgumentType.getString(ctx, "value");
		HospitalConfig cfg = HospitalMod.getConfig();
		boolean updatedWindow = cfg.setWindowParamByName(param, rawValue);
		boolean updatedPallet = !updatedWindow && cfg.setPalletParamByName(param, rawValue);
		boolean updatedCombat = !updatedWindow && !updatedPallet && cfg.setCombatParamByName(param, rawValue);
		boolean updatedDoctor = !updatedWindow && !updatedPallet && !updatedCombat && cfg.setDoctorParamByName(param, rawValue);
		boolean updatedEscape = !updatedWindow && !updatedPallet && !updatedCombat && !updatedDoctor && cfg.setEscapeParamByName(param, rawValue);
		if (!updatedWindow && !updatedPallet && !updatedCombat && !updatedDoctor && !updatedEscape) {
			ctx.getSource().sendFailure(Component.translatable("hospital.cmd.config.set_invalid", param, rawValue));
			return 0;
		}
		cfg.save(cfg.getSourcePath());
		if (updatedWindow) {
			HospitalMod.broadcastWindowConfig(ctx.getSource().getServer());
		} else if (updatedPallet) {
			HospitalMod.broadcastPalletConfig(ctx.getSource().getServer());
		} else if (updatedCombat) {
			HospitalMod.broadcastCombatConfig(ctx.getSource().getServer());
		} else if (updatedDoctor) {
			HospitalMod.broadcastDoctorConfig(ctx.getSource().getServer());
		} else {
			HospitalMod.broadcastEscapeConfig(ctx.getSource().getServer());
			if ("lobby_max_survivors".equals(param)) {
				HospitalMod.getMatchManager().syncLobbyStateToAll(ctx.getSource().getServer());
			}
		}
		ctx.getSource().sendSuccess(() -> Component.translatable("hospital.cmd.config.set_ok", param, rawValue), true);
		return 1;
	}

	private static int reloadConfig(CommandContext<CommandSourceStack> ctx) {
		HospitalMod.reloadConfig();
		HospitalMod.broadcastWindowConfig(ctx.getSource().getServer());
		HospitalMod.broadcastPalletConfig(ctx.getSource().getServer());
		HospitalMod.broadcastCombatConfig(ctx.getSource().getServer());
		HospitalMod.broadcastDoctorConfig(ctx.getSource().getServer());
		HospitalMod.broadcastEscapeConfig(ctx.getSource().getServer());
		ctx.getSource().sendSuccess(() -> Component.translatable("hospital.cmd.config.reloaded"), true);
		return 1;
	}

	private static int openEscapeConfig(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ServerPlayNetworking.send(player,
				new HospitalPayloads.SyncEscapeConfigPayload(HospitalMod.getConfig().snapshotEscapeSettings()));
		ServerPlayNetworking.send(player, new HospitalPayloads.OpenEscapeConfigScreenPayload());
		return 1;
	}

	private static int giveObjectiveItem(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		return giveObjectiveItemInternal(ctx, "");
	}

	private static int giveObjectiveItemWithRoom(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		return giveObjectiveItemInternal(ctx, StringArgumentType.getString(ctx, "room_id"));
	}

	private static int giveObjectiveItemInternal(CommandContext<CommandSourceStack> ctx, String roomId) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		String raw = StringArgumentType.getString(ctx, "item_id");
		ObjectiveItemType type = ObjectiveItemType.fromId(raw);
		if (type == null) {
			ctx.getSource().sendFailure(Component.translatable("hospital.cmd.give.invalid", raw));
			return 0;
		}
		ObjectiveItemInstance inst;
		if (type == ObjectiveItemType.KEY_ROOM) {
			RoomDefinition r = HospitalMod.getMatchManager().getRoomCatalog().getRoom(roomId);
			String label = r != null ? r.displayNameKey() : (roomId.isEmpty() ? "f1_13_director" : roomId);
			String id = r != null ? r.roomId() : (roomId.isEmpty() ? "f1_13_director" : roomId);
			inst = ObjectiveItemInstance.createRoomKey(id, label);
		} else if (type == ObjectiveItemType.MEDKIT) {
			int maxCharges = HospitalMod.getConfig().medkitMaxCharges;
			inst = ObjectiveItemInstance.createWithCharges(type, maxCharges, maxCharges);
		} else {
			inst = ObjectiveItemInstance.create(type);
		}
		if (!SurvivorInventoryManager.tryAddItem(player, inst)) {
			SurvivorInventoryManager.spawnGroundItem(ctx.getSource().getServer(), player.serverLevel(), inst,
					player.getX(), Math.floor(player.getY()), player.getZ());
		}
		ctx.getSource().sendSuccess(() -> Component.translatable("hospital.cmd.give.ok", type.getId()), false);
		return 1;
	}

	private static int setSeed(CommandContext<CommandSourceStack> ctx) {
		long val = LongArgumentType.getLong(ctx, "value");
		HospitalMod.getConfig().escapeSeedOverride = val;
		HospitalMod.getConfig().save(HospitalMod.getConfig().getSourcePath());
		ctx.getSource().sendSuccess(() -> Component.translatable("hospital.cmd.seed.set", val), true);
		return 1;
	}

	private static int reroll(CommandContext<CommandSourceStack> ctx) {
		HospitalMod.getMatchManager().rerollObjectives(ctx.getSource().getServer());
		ctx.getSource().sendSuccess(() -> Component.translatable("hospital.cmd.reroll.ok",
				HospitalMod.getMatchManager().getCurrentSeed()), true);
		return 1;
	}

	private static int escapeStatus(CommandContext<CommandSourceStack> ctx) {
		var h = HelicopterManager.getStateMachine();
		var e = ElevatorManager.getStateMachine();
		var s = SewerManager.getStateMachine();
		ctx.getSource().sendSuccess(() -> Component.literal(
				String.format(Locale.ROOT,
						"Seed=%d | GroundItems=%d | Doors=%d | Heli=%s(B:%s W:%s F:%d/%d) | Power=%s(T1:%s T2:%s) ElevW=%s/%s ElevE=%s/%s | Sewer(B:%s Bar:%s H:%s)",
						HospitalMod.getMatchManager().getCurrentSeed(),
						SurvivorInventoryManager.countGroundItems(),
						LockedDoorManager.getDoorCount(),
						h.getPhase().name(), h.isBladeInstalled(), h.isWindshieldInstalled(), h.getFuelInstalled(), h.getFuelRequired(),
						e.isPowerRestored(), e.isFuseInserted(), e.isBoardInserted(),
						e.unit(Side.WEST).isUnlocked(), e.unit(Side.WEST).getPhase().name(),
						e.unit(Side.EAST).isUnlocked(), e.unit(Side.EAST).getPhase().name(),
						s.isBoardsCleared(), s.isBarCleared(), s.isHatchCleared())
		), false);
		return 1;
	}

	private static int unlockAll(CommandContext<CommandSourceStack> ctx) {
		var server = ctx.getSource().getServer();
		LockedDoorManager.unlockAll();
		ElevatorManager.forceUnlockAll(server);
		SewerManager.forceUnlockAll(server);
		HelicopterManager.forceComplete(server);
		ctx.getSource().sendSuccess(() -> Component.translatable("hospital.cmd.unlock_all.ok"), true);
		return 1;
	}

	private static int verifyMap(CommandContext<CommandSourceStack> ctx) {
		String report = HospitalMod.getMatchManager().verifyMap(ctx.getSource().getServer());
		ctx.getSource().sendSuccess(() -> Component.literal(report), false);
		return 1;
	}

	private static int runSoloEscape(CommandContext<CommandSourceStack> ctx, String mode) {
		String result = com.hospital.escape.solo.SoloEscapeManager.forceCommand(ctx.getSource().getServer(), mode);
		ctx.getSource().sendSuccess(() -> Component.translatable("hospital.cmd.solo_escape.ok", result), true);
		return 1;
	}
}
