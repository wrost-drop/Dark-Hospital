package com.hospital.escape.solo;

public enum SoloEscapeType {
	NONE,
	BROKEN_WINDOW,
	HATCH;

	public static SoloEscapeType fromName(String name) {
		if (name == null || name.isEmpty()) {
			return NONE;
		}
		try {
			return valueOf(name);
		} catch (IllegalArgumentException e) {
			return NONE;
		}
	}
}
