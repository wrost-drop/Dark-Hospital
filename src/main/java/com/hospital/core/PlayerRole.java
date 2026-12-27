package com.hospital.core;

import java.util.Locale;

public enum PlayerRole {
	SPECTATOR("hospital.role.spectator"),
	SURVIVOR("hospital.role.survivor"),
	DOCTOR("hospital.role.doctor");

	private final String translationKey;

	PlayerRole(String translationKey) {
		this.translationKey = translationKey;
	}

	public String getTranslationKey() {
		return this.translationKey;
	}

	public String getId() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	public static PlayerRole fromId(String id) {
		if (id == null) {
			return SPECTATOR;
		}
		return switch (id.toLowerCase(Locale.ROOT)) {
			case "doctor" -> DOCTOR;
			case "survivor" -> SURVIVOR;
			default -> SPECTATOR;
		};
	}
}
