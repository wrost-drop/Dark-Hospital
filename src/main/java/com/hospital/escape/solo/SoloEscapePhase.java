package com.hospital.escape.solo;

public enum SoloEscapePhase {
	DORMANT,
	OPEN,
	CLOSED_BY_DOCTOR,
	ESCAPED;

	public static SoloEscapePhase fromName(String name) {
		if (name == null || name.isEmpty()) {
			return DORMANT;
		}
		try {
			return valueOf(name);
		} catch (IllegalArgumentException e) {
			return DORMANT;
		}
	}
}
