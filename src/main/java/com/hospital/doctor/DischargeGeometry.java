package com.hospital.doctor;

import java.util.List;
import java.util.UUID;

/**
 * Pure, server-independent geometry for Doctor's Discharge shockwave corridor:
 * - Default corridor: 5.0 blocks long x 1.4 blocks wide (halfWidth = 0.70)
 * - Passes through 1-2 block obstacles, WindowBlock, and PalletBlock
 * - Stopped ONLY by full-height solid walls (>= 3 solid opaque blocks from floor up)
 * - Picks strictly 1 closest eligible Survivor (deterministic UUID tie-break)
 */
public final class DischargeGeometry {
	public static final double STEP_SIZE = 0.25;
	public static final double VERTICAL_TOLERANCE = 1.65;
	public static final double BACK_GRACE = -0.25;

	private DischargeGeometry() {
	}

	@FunctionalInterface
	public interface ColumnObstructionCheck {
		boolean isFullWall(double worldX, double floorY, double worldZ);
	}

	public record TargetCandidate(
			UUID id,
			double x,
			double y,
			double z,
			boolean eligible,
			boolean unobstructed
	) {
	}

	/**
	 * Full wall = NOT a window/pallet AND solid opaque blocks at y=0, y=1, and y=2 above floor.
	 */
	public static boolean isFullWallColumn(boolean solidY0, boolean solidY1, boolean solidY2, boolean isWindowOrPallet) {
		return !isWindowOrPallet && solidY0 && solidY1 && solidY2;
	}

	/**
	 * Marches forward along the normalized direction vector (dirX, dirZ) in 0.25b steps.
	 * Returns the unobstructed range up to maxRange.
	 */
	public static double computeEffectiveRange(
			double originX,
			double floorY,
			double originZ,
			double dirX,
			double dirZ,
			double maxRange,
			ColumnObstructionCheck wallCheck
	) {
		if (maxRange <= 0.0) {
			return 0.0;
		}
		double len = Math.hypot(dirX, dirZ);
		double fx = len > 1e-6 ? dirX / len : 0.0;
		double fz = len > 1e-6 ? dirZ / len : 1.0;

		for (double d = STEP_SIZE; d <= maxRange + 1e-6; d += STEP_SIZE) {
			double sampleDist = Math.min(d, maxRange);
			double sx = originX + fx * sampleDist;
			double sz = originZ + fz * sampleDist;
			if (wallCheck.isFullWall(sx, floorY, sz)) {
				return Math.max(0.0, sampleDist - STEP_SIZE);
			}
		}
		return maxRange;
	}

	/**
	 * Selects strictly 1 closest eligible Survivor inside the Discharge corridor.
	 */
	public static TargetCandidate findClosestTarget(
			double originX,
			double originY,
			double originZ,
			double dirX,
			double dirZ,
			double effectiveRange,
			double halfWidth,
			List<TargetCandidate> candidates
	) {
		if (candidates == null || candidates.isEmpty() || effectiveRange <= 0.0) {
			return null;
		}
		double len = Math.hypot(dirX, dirZ);
		double fx = len > 1e-6 ? dirX / len : 0.0;
		double fz = len > 1e-6 ? dirZ / len : 1.0;
		double rx = -fz;
		double rz = fx;

		TargetCandidate best = null;
		double bestDistSq = Double.MAX_VALUE;

		for (TargetCandidate c : candidates) {
			if (c == null || !c.eligible() || !c.unobstructed()) {
				continue;
			}
			if (Math.abs(c.y() - originY) > VERTICAL_TOLERANCE) {
				continue;
			}
			double dx = c.x() - originX;
			double dz = c.z() - originZ;
			double forward = dx * fx + dz * fz;
			double right = Math.abs(dx * rx + dz * rz);
			if (forward < BACK_GRACE || forward > effectiveRange || right > halfWidth) {
				continue;
			}
			double distSq = dx * dx + dz * dz + (c.y() - originY) * (c.y() - originY) * 0.25;
			if (best == null
					|| distSq < bestDistSq - 1e-9
					|| (Math.abs(distSq - bestDistSq) <= 1e-9 && c.id().compareTo(best.id()) < 0)) {
				best = c;
				bestDistSq = distSq;
			}
		}
		return best;
	}
}
