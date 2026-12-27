package com.hospital.core;

import com.hospital.config.HospitalConfig;

public final class FloorDetector {
	private FloorDetector() {
	}

	/**
	 * Resolves a player's logical floor band from their feet Y coordinate.
	 * Sewer (Y < 0) is combined with Basement (B1).
	 * Exact stair midpoints resolve upward to the upper floor per Wailing Scream spec.
	 */
	public static FloorLevel resolveFloor(double playerY, HospitalConfig config) {
		if (playerY >= config.floor2ToRoofMidpointY) {
			return FloorLevel.ROOF;
		}
		if (playerY >= config.floor1ToFloor2MidpointY) {
			return FloorLevel.FLOOR_2;
		}
		if (playerY >= config.basementToFloor1MidpointY) {
			return FloorLevel.FLOOR_1;
		}
		return FloorLevel.BASEMENT_AND_SEWER;
	}

	/**
	 * Resolves the grouped vertical zone for Doctor's Wailing Scream.
	 * LOWER_ZONE = Sewer + B1 + F1 (Y < 14.5), UPPER_ZONE = F2 + Roof (Y >= 14.5).
	 */
	public static ScreamZone resolveScreamZone(double playerY, HospitalConfig config) {
		return playerY >= config.floor1ToFloor2MidpointY ? ScreamZone.UPPER_ZONE : ScreamZone.LOWER_ZONE;
	}
}
