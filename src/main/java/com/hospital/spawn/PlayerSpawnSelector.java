package com.hospital.spawn;

import com.hospital.core.FloorLevel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Pure headless role assignment, opposite-floor spawn selection, greedy max-min Survivor spread,
 * and match outcome evaluation. Zero Minecraft runtime dependencies (100% unit-testable).
 */
public final class PlayerSpawnSelector {
	public static final int MIN_SURVIVORS = 2;
	public static final int MAX_SURVIVORS = 6;

	public static final String OUTCOME_DOCTOR_WIN = "DOCTOR_WIN";
	public static final String OUTCOME_DRAW = "DRAW";
	public static final String OUTCOME_SURVIVORS_WIN = "SURVIVORS_WIN";

	// Fallback coordinates derived from FILES/BLOCKOUT_MARKERS.csv
	public static final SpawnPoint DEFAULT_LOBBY_SPAWN =
			new SpawnPoint(-152.5, 10.0, 45.5, 180.0f, FloorLevel.FLOOR_1);

	// Verified open-hallway fallback coordinates from RoomCatalog.java (10 per floor)
	public static final List<SpawnPoint> FALLBACK_F1_SPAWNS = List.of(
			new SpawnPoint(-170.5, 10.0, -13.5, 90.0f, FloorLevel.FLOOR_1),  // f1_c18
			new SpawnPoint(-154.5, 10.0, -14.5, 0.0f, FloorLevel.FLOOR_1),   // f1_c19
			new SpawnPoint(-134.5, 10.0, -13.5, 270.0f, FloorLevel.FLOOR_1), // f1_c13
			new SpawnPoint(-121.5, 10.0, 7.5, 270.0f, FloorLevel.FLOOR_1),   // f1_c15
			new SpawnPoint(-124.5, 10.0, 18.5, 270.0f, FloorLevel.FLOOR_1),  // f1_c12
			new SpawnPoint(-137.5, 10.0, 26.5, 180.0f, FloorLevel.FLOOR_1),  // f1_c16
			new SpawnPoint(-155.5, 10.0, 27.5, 180.0f, FloorLevel.FLOOR_1),  // f1_c22
			new SpawnPoint(-163.5, 10.0, 13.5, 90.0f, FloorLevel.FLOOR_1),   // f1_c06
			new SpawnPoint(-154.5, 10.0, 14.5, 0.0f, FloorLevel.FLOOR_1),    // f1_c02
			new SpawnPoint(-168.5, 10.0, -5.5, 90.0f, FloorLevel.FLOOR_1)    // f1_c09
	);

	public static final List<SpawnPoint> FALLBACK_F2_SPAWNS = List.of(
			new SpawnPoint(-171.5, 19.0, -13.5, 90.0f, FloorLevel.FLOOR_2),  // f2_c18
			new SpawnPoint(-153.5, 19.0, -14.5, 0.0f, FloorLevel.FLOOR_2),   // f2_c17
			new SpawnPoint(-134.5, 19.0, -11.5, 270.0f, FloorLevel.FLOOR_2), // f2_c10
			new SpawnPoint(-126.5, 19.0, 11.5, 270.0f, FloorLevel.FLOOR_2),  // f2_c11
			new SpawnPoint(-126.5, 19.0, 22.5, 270.0f, FloorLevel.FLOOR_2),  // f2_c14
			new SpawnPoint(-143.5, 19.0, 21.5, 180.0f, FloorLevel.FLOOR_2),  // f2_c20
			new SpawnPoint(-157.5, 19.0, 19.5, 180.0f, FloorLevel.FLOOR_2),  // f2_c06
			new SpawnPoint(-171.5, 19.0, 5.5, 90.0f, FloorLevel.FLOOR_2),    // f2_c16
			new SpawnPoint(-152.5, 19.0, 12.5, 0.0f, FloorLevel.FLOOR_2),    // f2_c03
			new SpawnPoint(-134.5, 19.0, 3.5, 270.0f, FloorLevel.FLOOR_2)    // f2_c09
	);

	private PlayerSpawnSelector() {
	}

	public record SpawnPoint(double x, double y, double z, float yaw, FloorLevel floor) {
		public double distSqXZ(SpawnPoint other) {
			double dx = this.x - other.x;
			double dz = this.z - other.z;
			return dx * dx + dz * dz;
		}
	}

	public record MatchAssignment(UUID doctorId, List<UUID> survivorIds, List<UUID> spectatorIds) {
	}

	public record MatchSpawnAllocation(SpawnPoint doctorSpawn, List<SpawnPoint> survivorSpawns) {
	}

	public static int clampMaxSurvivors(int value) {
		return Math.max(MIN_SURVIVORS, Math.min(MAX_SURVIVORS, value));
	}

