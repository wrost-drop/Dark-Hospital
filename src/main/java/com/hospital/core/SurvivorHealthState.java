package com.hospital.core;

public enum SurvivorHealthState {
	HEALTHY("hospital.health.healthy"),
	INJURED("hospital.health.injured"),
	ON_CHAIR("hospital.health.on_chair"),
	ESCAPED("hospital.health.escaped"),
	DEAD("hospital.health.dead");

	private final String translationKey;

	SurvivorHealthState(String translationKey) {
		this.translationKey = translationKey;
	}

	public String getTranslationKey() {
		return this.translationKey;
	}
}
