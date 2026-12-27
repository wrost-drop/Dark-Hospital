package com.hospital.window;

import net.minecraft.core.Direction;

/**
 * Pure quadratic Bezier vault arc math for first-person crossing.
 */
public final class VaultTrajectory {
	public static final double MIN_START_PERP = 0.62;
	public static final double END_LANDING_PERP = 0.90;
	public static final double MAX_START_LATERAL = 0.55;
	public static final double SURVIVOR_APEX_HEIGHT = 0.55;
	public static final double DOCTOR_APEX_HEIGHT = 0.45;

	private VaultTrajectory() {
	}

	public record Point3(double x, double y, double z) {
	}

	public record Trajectory(
			double startX, double startY, double startZ,
			double apexX, double apexY, double apexZ,
			double endX, double endY, double endZ,
			double exitDirX, double exitDirZ
	) {
		public Point3 sample(double t) {
			double u = Math.max(0.0, Math.min(1.0, t));
			double inv = 1.0 - u;
			double a = inv * inv;
			double b = 2.0 * inv * u;
			double c = u * u;
			return new Point3(
					a * this.startX + b * this.apexX + c * this.endX,
					a * this.startY + b * this.apexY + c * this.endY,
					a * this.startZ + b * this.apexZ + c * this.endZ
			);
		}
	}

	public static Trajectory compute(
			double playerX,
			double playerY,
			double playerZ,
			int masterX,
			int masterY,
			int masterZ,
			Direction facing,
			double sideSign,
			boolean isDoctor
	) {
		VaultClassifier.Basis basis = VaultClassifier.computeBasis(masterX, masterY, masterZ, facing);
		double dx = playerX - basis.centerX();
		double dz = playerZ - basis.centerZ();

		double signedPerp = dx * basis.normalX() + dz * basis.normalZ();
		double startPerp = Math.max(MIN_START_PERP, Math.abs(signedPerp));
		double startPar = Math.max(-MAX_START_LATERAL, Math.min(MAX_START_LATERAL,
				dx * basis.tangentX() + dz * basis.tangentZ()));

		// Gently pull lateral position toward the center yellow cloth seam
		double crossPar = startPar * 0.40;

		double startX = basis.centerX() + basis.normalX() * (sideSign * startPerp) + basis.tangentX() * startPar;
		double startZ = basis.centerZ() + basis.normalZ() * (sideSign * startPerp) + basis.tangentZ() * startPar;
		double startY = Math.max(masterY, Math.min(masterY + 0.3, playerY));

		double apexX = basis.centerX() + basis.tangentX() * crossPar;
		double apexZ = basis.centerZ() + basis.tangentZ() * crossPar;
		double apexY = masterY + (isDoctor ? DOCTOR_APEX_HEIGHT : SURVIVOR_APEX_HEIGHT);

		double exitDirX = -sideSign * basis.normalX();
		double exitDirZ = -sideSign * basis.normalZ();

		double endX = basis.centerX() + exitDirX * END_LANDING_PERP + basis.tangentX() * crossPar;
		double endZ = basis.centerZ() + exitDirZ * END_LANDING_PERP + basis.tangentZ() * crossPar;
		double endY = masterY;

		return new Trajectory(startX, startY, startZ, apexX, apexY, apexZ, endX, endY, endZ, exitDirX, exitDirZ);
	}
}