	/**
	 * Assigns 1 Doctor (forced if online, otherwise random excluding lastDoctorId when >= 2 players),
	 * up to maxSurvivors (2..6) Survivors, and places any remaining players in SPECTATOR.
	 */
	public static MatchAssignment assignRoles(
			List<UUID> onlineIds,
			UUID forcedDoctorId,
			UUID lastDoctorId,
			int maxSurvivors,
			Random rng
	) {
		if (onlineIds == null || onlineIds.isEmpty()) {
			return new MatchAssignment(null, List.of(), List.of());
		}
		Random safeRng = rng == null ? new Random() : rng;
		int cappedSurvivors = clampMaxSurvivors(maxSurvivors);

		UUID doctorId = null;
		if (forcedDoctorId != null && onlineIds.contains(forcedDoctorId)) {
			doctorId = forcedDoctorId;
		} else {
			List<UUID> candidates = new ArrayList<>();
			for (UUID id : onlineIds) {
				if (onlineIds.size() < 2 || !id.equals(lastDoctorId)) {
					candidates.add(id);
				}
			}
			if (candidates.isEmpty()) {
				candidates.addAll(onlineIds);
			}
			doctorId = candidates.get(safeRng.nextInt(candidates.size()));
		}

		List<UUID> remaining = new ArrayList<>(onlineIds.size());
		for (UUID id : onlineIds) {
			if (!id.equals(doctorId)) {
				remaining.add(id);
			}
		}
		Collections.shuffle(remaining, safeRng);

		int survCount = Math.min(remaining.size(), cappedSurvivors);
		List<UUID> survivorIds = new ArrayList<>(remaining.subList(0, survCount));
		List<UUID> spectatorIds = survCount < remaining.size()
				? new ArrayList<>(remaining.subList(survCount, remaining.size()))
				: List.of();

		return new MatchAssignment(doctorId, survivorIds, spectatorIds);
	}

	/**
	 * Guarantees Doctor and Survivors spawn on opposite floors (F1 vs F2),
	 * and spreads Survivors maximally apart using greedy farthest-point (max-min XZ distance) selection.
	 */
	public static MatchSpawnAllocation chooseOppositeFloorSpawns(
			List<SpawnPoint> f1Points,
			List<SpawnPoint> f2Points,
			int survivorCount,
			Random rng
	) {
		Random safeRng = rng == null ? new Random() : rng;
		List<SpawnPoint> poolF1 = (f1Points == null || f1Points.isEmpty()) ? FALLBACK_F1_SPAWNS : f1Points;
		List<SpawnPoint> poolF2 = (f2Points == null || f2Points.isEmpty()) ? FALLBACK_F2_SPAWNS : f2Points;

		boolean doctorOnF1 = safeRng.nextBoolean();
		List<SpawnPoint> doctorPool = doctorOnF1 ? poolF1 : poolF2;
		List<SpawnPoint> survivorPool = doctorOnF1 ? poolF2 : poolF1;

		SpawnPoint doctorSpawn = doctorPool.get(safeRng.nextInt(doctorPool.size()));
		if (survivorCount <= 0) {
			return new MatchSpawnAllocation(doctorSpawn, List.of());
		}

		List<SpawnPoint> chosen = selectSpreadPoints(survivorPool, survivorCount, safeRng);
		return new MatchSpawnAllocation(doctorSpawn, chosen);
	}

	/**
	 * Greedy farthest-point ordering on XZ plane starting from a random seed point.
	 * Cycles cleanly only when requested count exceeds pool size.
	 */
	public static List<SpawnPoint> selectSpreadPoints(List<SpawnPoint> pool, int count, Random rng) {
		if (pool == null || pool.isEmpty() || count <= 0) {
			return List.of();
		}
		Random safeRng = rng == null ? new Random() : rng;
		List<SpawnPoint> available = new ArrayList<>(pool);
		List<SpawnPoint> result = new ArrayList<>(count);

		int seedIdx = safeRng.nextInt(available.size());
		result.add(available.remove(seedIdx));

		while (result.size() < count) {
			if (available.isEmpty()) {
				available.addAll(pool);
			}
			int bestIdx = 0;
			double bestMinDistSq = -1.0;
			for (int i = 0; i < available.size(); i++) {
				SpawnPoint cand = available.get(i);
				double minDistSq = Double.MAX_VALUE;
				for (SpawnPoint picked : result) {
					double d2 = cand.distSqXZ(picked);
					if (d2 < minDistSq) {
						minDistSq = d2;
					}
				}
				if (minDistSq > bestMinDistSq) {
					bestMinDistSq = minDistSq;
					bestIdx = i;
				}
			}
			result.add(available.remove(bestIdx));
		}
		return result;
	}

	/**
	 * User-confirmed match outcome formula:
	 * < 50% escaped -> DOCTOR_WIN
	 * = 50% escaped -> DRAW
	 * > 50% escaped -> SURVIVORS_WIN
	 */
	public static String computeMatchOutcome(int escaped, int totalSurvivors) {
		if (totalSurvivors <= 0) {
			return OUTCOME_DRAW;
		}
		int lhs = Math.max(0, escaped) * 2;
		if (lhs < totalSurvivors) {
			return OUTCOME_DOCTOR_WIN;
		}
		if (lhs == totalSurvivors) {
			return OUTCOME_DRAW;
		}
		return OUTCOME_SURVIVORS_WIN;
	}
}
