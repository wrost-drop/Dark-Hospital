package com.hospital.core;

public enum MatchState {
	LOBBY("hospital.state.lobby"),
	ACTIVE("hospital.state.active"),
	ENDING("hospital.state.ending"),
	RESETTING("hospital.state.resetting");

	private final String translationKey;

	MatchState(String translationKey) {
		this.translationKey = translationKey;
	}

	public String getTranslationKey() {
		return this.translationKey;
	}
}
