package com.hospital.chair;

import com.hospital.config.HospitalConfig;
import com.hospital.core.FloorDetector;
import com.hospital.core.FloorLevel;
import net.minecraft.core.BlockPos;

import java.util.List;

/**
 * Pure selection logic for assigning a captured Survivor to an Electric Chair:
 * 1) Strict nearest FREE chair on the exact same logical FloorLevel.
 * 2) Emergency fallback ONLY if zero FREE chairs remain on the same floor:
 *    minimal floor delta, then Euclidean squared distance (tie-break BlockPos.compareTo).
 */
public final class ChairSelector {
	private ChairSelector() {
	}

	public record ChairCandidate(BlockPos pos, ChairOccupancy occupancy) {
	}

	public static BlockPos selectChair(
			double victimX,
			double victimY,
			double victimZ,
			List<ChairCandidate> chairs,
			HospitalConfig config
	) {
		if (chairs == null || chairs.isEmpty()) {
			return null;
		}
		FloorLevel victimFloor = FloorDetector.resolveFloor(victimY, config);

		// Pass 1: exact same floor
		BlockPos bestSame = null;
		double bestSameDistSq = Double.MAX_VALUE;
		for (ChairCandidate c : chairs) {
			if (c == null || c.occupancy() != ChairOccupancy.FREE) {
				continue;
			}
			FloorLevel chairFloor = FloorDetector.resolveFloor(c.pos().getY() + 1.0, config);
			if (chairFloor != victimFloor) {
				continue;
			}
			double d2 = distSq(victimX, victimY, victimZ, c.pos());
			if (bestSame == null || d2 < bestSameDistSq - 1e-9
					|| (Math.abs(d2 - bestSameDistSq) <= 1e-9 && c.pos().compareTo(bestSame) < 0)) {
				bestSame = c.pos();
				bestSameDistSq = d2;
			}
		}
		if (bestSame != null) {
			return bestSame;
		}

		// Pass 2: emergency fallback to nearest FREE chair on closest floor
		BlockPos bestFallback = null;
		int bestFloorDelta = Integer.MAX_VALUE;
		double bestFallbackDistSq = Double.MAX_VALUE;
		for (ChairCandidate c : chairs) {
			if (c == null || c.occupancy() != ChairOccupancy.FREE) {
				continue;
			}
			FloorLevel chairFloor = FloorDetector.resolveFloor(c.pos().getY() + 1.0, config);
			int delta = Math.abs(chairFloor.ordinal() - victimFloor.ordinal());
			double d2 = distSq(victimX, victimY, victimZ, c.pos());
			if (bestFallback == null
					|| delta < bestFloorDelta
					|| (delta == bestFloorDelta && d2 < bestFallbackDistSq - 1e-9)
					|| (delta == bestFloorDelta && Math.abs(d2 - bestFallbackDistSq) <= 1e-9 && c.pos().compareTo(bestFallback) < 0)) {
				bestFallback = c.pos();
				bestFloorDelta = delta;
				bestFallbackDistSq = d2;
			}
		}
		return bestFallback;
	}

	private static double distSq(double x, double y, double z, BlockPos pos) {
		double dx = (pos.getX() + 0.5) - x;
		double dy = (pos.getY() + 0.5) - y;
		double dz = (pos.getZ() + 0.5) - z;
		return dx * dx + dy * dy + dz * dz;
	}
}
