package com.hospital.sound;

import com.hospital.HospitalMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/**
 * Custom Hospital sound events mapped via assets/hospital/sounds.json.
 * Currently redirect to official Minecraft events so Phase 6 can drop in custom .ogg files
 * with zero code changes.
 */
public final class ModSounds {
	public static final SoundEvent HEARTBEAT = register("heartbeat");
	public static final SoundEvent DISCHARGE_CHARGE = register("discharge_charge");
	public static final SoundEvent DISCHARGE_RELEASE = register("discharge_release");
	public static final SoundEvent SCREAM_CHARGE = register("scream_charge");
	public static final SoundEvent SCREAM_RELEASE = register("scream_release");
	public static final SoundEvent SURVIVOR_SCREAM = register("survivor_scream");

	// Phase 5 Escape Gameplay sounds (aliased to vanilla events in sounds.json)
	public static final SoundEvent ITEM_PICKUP = register("item_pickup");
	public static final SoundEvent ITEM_DROP = register("item_drop");
	public static final SoundEvent DOOR_LOCKED_RATTLE = register("door_locked_rattle");
	public static final SoundEvent DOOR_UNLOCK = register("door_unlock");
	public static final SoundEvent POWER_RESTORED = register("power_restored");
	public static final SoundEvent ELEVATOR_UNLOCK = register("elevator_unlock");
	public static final SoundEvent ELEVATOR_MOVE_LOOP = register("elevator_move_loop");
	public static final SoundEvent ELEVATOR_DOOR = register("elevator_door");
	public static final SoundEvent HELI_INSTALL = register("heli_install");
	public static final SoundEvent HELI_ENGINE_START = register("heli_engine_start");
	public static final SoundEvent HELI_TAKEOFF = register("heli_takeoff");
	public static final SoundEvent HELI_EJECT_SHAKE = register("heli_eject_shake");
	public static final SoundEvent HELI_SCREAM_BLOCK = register("heli_scream_block");
	public static final SoundEvent SEWER_PRY_BOARDS = register("sewer_pry_boards");
	public static final SoundEvent SEWER_CUT_BAR = register("sewer_cut_bar");
	public static final SoundEvent SEWER_UNSCREW_HATCH = register("sewer_unscrew_hatch");
	public static final SoundEvent VENT_OPEN = register("vent_open");
	public static final SoundEvent VENT_CRAWL = register("vent_crawl");

	// Phase 6 Lobby & Match lifecycle sounds (aliased to vanilla events in sounds.json)
	public static final SoundEvent LOBBY_BUTTON_CLICK = register("lobby_button_click");
	public static final SoundEvent LOBBY_COUNTDOWN_TICK = register("lobby_countdown_tick");
	public static final SoundEvent MATCH_START_GO = register("match_start_go");
	public static final SoundEvent MATCH_END_FANFARE = register("match_end_fanfare");

	// Solo Escape (1v1 Endgame — aliased to vanilla events in sounds.json)
	public static final SoundEvent SOLO_ESCAPE_SPAWN = register("solo_escape_spawn");
	public static final SoundEvent HATCH_AMBIENT = register("hatch_ambient");
	public static final SoundEvent BROKEN_WINDOW_AMBIENT = register("broken_window_ambient");
	public static final SoundEvent HATCH_ESCAPE = register("hatch_escape");
	public static final SoundEvent HATCH_CLOSE = register("hatch_close");
	public static final SoundEvent WINDOW_ESCAPE = register("window_escape");
	public static final SoundEvent WINDOW_BOARD = register("window_board");

	private ModSounds() {
	}

	private static SoundEvent register(String path) {
		ResourceLocation id = HospitalMod.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void register() {
		HospitalMod.LOGGER.debug("Registered Hospital sound events.");
	}
}
