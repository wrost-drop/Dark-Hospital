package com.hospital.client.window;

import com.hospital.block.WindowBlock;
import com.hospital.client.HospitalModClient;
import com.hospital.client.combat.ClientCombatController;
import com.hospital.client.combat.ClientHealthController;
import com.hospital.client.doctor.ClientDoctorAbilityController;
import com.hospital.client.pallet.ClientPalletController;
import com.hospital.client.state.ClientGameState;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.network.HospitalPayloads;
import com.hospital.window.VaultClassifier;
import com.hospital.window.VaultManager;
import com.hospital.window.VaultTrajectory;
import com.hospital.window.VaultType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Client-side vault controller:
 * - Zero-allocation 3-tick smoothed horizontal velocity ring buffer
 * - Reused MutableBlockPos scanner for nearby vault windows
 * - Rising-edge Space interception (Ctrl+Space fast/medium, Space quiet, Doctor step-over)
 * - Smooth client-side trajectory interpolation & per-player lock countdowns
 */
public final class ClientVaultController {
	private static final int VEL_HISTORY = 3;
	private static final double[] velHistX = new double[VEL_HISTORY];
	private static final double[] velHistZ = new double[VEL_HISTORY];
	private static int velIndex = 0;
	private static double lastX = Double.NaN;
	private static double lastZ = Double.NaN;
	private static int sprintRunUpTicks = 0;
	private static boolean prevJumpDown = false;

	private static final BlockPos.MutableBlockPos MUT_POS = new BlockPos.MutableBlockPos();
	private static final HospitalConfig CLIENT_CONFIG = new HospitalConfig();
	private static final Map<BlockPos, LockInfo> LOCAL_LOCKS = new HashMap<>();

	private static ActiveClientVault localVault = null;
	private static final Map<UUID, ActiveRemoteVault> REMOTE_VAULTS = new HashMap<>();

	private ClientVaultController() {
	}

	private static final class LockInfo {
		int remainingTicks;
		int vaultCount;

		LockInfo(int remainingTicks, int vaultCount) {
			this.remainingTicks = remainingTicks;
			this.vaultCount = vaultCount;
		}
	}

	private static final class ActiveClientVault {
		final VaultType type;
		final VaultTrajectory.Trajectory trajectory;
		final int totalTicks;
		int elapsedTicks = 0;

		ActiveClientVault(VaultType type, VaultTrajectory.Trajectory trajectory, int totalTicks) {
			this.type = type;
			this.trajectory = trajectory;
			this.totalTicks = Math.max(1, totalTicks);
		}
	}

	private static final class ActiveRemoteVault {
		int remainingTicks;

		ActiveRemoteVault(int remainingTicks) {
			this.remainingTicks = Math.max(1, remainingTicks);
		}
	}

	public static HospitalConfig getClientConfig() {
		return CLIENT_CONFIG;
	}

	public static void applySyncedConfig(HospitalConfig.WindowSettings settings) {
		CLIENT_CONFIG.applyWindowSettings(settings);
	}

	public static boolean isLocalVaulting() {
		return localVault != null;
	}

	public static boolean isLocked(BlockPos masterPos) {
		LockInfo info = LOCAL_LOCKS.get(masterPos);
		return info != null && info.remainingTicks > 0;
	}

	public static int getRemainingLockTicks(BlockPos masterPos) {
		LockInfo info = LOCAL_LOCKS.get(masterPos);
		return info == null ? 0 : Math.max(0, info.remainingTicks);
	}

	public static void updateLock(BlockPos masterPos, int remainingTicks, int vaultCount) {
		if (remainingTicks <= 0 && vaultCount <= 0) {
			LOCAL_LOCKS.remove(masterPos);
		} else {
			LOCAL_LOCKS.put(masterPos.immutable(), new LockInfo(remainingTicks, vaultCount));
		}
	}

	public static void clearAllLocks() {
		LOCAL_LOCKS.clear();
	}

