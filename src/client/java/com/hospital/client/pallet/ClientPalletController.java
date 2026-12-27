package com.hospital.client.pallet;

import com.hospital.block.PalletBlock;
import com.hospital.block.PalletBlockEntity;
import com.hospital.client.HospitalModClient;
import com.hospital.client.window.ClientVaultController;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import com.hospital.network.HospitalPayloads;
import com.hospital.pallet.PalletGeometry;
import com.hospital.pallet.PalletManager;
import com.hospital.pallet.PalletState;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side pallet controller:
 * - Zero-allocation MutableBlockPos scanner for nearby 1x3 pallets
 * - Synced stun & break immobilization lock + countdown prompts
 * - Dispatches drop / slow climb / fast slide / Doctor break requests on Space
 */
public final class ClientPalletController {
	private static final BlockPos.MutableBlockPos MUT_POS = new BlockPos.MutableBlockPos();

	private static int localStunTicks = 0;
	private static int localBreakTicks = 0;
	private static int localBreakTotalTicks = 0;
	private static double lockX = 0.0;
	private static double lockZ = 0.0;

	private ClientPalletController() {
	}

	public record PalletCandidate(
			BlockPos centerPos,
			PalletState state,
			double score
	) {
	}

	public static void applySyncedConfig(HospitalConfig.PalletSettings settings) {
		ClientVaultController.getClientConfig().applyPalletSettings(settings);
	}

	public static boolean isLocalPlayerLocked() {
		return localStunTicks > 0 || localBreakTicks > 0;
	}

	public static boolean isStunned() {
		return localStunTicks > 0;
	}

	public static boolean isBreaking() {
		return localBreakTicks > 0 && localBreakTotalTicks > 0;
	}

	public static float getBreakProgress() {
		if (!isBreaking()) {
			return 0.0f;
		}
		float done = (localBreakTotalTicks - localBreakTicks) / (float) localBreakTotalTicks;
		return Math.max(0.0f, Math.min(1.0f, done));
	}

	public static int getStunTicks() {
		return localStunTicks;
	}

