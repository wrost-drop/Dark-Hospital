package com.hospital.anim;

/**
 * Pure headless animation state resolver for the Medevac Helicopter.
 * Priority: takeoff (FLYING) > engine_start (COUNTDOWN) > shake_eject >
 *           scream_disabled > ready (READY/BOARDING) > idle_incomplete.
 */
public final class HelicopterAnimResolver {
	private HelicopterAnimResolver() {
	}

	public static String resolveHelicopterClip(String phase, boolean ejectShaking, int screamBlockTicks) {
		if ("FLYING".equals(phase)) {
			return HospitalAnimClips.HELI_TAKEOFF;
		}
		if ("COUNTDOWN".equals(phase)) {
			return HospitalAnimClips.HELI_ENGINE_START;
		}
		if (ejectShaking) {
			return HospitalAnimClips.HELI_SHAKE_EJECT;
		}
		if (screamBlockTicks > 0) {
			return HospitalAnimClips.HELI_SCREAM_DISABLED;
		}
		if ("READY".equals(phase) || "BOARDING".equals(phase)) {
			return HospitalAnimClips.HELI_READY;
		}
		return HospitalAnimClips.HELI_IDLE_INCOMPLETE;
	}
}
