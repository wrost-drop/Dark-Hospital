package com.hospital.combat;

import java.util.List;
import java.util.UUID;

/**
 * Pure, server-independent hit detection for the Doctor's Scalpel lunge attack.
 * Guarantees that when 2+ eligible Survivors overlap the forward lunge volume,
 * strictly the single closest Survivor is hit (deterministic UUID tie-break).
 */
public final class AttackHitDetector {
	public static final double DEFAULT_FORWARD_REACH = 2.15;
	public static final double DEFAULT_HALF_WIDTH = 0.85;
	public static final double DEFAULT_VERTICAL_TOLERANCE = 1.80;
	public static final double BACK_GRACE = -0.25;

	private AttackHitDetector() {
	}

	public record TargetCandidate(
			UUID id,
			double x,
			double y,
			double z,
			boolean eligible,
			boolean lineOfSightClear
	) {
	}

	public static boolean canStartAttack(
			DoctorAttackState state,
			boolean palletLocked,
			boolean vaulting,
			boolean inVent
	) {
		return state == DoctorAttackState.IDLE && !palletLocked && !vaulting && !inVent;
	}

	public static TargetCandidate findClosestTarget(
			double docX,
			double docY,
			double docZ,
			double lookX,
			double lookZ,
			double forwardReach,
			double halfWidth,
			List<TargetCandidate> candidates
	) {
		if (candidates == null || candidates.isEmpty()) {
			return null;
		}
		double len = Math.hypot(lookX, lookZ);
		double fx = len > 1e-6 ? lookX / len : 0.0;
		double fz = len > 1e-6 ? lookZ / len : 1.0;
		double rx = -fz;
		double rz = fx;

		TargetCandidate best = null;
		double bestDistSq = Double.MAX_VALUE;

		for (TargetCandidate c : candidates) {
			if (c == null || !c.eligible() || !c.lineOfSightClear()) {
				continue;
			}
			double dy = Math.abs(c.y() - docY);
			if (dy > DEFAULT_VERTICAL_TOLERANCE) {
				continue;
			}
			double dx = c.x() - docX;
			double dz = c.z() - docZ;
			double forward = dx * fx + dz * fz;
			double right = Math.abs(dx * rx + dz * rz);
			if (forward < BACK_GRACE || forward > forwardReach || right > halfWidth) {
				continue;
			}
			double distSq = dx * dx + dz * dz + (c.y() - docY) * (c.y() - docY) * 0.25;
			if (best == null || distSq < bestDistSq - 1e-9
					|| (Math.abs(distSq - bestDistSq) <= 1e-9 && c.id().compareTo(best.id()) < 0)) {
				best = c;
				bestDistSq = distSq;
			}
		}
		return best;
	}
}
