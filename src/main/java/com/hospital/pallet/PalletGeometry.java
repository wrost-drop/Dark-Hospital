package com.hospital.pallet;

import com.hospital.window.VaultTrajectory;
import net.minecraft.core.Direction;

/**
 * Pure deterministic geometry for 1x3 wooden pallets:
 * - Local basis (normal n perpendicular to pallet length, tangent t along 3-block length)
 * - Valid interaction reach checks (drop, vault, break)
 * - Centered 1.8 x 3.0 Doctor stun AABB/OBB intersection check
 * - Safe player push-out outside the solid 1.0-block dropped pallet core
 * - Smooth pallet vault Bezier trajectory clearing the diagonally tilted pallet
 */
public final class PalletGeometry {
	public static final double PALLET_HALF_LENGTH = 1.50;
	public static final double REACH_MAX_PARALLEL = 1.65;
	public static final double REACH_MAX_VERTICAL = 0.75;
	public static final double CORE_HALF_WIDTH = 0.50;
	public static final double SAFE_PUSH_PERP = 0.98;
	public static final double PUSH_HALF_LENGTH = 1.60;
	public static final double STUN_MIN_Y_OFFSET = -0.25;
	public static final double STUN_MAX_Y_OFFSET = 3.00;
	public static final double VAULT_MIN_START_PERP = 0.88;
	public static final double VAULT_END_PERP = 1.05;
	public static final double VAULT_APEX_HEIGHT = 1.25; // Bezier control height -> actual midpoint peak +0.625 above floor
	public static final double VAULT_MAX_LATERAL = 1.15;

	private PalletGeometry() {
	}

	public record Basis(
			double centerX,
			double baseY,
			double centerZ,
			double normalX,
			double normalZ,
			double tangentX,
			double tangentZ
	) {
		public double signedPerp(double x, double z) {
			return (x - this.centerX) * this.normalX + (z - this.centerZ) * this.normalZ;
		}

		public double signedPar(double x, double z) {
			return (x - this.centerX) * this.tangentX + (z - this.centerZ) * this.tangentZ;
		}
	}

	public record PushResult(boolean pushed, double x, double y, double z) {
	}

	public static Basis computeBasis(int centerX, int centerY, int centerZ, Direction facing) {
		Direction right = facing.getClockWise();
		return new Basis(
				centerX + 0.5,
				centerY,
				centerZ + 0.5,
				facing.getStepX(),
				facing.getStepZ(),
				right.getStepX(),
				right.getStepZ()
		);
	}

	public static boolean isWithinReach(double px, double py, double pz, Basis basis, double maxReachPerp) {
		double dPerp = Math.abs(basis.signedPerp(px, pz));
		double dPar = Math.abs(basis.signedPar(px, pz));
		double dY = Math.abs(py - basis.baseY());
		return dPerp <= maxReachPerp && dPar <= REACH_MAX_PARALLEL && dY <= REACH_MAX_VERTICAL;
	}

	public static double approachSideSign(double px, double pz, Basis basis) {
		double sp = basis.signedPerp(px, pz);
		return sp >= 0.0 ? 1.0 : -1.0;
	}

	/**
	 * Checks whether an axis-aligned bounding box intersects the pallet's centered stun zone
	 * (default 1.8 blocks wide along normal = 1.0 pallet + 0.4 margin each side, 3.0 blocks long).
	 */
	public static boolean isInsideStunBox(
			double minX, double minY, double minZ,
			double maxX, double maxY, double maxZ,
			Basis basis,
			double stunWidth,
			double stunLength
	) {
		double stunMinY = basis.baseY() + STUN_MIN_Y_OFFSET;
		double stunMaxY = basis.baseY() + STUN_MAX_Y_OFFSET;
		if (maxY < stunMinY || minY > stunMaxY) {
			return false;
		}
		double halfW = stunWidth * 0.5;
		double halfL = stunLength * 0.5;

		// Since facing is cardinal (axis-aligned), project world AABB directly onto local (n, t)
		double boxCenterX = (minX + maxX) * 0.5;
		double boxCenterZ = (minZ + maxZ) * 0.5;
		double boxHalfX = (maxX - minX) * 0.5;
		double boxHalfZ = (maxZ - minZ) * 0.5;

		double absNX = Math.abs(basis.normalX());
		double absNZ = Math.abs(basis.normalZ());
		double absTX = Math.abs(basis.tangentX());
		double absTZ = Math.abs(basis.tangentZ());

		double localPerp = Math.abs(basis.signedPerp(boxCenterX, boxCenterZ));
		double localPar = Math.abs(basis.signedPar(boxCenterX, boxCenterZ));

		double boxHalfPerp = boxHalfX * absNX + boxHalfZ * absNZ;
		double boxHalfPar = boxHalfX * absTX + boxHalfZ * absTZ;

		return localPerp <= (halfW + boxHalfPerp) && localPar <= (halfL + boxHalfPar);
	}

