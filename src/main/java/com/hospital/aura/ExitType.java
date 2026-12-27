package com.hospital.aura;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public enum ExitType implements StringRepresentable {
	ELEVATOR_WEST("elevator_west", "hospital.exit.elevator_west"),
	ELEVATOR_EAST("elevator_east", "hospital.exit.elevator_east"),
	HELICOPTER("helicopter", "hospital.exit.helicopter"),
	SEWER("sewer", "hospital.exit.sewer");

	private final String id;
	private final String translationKey;

	ExitType(String id, String translationKey) {
		this.id = id;
		this.translationKey = translationKey;
	}

	@Override
	public String getSerializedName() {
		return this.id;
	}

	public String getTranslationKey() {
		return this.translationKey;
	}

	public ExitType next() {
		ExitType[] vals = values();
		return vals[(this.ordinal() + 1) % vals.length];
	}

	public static ExitType fromName(String raw) {
		if (raw == null) {
			return ELEVATOR_WEST;
		}
		String lower = raw.toLowerCase(Locale.ROOT);
		for (ExitType t : values()) {
			if (t.id.equals(lower) || t.name().equalsIgnoreCase(raw)) {
				return t;
			}
		}
		return ELEVATOR_WEST;
	}
}
