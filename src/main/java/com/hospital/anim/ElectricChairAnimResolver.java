package com.hospital.anim;

import com.hospital.chair.ChairOccupancy;

/**
 * Pure headless animation state resolver for the 1x1x2 Electric Chair.
 * Priority: corpse_dissolve > corpse_idle > stage3_execute > skillcheck_fail_spark >
 *           locks_snap > stage2_active / stage1_active > idle_empty.
 */
public final class ElectricChairAnimResolver {
	private ElectricChairAnimResolver() {
	}

	public static String resolveChairClip(
			ChairOccupancy occupancy,
			int stage,
			int lockSnapTicks,
			int sparkTicks,
			boolean executing
	) {
		if (occupancy == null || occupancy == ChairOccupancy.FREE) {
			return HospitalAnimClips.CHAIR_IDLE_EMPTY;
		}
		if (occupancy == ChairOccupancy.DISSOLVING) {
			return HospitalAnimClips.CHAIR_CORPSE_DISSOLVE;
		}
		if (occupancy == ChairOccupancy.OCCUPIED_CORPSE) {
			return HospitalAnimClips.CHAIR_CORPSE_IDLE;
		}
		// OCCUPIED_ALIVE
		if (executing || stage >= 3) {
			return HospitalAnimClips.CHAIR_STAGE3_EXECUTE;
		}
		if (sparkTicks > 0) {
			return HospitalAnimClips.CHAIR_SKILLCHECK_FAIL_SPARK;
		}
		if (lockSnapTicks > 0) {
			return HospitalAnimClips.CHAIR_LOCKS_SNAP;
		}
		return stage == 2
				? HospitalAnimClips.CHAIR_STAGE2_ACTIVE
				: HospitalAnimClips.CHAIR_STAGE1_ACTIVE;
	}
}
