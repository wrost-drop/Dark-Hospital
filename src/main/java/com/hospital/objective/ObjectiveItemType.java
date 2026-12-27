package com.hospital.objective;

import java.util.Locale;

/**
 * All Phase 5 objective item types.
 * Zero Minecraft dependencies so spawn generator and state machines are 100% headless-testable.
 */
public enum ObjectiveItemType {
	KEY_BASEMENT("key_basement", Category.KEY, true, "item.hospital.key_basement"),
	KEY_ROOF("key_roof", Category.KEY, true, "item.hospital.key_roof"),
	KEY_ROOM("key_room", Category.KEY, true, "item.hospital.key_room"),
	KEYCARD_ELEVATOR_WEST("keycard_elevator_west", Category.KEYCARD, true, "item.hospital.keycard_elevator_west"),
	KEYCARD_ELEVATOR_EAST("keycard_elevator_east", Category.KEYCARD, true, "item.hospital.keycard_elevator_east"),
	FUSE("fuse", Category.PART, true, "item.hospital.fuse"),
	CIRCUIT_BOARD("circuit_board", Category.PART, true, "item.hospital.circuit_board"),
	ROTOR_BLADE("rotor_blade", Category.PART, true, "item.hospital.rotor_blade"),
	WINDSHIELD("windshield", Category.PART, true, "item.hospital.windshield"),
	DIESEL_FUEL("diesel_fuel", Category.FUEL, true, "item.hospital.diesel_fuel"),
	CROWBAR("crowbar", Category.TOOL, false, "item.hospital.crowbar"),
	WIRE_CUTTERS("wire_cutters", Category.TOOL, false, "item.hospital.wire_cutters"),
	SCREWDRIVER("screwdriver", Category.TOOL, false, "item.hospital.screwdriver"),
	MEDKIT("medkit", Category.SPECIAL, true, "item.hospital.medkit"),
	PEBBLE("pebble", Category.SPECIAL, true, "item.hospital.pebble");

	public enum Category {
		KEY, KEYCARD, PART, FUEL, TOOL, SPECIAL
	}

	private final String id;
	private final Category category;
	private final boolean consumedOnUse;
	private final String translationKey;

	ObjectiveItemType(String id, Category category, boolean consumedOnUse, String translationKey) {
		this.id = id;
		this.category = category;
		this.consumedOnUse = consumedOnUse;
		this.translationKey = translationKey;
	}

	public String getId() {
		return this.id;
	}

	public Category getCategory() {
		return this.category;
	}

	public boolean isConsumedOnUse() {
		return this.consumedOnUse;
	}

	public String getTranslationKey() {
		return this.translationKey;
	}

	public boolean isReusableTool() {
		return this.category == Category.TOOL;
	}

	public boolean isSpecial() {
		return this.category == Category.SPECIAL;
	}

	public int getDefaultMaxCharges() {
		return switch (this) {
			case MEDKIT -> 16;
			case PEBBLE -> 1;
			default -> 0;
		};
	}

	public static ObjectiveItemType fromId(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		String norm = raw.trim().toLowerCase(Locale.ROOT);
		for (ObjectiveItemType t : values()) {
			if (t.id.equals(norm) || t.name().toLowerCase(Locale.ROOT).equals(norm)) {
				return t;
			}
		}
		return null;
	}
}
