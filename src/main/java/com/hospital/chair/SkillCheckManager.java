package com.hospital.chair;

import com.hospital.config.HospitalConfig;

import java.util.Random;

/**
 * Pure math helpers for Stage 2 Electric Chair linear skill checks.
 */
public final class SkillCheckManager {
	public static final int WARNING_TICKS = 10; // 0.5s warning chime
	public static final int SWEEP_TICKS = 22;   // 1.1s linear bar sweep
	public static final float ZONE_WIDTH = 0.16f;
	public static final float ZONE_MIN_START = 0.25f;
	public static final float ZONE_MAX_START = 0.72f;
	public static final float LATENCY_GRACE = 0.05f;

	private SkillCheckManager() {
	}

	public static int nextIntervalTicks(Random rng, HospitalConfig config) {
		double minSec = Math.min(config.chairSkillCheckIntervalMinSeconds, config.chairSkillCheckIntervalMaxSeconds);
		double maxSec = Math.max(config.chairSkillCheckIntervalMinSeconds, config.chairSkillCheckIntervalMaxSeconds);
		double chosen = minSec + rng.nextDouble() * (maxSec - minSec);
		return HospitalConfig.secondsToTicks(chosen);
	}

	public static int sweepTicks(HospitalConfig config) {
		return HospitalConfig.secondsToTicks(config.skillCheckSweepSeconds);
	}

	public static float zoneWidth(HospitalConfig config) {
		return (float) config.skillCheckZoneWidth;
	}

	public static float randomZoneStart(Random rng) {
		return randomZoneStart(rng, ZONE_WIDTH);
	}

	public static float randomZoneStart(Random rng, float zoneWidth) {
		float maxStart = Math.min(ZONE_MAX_START, Math.max(ZONE_MIN_START, 0.90f - zoneWidth));
		return ZONE_MIN_START + rng.nextFloat() * (maxStart - ZONE_MIN_START);
	}

	public static boolean isHitSuccess(float cursorProgress, float zoneStart, float zoneWidth, float grace) {
		float low = zoneStart - grace;
		float high = zoneStart + zoneWidth + grace;
		return cursorProgress >= low && cursorProgress <= high;
	}

	public static boolean isHitSuccess(float cursorProgress, float zoneStart, float zoneWidth, HospitalConfig config) {
		return isHitSuccess(cursorProgress, zoneStart, zoneWidth, (float) config.skillCheckLatencyGrace);
	}

	public static boolean isHitSuccess(float cursorProgress, float zoneStart, float zoneWidth) {
		return isHitSuccess(cursorProgress, zoneStart, zoneWidth, LATENCY_GRACE);
	}

	public static int applyFailPenalty(int currentTimerTicks, HospitalConfig config) {
		int penalty = HospitalConfig.secondsToTicks(config.chairSkillCheckFailPenaltySeconds);
		return Math.max(0, currentTimerTicks - penalty);
	}
}