	public static boolean shouldSuppressVanillaJump(net.minecraft.world.entity.player.Player player) {
		MatchState state = HospitalModClient.getMatchState();
		if (state == MatchState.LOBBY) {
			if (localVault != null) {
				return true;
			}
			if (player.isSpectator() || player.getAbilities().flying) {
				return false;
			}
			Minecraft mc = Minecraft.getInstance();
			if (mc.screen != null || mc.level == null) {
				return false;
			}
			return hasImmediateLobbyPracticeTarget(mc, player);
		}
		if (state != MatchState.ACTIVE) {
			return false;
		}
		if (ClientPalletController.isLocalPlayerLocked()
				|| ClientCombatController.isDoctorHitLocked()
				|| ClientDoctorAbilityController.isDoctorLocalAbilityBlocked()) {
			return true;
		}
		if (ClientHealthController.getLocalHealthState() == SurvivorHealthState.ON_CHAIR
				|| ClientHealthController.isLocalHealingActive()) {
			return true;
		}
		if (!CLIENT_CONFIG.disableVanillaJumpInMatch) {
			return false;
		}
		return !player.isSpectator() && !player.getAbilities().flying;
	}

	private static boolean hasImmediateLobbyPracticeTarget(Minecraft mc, net.minecraft.world.entity.player.Player player) {
		int bx = player.blockPosition().getX();
		int by = player.blockPosition().getY();
		int bz = player.blockPosition().getZ();
		for (int dy = -1; dy <= 1; dy++) {
			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = -2; dz <= 2; dz++) {
					MUT_POS.set(bx + dx, by + dy, bz + dz);
					BlockState st = mc.level.getBlockState(MUT_POS);
					if (st.getBlock() instanceof WindowBlock) {
						BlockPos master = WindowBlock.getMasterPos(MUT_POS, st);
						VaultClassifier.VaultInput input = new VaultClassifier.VaultInput(
								player.getX(), player.getY(), player.getZ(),
								master.getX(), master.getY(), master.getZ(),
								st.getValue(WindowBlock.FACING),
								PlayerRole.SURVIVOR, false, 0.0, 0.0, 0
						);
						if (VaultClassifier.classify(input, CLIENT_CONFIG).allowed()) {
							return true;
						}
					} else if (st.getBlock() instanceof com.hospital.block.PalletBlock) {
						com.hospital.pallet.PalletState ps = st.getValue(com.hospital.block.PalletBlock.STATE);
						if (ps == com.hospital.pallet.PalletState.BROKEN) {
							continue;
						}
						BlockPos center = com.hospital.block.PalletBlock.getMasterPos(MUT_POS, st);
						com.hospital.pallet.PalletGeometry.Basis basis = com.hospital.pallet.PalletGeometry.computeBasis(
								center.getX(), center.getY(), center.getZ(), st.getValue(com.hospital.block.PalletBlock.FACING));
						if (com.hospital.pallet.PalletGeometry.isWithinReach(
								player.getX(), player.getY(), player.getZ(), basis, CLIENT_CONFIG.palletInteractReachBlocks)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	public static void onVaultStart(HospitalPayloads.VaultStartPayload payload) {
		VaultManager.setClientPlayerVaulting(payload.playerId(), true);
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.player.getUUID().equals(payload.playerId())) {
			VaultType type = VaultType.fromName(payload.vaultType());
			VaultTrajectory.Trajectory traj = new VaultTrajectory.Trajectory(
					payload.startX(), payload.startY(), payload.startZ(),
					payload.apexX(), payload.apexY(), payload.apexZ(),
					payload.endX(), payload.endY(), payload.endZ(),
					payload.exitDirX(), payload.exitDirZ()
			);
			localVault = new ActiveClientVault(type, traj, payload.durationTicks());
		} else {
			REMOTE_VAULTS.put(payload.playerId(), new ActiveRemoteVault(payload.durationTicks() + 2));
		}
	}

	public static void onVaultEnd(HospitalPayloads.VaultEndPayload payload) {
		VaultManager.setClientPlayerVaulting(payload.playerId(), false);
		REMOTE_VAULTS.remove(payload.playerId());
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.player.getUUID().equals(payload.playerId())) {
			localVault = null;
			mc.player.setPos(payload.finalX(), payload.finalY(), payload.finalZ());
			mc.player.resetFallDistance();
			if (payload.preserveSprint()) {
				double scale = Math.max(0.5, Math.min(1.25, ClientGameState.getDoctorConfig().survivorWalkSpeedMultiplier));
				double speed = 0.24 * scale;
				mc.player.setSprinting(true);
				mc.player.setDeltaMovement(payload.exitDirX() * speed, 0.0, payload.exitDirZ() * speed);
			} else {
				mc.player.setDeltaMovement(Vec3.ZERO);
			}
		}
	}

	public static void resetOnDisconnect() {
		localVault = null;
		REMOTE_VAULTS.clear();
		LOCAL_LOCKS.clear();
		VaultManager.clearClientVaulting();
		ClientPalletController.resetOnDisconnect();
		lastX = Double.NaN;
		lastZ = Double.NaN;
		sprintRunUpTicks = 0;
		prevJumpDown = false;
		for (int i = 0; i < VEL_HISTORY; i++) {
			velHistX[i] = 0.0;
			velHistZ[i] = 0.0;
		}
	}

	public static void tick(Minecraft mc) {
		// Tick local lock countdowns smoothly
		if (!LOCAL_LOCKS.isEmpty()) {
			Iterator<Map.Entry<BlockPos, LockInfo>> it = LOCAL_LOCKS.entrySet().iterator();
			while (it.hasNext()) {
				LockInfo info = it.next().getValue();
				if (info.remainingTicks > 0) {
					info.remainingTicks--;
					if (info.remainingTicks == 0) {
						it.remove();
					}
				}
			}
		}

		// Cleanup stale remote vault flags
		if (!REMOTE_VAULTS.isEmpty()) {
			Iterator<Map.Entry<UUID, ActiveRemoteVault>> it = REMOTE_VAULTS.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<UUID, ActiveRemoteVault> e = it.next();
				e.getValue().remainingTicks--;
				if (e.getValue().remainingTicks <= 0) {
					VaultManager.setClientPlayerVaulting(e.getKey(), false);
					it.remove();
				}
			}
		}

		LocalPlayer player = mc.player;
		if (player == null || mc.level == null) {
			return;
		}

		// Smooth 3-tick horizontal velocity tracking (zero allocation)
		double px = player.getX();
		double pz = player.getZ();
		if (Double.isNaN(lastX)) {
			lastX = px;
			lastZ = pz;
		}
		velHistX[velIndex] = px - lastX;
		velHistZ[velIndex] = pz - lastZ;
		velIndex = (velIndex + 1) % VEL_HISTORY;
		lastX = px;
		lastZ = pz;

		double avgVx = (velHistX[0] + velHistX[1] + velHistX[2]) / VEL_HISTORY;
		double avgVz = (velHistZ[0] + velHistZ[1] + velHistZ[2]) / VEL_HISTORY;
		double horizSpeedSq = avgVx * avgVx + avgVz * avgVz;

		if (player.isSprinting() && horizSpeedSq > 0.004) {
			sprintRunUpTicks = Math.min(40, sprintRunUpTicks + 1);
		} else if (!player.isSprinting()) {
			sprintRunUpTicks = 0;
		}

		// Drive active local vault interpolation
		if (localVault != null) {
			localVault.elapsedTicks++;
			double rawT = Math.min(1.0, localVault.elapsedTicks / (double) localVault.totalTicks);
			double easedT = localVault.type.isFastMomentum()
					? rawT
					: (rawT * rawT * (3.0 - 2.0 * rawT));
			VaultTrajectory.Point3 pt = localVault.trajectory.sample(easedT);
			player.setPos(pt.x(), pt.y(), pt.z());
			player.setDeltaMovement(Vec3.ZERO);
			player.resetFallDistance();
			prevJumpDown = mc.options.keyJump.isDown();
			return;
		}

		// Pin player while stunned by pallet, breaking a pallet, hit-locked, or seated on chair
		if (ClientPalletController.tickLock(player)
				|| ClientCombatController.isDoctorHitLocked()
				|| ClientDoctorAbilityController.isDoctorLocalAbilityBlocked()) {
			prevJumpDown = mc.options.keyJump.isDown();
			return;
		}
		if (player.isSpectator()
				|| ClientHealthController.getLocalHealthState() == SurvivorHealthState.DEAD
				|| ClientHealthController.getLocalHealthState() == SurvivorHealthState.ON_CHAIR
				|| ClientHealthController.isLocalHealingActive()) {
			prevJumpDown = mc.options.keyJump.isDown();
			return;
		}

		boolean jumpDown = mc.options.keyJump.isDown();
		boolean jumpJustPressed = jumpDown && !prevJumpDown;
		prevJumpDown = jumpDown;

		MatchState matchState = HospitalModClient.getMatchState();
		if (mc.screen != null) {
			return;
		}
		if (matchState == MatchState.LOBBY) {
			// Zero per-tick scanning in LOBBY: only scan on exact Space press for safe practice mode!
			if (!jumpJustPressed || player.isSpectator() || player.getAbilities().flying) {
				return;
			}
			boolean ctrlHeld = mc.options.keySprint.isDown() || player.isSprinting();
			BlockPos bestMaster = null;
			double bestScore = Double.MAX_VALUE;
			int bx = player.blockPosition().getX();
			int by = player.blockPosition().getY();
			int bz = player.blockPosition().getZ();
			for (int dy = -1; dy <= 1; dy++) {
				for (int dx = -2; dx <= 2; dx++) {
					for (int dz = -2; dz <= 2; dz++) {
						MUT_POS.set(bx + dx, by + dy, bz + dz);
						BlockState state = mc.level.getBlockState(MUT_POS);
						if (!(state.getBlock() instanceof WindowBlock)) {
							continue;
						}
						BlockPos masterPos = WindowBlock.getMasterPos(MUT_POS, state);
						if (masterPos.equals(bestMaster)) {
							continue;
						}
						VaultClassifier.VaultInput input = new VaultClassifier.VaultInput(
								player.getX(), player.getY(), player.getZ(),
								masterPos.getX(), masterPos.getY(), masterPos.getZ(),
								state.getValue(WindowBlock.FACING),
								PlayerRole.SURVIVOR, ctrlHeld, avgVx, avgVz, sprintRunUpTicks
						);
						VaultClassifier.VaultClassificationResult res = VaultClassifier.classify(input, CLIENT_CONFIG);
						if (!res.allowed()) {
							continue;
						}
						double score = res.perpDistance() + res.parallelOffset() * 0.5;
						if (score < bestScore) {
							bestScore = score;
							bestMaster = masterPos.immutable();
						}
					}
				}
			}
			ClientPalletController.PalletCandidate palletCandidate =
					ClientPalletController.findNearestPallet(mc, player, PlayerRole.SURVIVOR);
			if (palletCandidate != null && (bestMaster == null || palletCandidate.score() < bestScore)) {
				ClientPlayNetworking.send(new HospitalPayloads.PalletInteractRequestPayload(
						palletCandidate.centerPos(), ctrlHeld));
			} else if (bestMaster != null) {
				ClientPlayNetworking.send(new HospitalPayloads.VaultRequestPayload(
						bestMaster, ctrlHeld, (float) avgVx, (float) avgVz, sprintRunUpTicks));
			}
			return;
		}
		if (matchState != MatchState.ACTIVE) {
			return;
		}

		PlayerRole role = HospitalModClient.getPlayerRole();
		if (role == PlayerRole.SPECTATOR) {
			return;
		}
		PlayerRole effectiveRole = (role == PlayerRole.DOCTOR) ? PlayerRole.DOCTOR : PlayerRole.SURVIVOR;
		boolean ctrlHeld = mc.options.keySprint.isDown() || player.isSprinting();

		// Scan nearby windows (±2 XZ, ±1 Y) reusing MUT_POS
		BlockPos bestMaster = null;
		VaultClassifier.VaultClassificationResult bestResult = null;
		double bestScore = Double.MAX_VALUE;

		int bx = player.blockPosition().getX();
		int by = player.blockPosition().getY();
		int bz = player.blockPosition().getZ();

		for (int dy = -1; dy <= 1; dy++) {
			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = -2; dz <= 2; dz++) {
					MUT_POS.set(bx + dx, by + dy, bz + dz);
					BlockState state = mc.level.getBlockState(MUT_POS);
					if (!(state.getBlock() instanceof WindowBlock)) {
						continue;
					}
					BlockPos masterPos = WindowBlock.getMasterPos(MUT_POS, state);
					if (masterPos.equals(bestMaster)) {
						continue;
					}
					Direction facing = state.getValue(WindowBlock.FACING);
					VaultClassifier.VaultInput input = new VaultClassifier.VaultInput(
							player.getX(),
							player.getY(),
							player.getZ(),
							masterPos.getX(),
							masterPos.getY(),
							masterPos.getZ(),
							facing,
							effectiveRole,
							ctrlHeld,
							avgVx,
							avgVz,
							sprintRunUpTicks
					);
					VaultClassifier.VaultClassificationResult res = VaultClassifier.classify(input, CLIENT_CONFIG);
					if (!res.allowed()) {
						continue;
					}
					double score = res.perpDistance() + res.parallelOffset() * 0.5;
					if (score < bestScore) {
						bestScore = score;
						bestMaster = masterPos.immutable();
						bestResult = res;
					}
				}
			}
		}

