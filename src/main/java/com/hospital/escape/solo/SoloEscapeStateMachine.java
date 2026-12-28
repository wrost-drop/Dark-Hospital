package com.hospital.escape.solo;

import com.hospital.core.MatchState;

import java.util.Random;

/**
 * Pure, headless state machine for the mutually exclusive 1v1 solo escape mechanic
 * (Broken Window on Floor 1 vs Hatch in B1/SEWER).
 */
public final class SoloEscapeStateMachine {
	private SoloEscapePhase phase = SoloEscapePhase.DORMANT;
	private SoloEscapeType activeType = SoloEscapeType.NONE;
	private String activeSpotId = "";
	private boolean triggered = false;

	public SoloEscapePhase getPhase() {
		return this.phase;
	}

	public SoloEscapeType getActiveType() {
		return this.activeType;
	}

	public String getActiveSpotId() {
		return this.activeSpotId;
	}

	public boolean hasTriggered() {
		return this.triggered;
	}

	public boolean shouldTrigger(MatchState state, int totalSurvivors, int activeSurvivors, int onChairSurvivors) {
		return state == MatchState.ACTIVE
				&& !this.triggered
				&& totalSurvivors >= 2
				&& activeSurvivors == 1
				&& onChairSurvivors == 0;
	}

	/**
	 * Option A fallback: when ZONE_BASEMENT is locked and no explicit forced type is passed,
	 * strictly pick BROKEN_WINDOW (100% reachable). Once unlocked, roll 50/50.
	 */
	public SoloEscapeType selectRoute(boolean basementUnlocked, SoloEscapeType forcedType, Random rng) {
		if (forcedType == SoloEscapeType.BROKEN_WINDOW) {
			return SoloEscapeType.BROKEN_WINDOW;
		}
		if (forcedType == SoloEscapeType.HATCH) {
			return SoloEscapeType.HATCH;
		}
		if (!basementUnlocked) {
			return SoloEscapeType.BROKEN_WINDOW;
		}
		return (rng != null && rng.nextBoolean()) ? SoloEscapeType.HATCH : SoloEscapeType.BROKEN_WINDOW;
	}

	public boolean trigger(SoloEscapeType type, String spotId) {
		if (type == null || type == SoloEscapeType.NONE) {
			return false;
		}
		this.triggered = true;
		this.activeType = type;
		this.activeSpotId = spotId == null ? "" : spotId;
		this.phase = SoloEscapePhase.OPEN;
		return true;
	}

	public boolean escape() {
		if (this.phase != SoloEscapePhase.OPEN) {
			return false;
		}
		this.phase = SoloEscapePhase.ESCAPED;
		return true;
	}

	public boolean closeByDoctor() {
		if (this.phase != SoloEscapePhase.OPEN) {
			return false;
		}
		this.phase = SoloEscapePhase.CLOSED_BY_DOCTOR;
		return true;
	}

	public void reset() {
		this.phase = SoloEscapePhase.DORMANT;
		this.activeType = SoloEscapeType.NONE;
		this.activeSpotId = "";
		this.triggered = false;
	}

	/**
	 * Strictly silent outside radiusBlocks (default 10.0b); smooth positional falloff inside.
	 */
	public static float computeAmbientVolume(double distanceBlocks, double radiusBlocks) {
		if (radiusBlocks <= 0.0 || distanceBlocks < 0.0 || distanceBlocks > radiusBlocks) {
			return 0.0f;
		}
		double normalized = 1.0 - (distanceBlocks / radiusBlocks);
		return (float) Math.max(0.0, Math.min(1.0, Math.pow(normalized, 1.35)));
	}
}
