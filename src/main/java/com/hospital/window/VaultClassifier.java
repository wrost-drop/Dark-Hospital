package com.hospital.window;

import com.hospital.config.HospitalConfig;
import com.hospital.core.PlayerRole;
import net.minecraft.core.Direction;

/**
 * Pure deterministic DbD-style vault classifier (zero world mutation).
 * Evaluates reach, lateral opening bounds, sprint run-up, velocity angle,
 * and the right-isosceles _\|/_ 90-degree fast-vault approach cone.
 */
public final class VaultClassifier {
	public static final double MAX_LATERAL_OFFSET = 1.05;
	public static final double MAX_VERTICAL_DELTA = 0.75;
	public static final double MIN_SPEED_SQ = 1e-4;
	public static final double MIN_SIDE_EPSILON = 1e-4;

	private VaultClassifier() {
	}

	public record Basis(double normalX, double normalZ, double tangentX, double tangentZ, double centerX, double centerZ) {
	}

	public record VaultInput(
			double playerX,
			double playerY,
			double playerZ,
			int masterX,
			int masterY,
			int masterZ,
			Direction facing,
			PlayerRole role,
			boolean ctrlHeld,
			double velX,
			double velZ,
			int sprintRunUpTicks
	) {
	}

	public record VaultClassificationResult(
			boolean allowed,
			VaultType type,
			double sideSign,
			double perpDistance,
			double parallelOffset,
			String rejectReason
	) {
		public static VaultClassificationResult reject(String reason) {
			return new VaultClassificationResult(false, null, 0.0, 0.0, 0.0, reason);
		}
	}

	/**
	 * Computes the unit normal (facing axis), unit tangent (LEFT -> RIGHT),
	 * and midpoint XZ center of the 2-block vault window.
	 */
	public static Basis computeBasis(int masterX, int masterY, int masterZ, Direction facing) {
		double nx = facing.getStepX();
		double nz = facing.getStepZ();
		Direction right = facing.getClockWise();
		double tx = right.getStepX();
		double tz = right.getStepZ();
		double cx = masterX + 0.5 + 0.5 * tx;
		double cz = masterZ + 0.5 + 0.5 * tz;
		return new Basis(nx, nz, tx, tz, cx, cz);
	}

	public static VaultClassificationResult classify(VaultInput input, HospitalConfig cfg) {
		if (input.facing() == null || !input.facing().getAxis().isHorizontal()) {
			return VaultClassificationResult.reject("invalid_facing");
		}
		if (input.role() == null) {
			return VaultClassificationResult.reject("invalid_role");
		}

		Basis basis = computeBasis(input.masterX(), input.masterY(), input.masterZ(), input.facing());
		double dx = input.playerX() - basis.centerX();
		double dz = input.playerZ() - basis.centerZ();

		double signedPerp = dx * basis.normalX() + dz * basis.normalZ();
		double dPerp = Math.abs(signedPerp);
		double dPar = Math.abs(dx * basis.tangentX() + dz * basis.tangentZ());
		double dy = Math.abs(input.playerY() - input.masterY());

		if (dPerp > cfg.windowVaultReachBlocks) {
			return VaultClassificationResult.reject("too_far");
		}
		if (dPar > MAX_LATERAL_OFFSET) {
			return VaultClassificationResult.reject("outside_width");
		}
		if (dy > MAX_VERTICAL_DELTA) {
			return VaultClassificationResult.reject("wrong_height");
		}

		double sideSign = Math.abs(signedPerp) < MIN_SIDE_EPSILON ? 1.0 : (signedPerp > 0.0 ? 1.0 : -1.0);

		if (input.role() == PlayerRole.DOCTOR) {
			return new VaultClassificationResult(true, VaultType.DOCTOR, sideSign, dPerp, dPar, null);
		}

		if (!input.ctrlHeld()) {
			return new VaultClassificationResult(true, VaultType.SLOW, sideSign, dPerp, dPar, null);
		}

		// Inward normal pointing from player's approach side toward the window wall
		double inwardX = -sideSign * basis.normalX();
		double inwardZ = -sideSign * basis.normalZ();

		boolean hasSprintRunUp = input.sprintRunUpTicks() >= cfg.windowFastVaultMinSprintTicks;
		boolean insideConePosition = dPar <= (dPerp + cfg.windowFastVaultConeGraceBlocks);

		double speedSq = input.velX() * input.velX() + input.velZ() * input.velZ();
		boolean insideAngle = false;
		if (speedSq > MIN_SPEED_SQ) {
			double cosThreshold = Math.cos(Math.toRadians(cfg.windowFastVaultHalfAngleDeg));
			double dot = (input.velX() * inwardX + input.velZ() * inwardZ) / Math.sqrt(speedSq);
			insideAngle = dot >= cosThreshold;
		}

		VaultType type = (hasSprintRunUp && insideConePosition && insideAngle)
				? VaultType.FAST
				: VaultType.MEDIUM;
		return new VaultClassificationResult(true, type, sideSign, dPerp, dPar, null);
	}
}
