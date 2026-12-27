package com.hospital.core;

public enum FloorLevel {
	BASEMENT_AND_SEWER("hospital.floor.basement_and_sewer"),
	FLOOR_1("hospital.floor.floor_1"),
	FLOOR_2("hospital.floor.floor_2"),
	ROOF("hospital.floor.roof");

	private final String translationKey;

	FloorLevel(String translationKey) {
		this.translationKey = translationKey;
	}

	public String getTranslationKey() {
		return this.translationKey;
	}
}