	public static void onLockState(HospitalPayloads.PalletLockStatePayload payload) {
		localStunTicks = Math.max(0, payload.stunTicks());
		localBreakTicks = Math.max(0, payload.breakTicks());
		localBreakTotalTicks = Math.max(0, payload.breakTotalTicks());
		lockX = payload.lockX();
		lockZ = payload.lockZ();

		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			PalletManager.setClientPlayerLocked(mc.player.getUUID(), isLocalPlayerLocked());
			if (isLocalPlayerLocked()) {
				mc.player.setDeltaMovement(0.0, Math.min(0.0, mc.player.getDeltaMovement().y), 0.0);
			}
		}
	}

	public static void onDropAnim(Minecraft mc, HospitalPayloads.PalletDropAnimPayload payload) {
		if (mc.level == null) {
			return;
		}
		BlockEntity be = mc.level.getBlockEntity(payload.centerPos());
		if (be instanceof PalletBlockEntity palletBe) {
			palletBe.triggerClientDropAnim(mc.level.getGameTime(), payload.durationTicks());
		}
	}

	public static void resetOnDisconnect() {
		localStunTicks = 0;
		localBreakTicks = 0;
		localBreakTotalTicks = 0;
		PalletManager.clearClientLocked();
	}

	/**
	 * Ticks active client stun/break lock. Returns true when player movement is locked.
	 */
	public static boolean tickLock(LocalPlayer player) {
		if (HospitalModClient.getMatchState() != MatchState.ACTIVE) {
			if (localStunTicks != 0 || localBreakTicks != 0 || localBreakTotalTicks != 0) {
				localStunTicks = 0;
				localBreakTicks = 0;
				localBreakTotalTicks = 0;
				PalletManager.setClientPlayerLocked(player.getUUID(), false);
			}
			return false;
		}
		if (localStunTicks > 0) {
			localStunTicks--;
			pinLocalPlayer(player);
			int secs = Math.max(1, (int) Math.ceil(localStunTicks / 20.0));
			player.displayClientMessage(Component.translatable("hospital.pallet.stunned", secs), true);
			if (localStunTicks == 0 && localBreakTicks == 0) {
				PalletManager.setClientPlayerLocked(player.getUUID(), false);
			}
			return true;
		}
		if (localBreakTicks > 0) {
			localBreakTicks--;
			pinLocalPlayer(player);
			if (localBreakTicks == 0) {
				PalletManager.setClientPlayerLocked(player.getUUID(), false);
			}
			return true;
		}
		return false;
	}

	private static void pinLocalPlayer(LocalPlayer player) {
		double dx = player.getX() - lockX;
		double dz = player.getZ() - lockZ;
		if (dx * dx + dz * dz > 0.0025) {
			player.setPos(lockX, player.getY(), lockZ);
		}
		Vec3 vel = player.getDeltaMovement();
		player.setDeltaMovement(0.0, Math.min(0.0, vel.y), 0.0);
		player.setSprinting(false);
	}

	public static PalletCandidate findNearestPallet(
			Minecraft mc,
			LocalPlayer player,
			PlayerRole effectiveRole
	) {
		if (mc.level == null) {
			return null;
		}
		HospitalConfig cfg = ClientVaultController.getClientConfig();
		boolean isDoctor = effectiveRole == PlayerRole.DOCTOR;

		BlockPos bestCenter = null;
		PalletState bestState = null;
		double bestScore = Double.MAX_VALUE;

		int bx = player.blockPosition().getX();
		int by = player.blockPosition().getY();
		int bz = player.blockPosition().getZ();

		int r = Math.max(2, Math.min(4, (int) Math.ceil(cfg.palletInteractReachBlocks) + 1));
		for (int dy = -1; dy <= 1; dy++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					MUT_POS.set(bx + dx, by + dy, bz + dz);
					BlockState state = mc.level.getBlockState(MUT_POS);
					if (!(state.getBlock() instanceof PalletBlock)) {
						continue;
					}
					PalletState pState = state.getValue(PalletBlock.STATE);
					if (pState == PalletState.BROKEN) {
						continue;
					}
					if (pState == PalletState.UPRIGHT && isDoctor) {
						continue;
					}
					BlockPos centerPos = PalletBlock.getMasterPos(MUT_POS, state);
					if (centerPos.equals(bestCenter)) {
						continue;
					}
					Direction facing = state.getValue(PalletBlock.FACING);
					PalletGeometry.Basis basis = PalletGeometry.computeBasis(
							centerPos.getX(), centerPos.getY(), centerPos.getZ(), facing
					);
					if (!PalletGeometry.isWithinReach(
							player.getX(), player.getY(), player.getZ(),
							basis, cfg.palletInteractReachBlocks)) {
						continue;
					}
					double score = Math.abs(basis.signedPerp(player.getX(), player.getZ()))
							+ Math.abs(basis.signedPar(player.getX(), player.getZ())) * 0.35;
					if (score < bestScore) {
						bestScore = score;
						bestCenter = centerPos.immutable();
						bestState = pState;
					}
				}
			}
		}

		return bestCenter == null ? null : new PalletCandidate(bestCenter, bestState, bestScore);
	}

	public static void handlePalletPromptAndInput(
			LocalPlayer player,
			PalletCandidate candidate,
			PlayerRole effectiveRole,
			boolean sprintHeld,
			boolean jumpJustPressed
	) {
		if (candidate == null) {
			return;
		}
		if (effectiveRole == PlayerRole.DOCTOR) {
			if (candidate.state() == PalletState.DROPPED) {
				String secs = String.format(java.util.Locale.ROOT, "%.1f",
						ClientVaultController.getClientConfig().palletBreakSeconds);
				player.displayClientMessage(Component.translatable("hospital.pallet.prompt_break", secs), true);
			}
		} else {
			com.hospital.client.state.ClientGameState.PlayerHudSnapshot selfSnap =
					com.hospital.client.state.ClientGameState.getLocalEntry(player.getUUID());
			if (selfSnap != null && selfSnap.dischargeSlowTicks() > 0) {
				String secs = String.format(java.util.Locale.ROOT, "%.1f", selfSnap.dischargeSlowTicks() / 20.0);
				player.displayClientMessage(Component.translatable("hospital.discharge.blocked_interact", secs), true);
				return;
			}
			if (candidate.state() == PalletState.UPRIGHT) {
				player.displayClientMessage(Component.translatable("hospital.pallet.prompt_drop"), true);
			} else if (sprintHeld) {
				player.displayClientMessage(Component.translatable("hospital.pallet.prompt_fast_vault"), true);
			} else {
				player.displayClientMessage(Component.translatable("hospital.pallet.prompt_vault"), true);
			}
		}

		if (jumpJustPressed) {
			ClientPlayNetworking.send(new HospitalPayloads.PalletInteractRequestPayload(
					candidate.centerPos(),
					sprintHeld
			));
		}
	}
}
