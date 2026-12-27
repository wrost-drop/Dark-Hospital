package com.hospital.core;

/**
 * Grouped vertical zones for Doctor's Wailing Scream ability.
 * Distinct from per-floor FloorLevel used by Electric Chair selection.
 * - LOWER_ZONE: Sewer + Basement (B1) + Floor 1 (F1), Y < floor1ToFloor2MidpointY (14.5)
 * - UPPER_ZONE: Floor 2 (F2) + Roof (R), Y >= floor1ToFloor2MidpointY (14.5)
 */
public enum ScreamZone {
	LOWER_ZONE("hospital.scream_zone.lower"),
	UPPER_ZONE("hospital.scream_zone.upper");

	private final String translationKey;

	ScreamZone(String translationKey) {
		this.translationKey = translationKey;
	}

	public String getTranslationKey() {
		return this.translationKey;
	}
}