		ClientPalletController.PalletCandidate palletCandidate =
				ClientPalletController.findNearestPallet(mc, player, effectiveRole);

		// Prefer whichever interactable (window or pallet) is closer
		if (palletCandidate != null && (bestMaster == null || palletCandidate.score() < bestScore)) {
			ClientPalletController.handlePalletPromptAndInput(
					player, palletCandidate, effectiveRole, ctrlHeld, jumpJustPressed);
			return;
		}

		if (bestMaster == null || bestResult == null) {
			return;
		}

		if (effectiveRole == PlayerRole.SURVIVOR) {
			ClientGameState.PlayerHudSnapshot selfSnap = ClientGameState.getLocalEntry(player.getUUID());
			if (selfSnap != null && selfSnap.dischargeSlowTicks() > 0) {
				String secs = String.format(java.util.Locale.ROOT, "%.1f", selfSnap.dischargeSlowTicks() / 20.0);
				player.displayClientMessage(Component.translatable("hospital.discharge.blocked_interact", secs), true);
				return;
			}
		}

		if (isLocked(bestMaster)) {
			int secs = Math.max(1, (int) Math.ceil(getRemainingLockTicks(bestMaster) / 20.0));
			player.displayClientMessage(Component.translatable("hospital.window.blocked_prompt", secs), true);
			return;
		}

		// Show compact contextual prompt
		if (effectiveRole == PlayerRole.DOCTOR) {
			player.displayClientMessage(Component.translatable("hospital.window.prompt_doctor"), true);
		} else if (bestResult.type() == VaultType.FAST) {
			player.displayClientMessage(Component.translatable("hospital.window.prompt_fast_ready"), true);
		} else if (bestResult.type() == VaultType.MEDIUM) {
			player.displayClientMessage(Component.translatable("hospital.window.prompt_medium_ready"), true);
		} else {
			player.displayClientMessage(Component.translatable("hospital.window.prompt_survivor"), true);
		}

		if (jumpJustPressed) {
			ClientPlayNetworking.send(new HospitalPayloads.VaultRequestPayload(
					bestMaster,
					ctrlHeld,
					(float) avgVx,
					(float) avgVz,
					sprintRunUpTicks
			));
		}
	}
}
