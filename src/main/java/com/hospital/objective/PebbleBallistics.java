package com.hospital.objective;

/**
 * Pure-Java projectile ballistics and swept segment-vs-AABB intersection for thrown Pebbles.
 * Zero Minecraft dependencies so all arc, gravity, drag, and hit-detection math is unit-testable headless.
 */
public final class PebbleBallistics {
	public static final double GRAVITY = 0.045;
	public static final double DRAG = 0.99;
	public static final double UPWARD_ARC_BOOST = 0.12;
	public static final int MAX_LIFE_TICKS = 60;
	public static final double DOCTOR_HIT_MARGIN = 0.18;

	private PebbleBallistics() {
	}

	public record State(
			double x,
			double y,
			double z,
			double vx,
			double vy,
			double vz,
			int ageTicks
	) {
	}

	public static State initialState(
			double x, double y, double z,
			double lookX, double lookY, double lookZ,
			double throwSpeed
	) {
		double len = Math.sqrt(lookX * lookX + lookY * lookY + lookZ * lookZ);
		double dx = len > 1e-6 ? lookX / len : 0.0;
		double dy = len > 1e-6 ? lookY / len : 0.0;
		double dz = len > 1e-6 ? lookZ / len : 1.0;
		double speed = Math.max(0.1, throwSpeed);
		return new State(
				x, y, z,
				dx * speed,
				dy * speed + UPWARD_ARC_BOOST,
				dz * speed,
				0
		);
	}

	public static State step(State s) {
		double nx = s.x + s.vx;
		double ny = s.y + s.vy;
		double nz = s.z + s.vz;
		double nvx = s.vx * DRAG;
		double nvy = (s.vy - GRAVITY) * DRAG;
		double nvz = s.vz * DRAG;
		return new State(nx, ny, nz, nvx, nvy, nvz, s.ageTicks + 1);
	}

	/**
	 * Exact swept 3D line-segment vs AABB slab intersection test (t in [0, 1]).
	 * Returns intersection parameter t in [0, 1], or -1.0 if no intersection.
	 */
	public static double segmentHitFraction(
			double x0, double y0, double z0,
			double x1, double y1, double z1,
			double minX, double minY, double minZ,
			double maxX, double maxY, double maxZ
	) {
		double tMin = 0.0;
		double tMax = 1.0;

		double dx = x1 - x0;
		if (Math.abs(dx) < 1e-9) {
			if (x0 < minX || x0 > maxX) return -1.0;
		} else {
			double inv = 1.0 / dx;
			double t1 = (minX - x0) * inv;
			double t2 = (maxX - x0) * inv;
			if (t1 > t2) { double tmp = t1; t1 = t2; t2 = tmp; }
			tMin = Math.max(tMin, t1);
			tMax = Math.min(tMax, t2);
			if (tMin > tMax) return -1.0;
		}

		double dy = y1 - y0;
		if (Math.abs(dy) < 1e-9) {
			if (y0 < minY || y0 > maxY) return -1.0;
		} else {
			double inv = 1.0 / dy;
			double t1 = (minY - y0) * inv;
			double t2 = (maxY - y0) * inv;
			if (t1 > t2) { double tmp = t1; t1 = t2; t2 = tmp; }
			tMin = Math.max(tMin, t1);
			tMax = Math.min(tMax, t2);
			if (tMin > tMax) return -1.0;
		}

		double dz = z1 - z0;
		if (Math.abs(dz) < 1e-9) {
			if (z0 < minZ || z0 > maxZ) return -1.0;
		} else {
			double inv = 1.0 / dz;
			double t1 = (minZ - z0) * inv;
			double t2 = (maxZ - z0) * inv;
			if (t1 > t2) { double tmp = t1; t1 = t2; t2 = tmp; }
			tMin = Math.max(tMin, t1);
			tMax = Math.min(tMax, t2);
			if (tMin > tMax) return -1.0;
		}

		return (tMax >= 0.0 && tMin <= 1.0) ? Math.max(0.0, tMin) : -1.0;
	}

	public static boolean segmentIntersectsBox(
			double x0, double y0, double z0,
			double x1, double y1, double z1,
			double minX, double minY, double minZ,
			double maxX, double maxY, double maxZ
	) {
		return segmentHitFraction(x0, y0, z0, x1, y1, z1, minX, minY, minZ, maxX, maxY, maxZ) >= 0.0;
	}
}