	public static boolean isEntityInStunBox(
			double entityX, double entityY, double entityZ,
			double entityHalfWidth, double entityHeight,
			Basis basis,
			double stunWidth,
			double stunLength
	) {
		return isInsideStunBox(
				entityX - entityHalfWidth, entityY, entityZ - entityHalfWidth,
				entityX + entityHalfWidth, entityY + entityHeight, entityZ + entityHalfWidth,
				basis, stunWidth, stunLength
		);
	}

	/**
	 * Pushes any player overlapping the solid 1.0 x 3.0 dropped pallet core safely outside
	 * along the normal vector so nobody clips inside the dropped pallet.
	 */
	public static PushResult computeSafePushPosition(
			double px, double py, double pz,
			double fallbackSideSign,
			Basis basis
	) {
		double signedPerp = basis.signedPerp(px, pz);
		double signedPar = basis.signedPar(px, pz);
		double dPerp = Math.abs(signedPerp);
		double dPar = Math.abs(signedPar);

		if (dPar > PUSH_HALF_LENGTH || dPerp >= SAFE_PUSH_PERP - 0.02) {
			return new PushResult(false, px, py, pz);
		}
		if (py < basis.baseY() - 0.75 || py > basis.baseY() + 2.5) {
			return new PushResult(false, px, py, pz);
		}

		double side = Math.abs(signedPerp) > 0.05
				? (signedPerp >= 0.0 ? 1.0 : -1.0)
				: (fallbackSideSign >= 0.0 ? 1.0 : -1.0);

		double outX = basis.centerX() + basis.normalX() * (side * SAFE_PUSH_PERP) + basis.tangentX() * signedPar;
		double outZ = basis.centerZ() + basis.normalZ() * (side * SAFE_PUSH_PERP) + basis.tangentZ() * signedPar;
		double outY = Math.max(basis.baseY(), py);
		return new PushResult(true, outX, outY, outZ);
	}

	/**
	 * Smooth quadratic vault arc clearing the diagonally tilted 1x3 dropped pallet.
	 */
	public static VaultTrajectory.Trajectory computePalletVaultTrajectory(
			double playerX,
			double playerY,
			double playerZ,
			Basis basis,
			double sideSign
	) {
		double signedPerp = basis.signedPerp(playerX, playerZ);
		double startPerp = Math.max(VAULT_MIN_START_PERP, Math.abs(signedPerp));
		double startPar = Math.max(-VAULT_MAX_LATERAL, Math.min(VAULT_MAX_LATERAL, basis.signedPar(playerX, playerZ)));
		double crossPar = startPar * 0.70;

		double startX = basis.centerX() + basis.normalX() * (sideSign * startPerp) + basis.tangentX() * startPar;
		double startZ = basis.centerZ() + basis.normalZ() * (sideSign * startPerp) + basis.tangentZ() * startPar;
		double startY = Math.max(basis.baseY(), Math.min(basis.baseY() + 0.3, playerY));

		double apexX = basis.centerX() + basis.tangentX() * crossPar;
		double apexZ = basis.centerZ() + basis.tangentZ() * crossPar;
		double apexY = basis.baseY() + VAULT_APEX_HEIGHT;

		double exitDirX = -sideSign * basis.normalX();
		double exitDirZ = -sideSign * basis.normalZ();

		double endX = basis.centerX() + exitDirX * VAULT_END_PERP + basis.tangentX() * crossPar;
		double endZ = basis.centerZ() + exitDirZ * VAULT_END_PERP + basis.tangentZ() * crossPar;
		double endY = basis.baseY();

		return new VaultTrajectory.Trajectory(startX, startY, startZ, apexX, apexY, apexZ, endX, endY, endZ, exitDirX, exitDirZ);
	}
}
