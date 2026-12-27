package com.hospital.client.chair;

import com.hospital.block.ElectricChairBlock;
import com.hospital.block.ElectricChairBlockEntity;
import com.hospital.chair.ChairOccupancy;
import com.hospital.client.hud.EyeTransitionOverlay;
import com.hospital.client.hud.SkillCheckOverlay;
import com.hospital.network.HospitalPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Client-side controller for Electric Chairs:
 * - Tracks all OCCUPIED_ALIVE chairs for Survivor map-wide aura
 * - Handles 1.0s RMB-hold rescue input & progress bar
 * - Intercepts rising-edge Space for Stage 2 linear skill checks
 */
public final class ClientChairController {
	private static final Map<BlockPos, ChairInfo> CHAIRS = new HashMap<>();
	private static final Set<UUID> OCCUPIED_ALIVE_OCCUPANTS = new java.util.HashSet<>();

	private static boolean rescueActive = false;
	private static int rescueProgressTicks = 0;
	private static int rescueTotalTicks = 20;
	private static BlockPos holdingChairPos = null;
	private static boolean prevSpaceDown = false;

	private ClientChairController() {
	}

	public static final class ChairInfo {
		public ChairOccupancy occupancy = ChairOccupancy.FREE;
		public UUID occupantId = null;
		public int stage = 0;
		public int stageTimerTicks = 0;
		public int corpseRemainingTicks = 0;
		public int dissolveTicks = 0;
		public int dissolveTotalTicks = 40;
		public int lockSnapTicks = 0;
		public int sparkTicks = 0;
		public boolean executing = false;
	}

	public static Set<BlockPos> getTrackedChairs() {
		return Collections.unmodifiableSet(CHAIRS.keySet());
	}

	public static boolean isOccupantAliveOnChair(UUID entityId) {
		return entityId != null && OCCUPIED_ALIVE_OCCUPANTS.contains(entityId);
	}

	private static void rebuildOccupiedCache() {
		OCCUPIED_ALIVE_OCCUPANTS.clear();
		for (ChairInfo info : CHAIRS.values()) {
			if (info.occupancy == ChairOccupancy.OCCUPIED_ALIVE && info.occupantId != null) {
				OCCUPIED_ALIVE_OCCUPANTS.add(info.occupantId);
			}
		}
	}

	public static ChairInfo getChairInfo(BlockPos pos) {
		return CHAIRS.get(pos);
	}

	public static boolean isRescueActive() {
		return rescueActive;
	}

	public static float getRescueProgress() {
		return rescueTotalTicks <= 0 ? 0.0f : Math.max(0.0f, Math.min(1.0f, rescueProgressTicks / (float) rescueTotalTicks));
	}

	public static void onChairSync(Minecraft mc, HospitalPayloads.ChairStateSyncPayload p) {
		ChairOccupancy occ = ChairOccupancy.fromName(p.occupancy());
		ChairInfo prev = CHAIRS.get(p.basePos());
		ChairOccupancy prevOcc = prev == null ? ChairOccupancy.FREE : prev.occupancy;
		int nextLockSnap = prev == null ? 0 : prev.lockSnapTicks;
		int nextSpark = prev == null ? 0 : prev.sparkTicks;
		if (prevOcc == ChairOccupancy.FREE && occ == ChairOccupancy.OCCUPIED_ALIVE) {
			nextLockSnap = 7;
		}
		if (p.sparkTicks() > 0) {
			nextSpark = p.sparkTicks();
		} else if (occ != ChairOccupancy.OCCUPIED_ALIVE) {
			nextSpark = 0;
		}
		if (occ == ChairOccupancy.FREE) {
			CHAIRS.remove(p.basePos());
			nextLockSnap = 0;
			nextSpark = 0;
		} else {
			ChairInfo info = CHAIRS.computeIfAbsent(p.basePos().immutable(), pos -> new ChairInfo());
			info.occupancy = occ;
			info.occupantId = p.hasOccupant() ? p.occupantId() : null;
			info.stage = p.stage();
			info.stageTimerTicks = p.stageTimerTicks();
			info.corpseRemainingTicks = p.corpseRemainingTicks();
			info.dissolveTicks = p.dissolveTicks();
			info.dissolveTotalTicks = Math.max(1, p.dissolveTotalTicks());
			info.lockSnapTicks = nextLockSnap;
			info.sparkTicks = nextSpark;
			info.executing = p.executing();
		}
		rebuildOccupiedCache();
		if (mc.level != null && mc.level.isLoaded(p.basePos())) {
			BlockEntity be = mc.level.getBlockEntity(p.basePos());
			if (be instanceof ElectricChairBlockEntity chairBe) {
				chairBe.clientStateSynced = true;
				chairBe.clientOccupancy = occ;
				chairBe.clientOccupantId = p.hasOccupant() ? p.occupantId() : null;
				chairBe.clientStage = p.stage();
				chairBe.clientCorpseRemainingTicks = p.corpseRemainingTicks();
				chairBe.clientDissolveTicks = p.dissolveTicks();
				chairBe.clientDissolveTotalTicks = Math.max(1, p.dissolveTotalTicks());
				chairBe.clientLockSnapTicks = nextLockSnap;
				chairBe.clientSparkTicks = nextSpark;
				chairBe.clientExecuting = p.executing();
			}
		}
	}

	public static void syncBlockEntityFromCache(ElectricChairBlockEntity be) {
		if (be == null) {
			return;
		}
		ChairInfo info = CHAIRS.get(be.getBlockPos());
		if (info != null) {
			be.clientStateSynced = true;
			be.clientOccupancy = info.occupancy;
			be.clientOccupantId = info.occupantId;
			be.clientStage = info.stage;
			be.clientCorpseRemainingTicks = info.corpseRemainingTicks;
			be.clientDissolveTicks = info.dissolveTicks;
			be.clientDissolveTotalTicks = info.dissolveTotalTicks;
			be.clientLockSnapTicks = info.lockSnapTicks;
			be.clientSparkTicks = info.sparkTicks;
			be.clientExecuting = info.executing;
		} else if (be.clientStateSynced && be.clientOccupancy != ChairOccupancy.FREE) {
			be.clientOccupancy = ChairOccupancy.FREE;
			be.clientOccupantId = null;
			be.clientStage = 0;
			be.clientDissolveTicks = 0;
			be.clientLockSnapTicks = 0;
			be.clientSparkTicks = 0;
			be.clientExecuting = false;
		}
	}

	public static Direction getChairFacingForOccupant(Minecraft mc, UUID playerId) {
		if (mc == null || mc.level == null || playerId == null) {
			return null;
		}
		for (Map.Entry<BlockPos, ChairInfo> entry : CHAIRS.entrySet()) {
			ChairInfo info = entry.getValue();
			if (info.occupancy == ChairOccupancy.OCCUPIED_ALIVE && playerId.equals(info.occupantId)) {
				BlockPos pos = entry.getKey();
				if (mc.level.isLoaded(pos)) {
					BlockState st = mc.level.getBlockState(pos);
					if (st.getBlock() instanceof ElectricChairBlock) {
						return st.getValue(ElectricChairBlock.FACING);
					}
				}
			}
		}
		return null;
	}

	public static void onRescueProgress(HospitalPayloads.ChairRescueProgressPayload p) {
		rescueActive = p.active();
		rescueProgressTicks = p.progressTicks();
		rescueTotalTicks = Math.max(1, p.totalTicks());
	}

	public static void onEyeTransition(HospitalPayloads.EyeTransitionPayload p) {
		EyeTransitionOverlay.trigger(p.closeTicks(), p.holdTicks(), p.openTicks());
	}

	public static void onSkillCheckStart(HospitalPayloads.SkillCheckStartPayload p) {
		SkillCheckOverlay.start(p.checkId(), p.warningTicks(), p.sweepTicks(), p.zoneStart(), p.zoneWidth());
	}

	public static void onSkillCheckResult(HospitalPayloads.SkillCheckResultPayload p) {
		SkillCheckOverlay.resolve(p.success());
	}

	public static void tick(Minecraft mc) {
		SkillCheckOverlay.tick();
		// EyeTransitionOverlay.tick() runs unconditionally in HospitalModClient END_CLIENT_TICK

		// Tick client dissolve, lock-snap, and spark countdowns smoothly
		for (Map.Entry<BlockPos, ChairInfo> entry : CHAIRS.entrySet()) {
			ChairInfo info = entry.getValue();
			if (info.occupancy == ChairOccupancy.DISSOLVING && info.dissolveTicks > 0) {
				info.dissolveTicks--;
			}
			if (info.lockSnapTicks > 0) {
				info.lockSnapTicks--;
			}
			if (info.sparkTicks > 0) {
				info.sparkTicks--;
			}
			if (mc.level != null && mc.level.isLoaded(entry.getKey())) {
				BlockEntity be = mc.level.getBlockEntity(entry.getKey());
				if (be instanceof ElectricChairBlockEntity chairBe) {
					chairBe.clientDissolveTicks = info.dissolveTicks;
					chairBe.clientLockSnapTicks = info.lockSnapTicks;
					chairBe.clientSparkTicks = info.sparkTicks;
				}
			}
		}

		if (mc.player == null || mc.level == null) {
			return;
		}
		if (com.hospital.client.HospitalModClient.getMatchState() != com.hospital.core.MatchState.ACTIVE) {
			prevSpaceDown = mc.options.keyJump.isDown();
			if (holdingChairPos != null) {
				ClientPlayNetworking.send(new HospitalPayloads.ChairRescueHoldPayload(holdingChairPos, false));
				holdingChairPos = null;
			}
			return;
		}

		// Rising-edge Space during Stage 2 linear skill check
		boolean spaceDown = mc.options.keyJump.isDown();
		boolean spacePressed = spaceDown && !prevSpaceDown;
		prevSpaceDown = spaceDown;

		if (spacePressed && !mc.player.isSpectator() && SkillCheckOverlay.isAcceptingInput() && mc.screen == null) {
			float progress = SkillCheckOverlay.getCursorProgress();
			int checkId = SkillCheckOverlay.getActiveCheckId();
			SkillCheckOverlay.markInputSent();
			ClientPlayNetworking.send(new HospitalPayloads.ChairSkillCheckInputPayload(checkId, progress));
			return;
		}

		// Ghosts, spectators, dead players, and seated victims cannot rescue anyone
		com.hospital.core.SurvivorHealthState selfHealth =
				com.hospital.client.combat.ClientHealthController.getLocalHealthState();
		if (mc.player.isSpectator()
				|| com.hospital.client.HospitalModClient.getPlayerRole() == com.hospital.core.PlayerRole.SPECTATOR
				|| selfHealth == com.hospital.core.SurvivorHealthState.DEAD
				|| selfHealth == com.hospital.core.SurvivorHealthState.ON_CHAIR) {
			if (holdingChairPos != null) {
				ClientPlayNetworking.send(new HospitalPayloads.ChairRescueHoldPayload(holdingChairPos, false));
				holdingChairPos = null;
			}
			return;
		}

		// RMB hold rescue targeting an OCCUPIED_ALIVE electric chair
		boolean useDown = mc.options.keyUse.isDown() && mc.screen == null;
		BlockPos aimedChair = null;
		if (useDown && mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
			BlockPos pos = bhr.getBlockPos();
			BlockState st = mc.level.getBlockState(pos);
			if (st.getBlock() instanceof ElectricChairBlock) {
				BlockPos base = ElectricChairBlock.getBasePos(pos, st);
				ChairInfo info = CHAIRS.get(base);
				if (info != null && info.occupancy == ChairOccupancy.OCCUPIED_ALIVE) {
					aimedChair = base;
				}
			}
		}

		if (aimedChair != null && !aimedChair.equals(holdingChairPos)) {
			holdingChairPos = aimedChair;
			ClientPlayNetworking.send(new HospitalPayloads.ChairRescueHoldPayload(aimedChair, true));
		} else if (aimedChair == null && holdingChairPos != null) {
			ClientPlayNetworking.send(new HospitalPayloads.ChairRescueHoldPayload(holdingChairPos, false));
			holdingChairPos = null;
		}
	}

	public static void resetOnDisconnect() {
		CHAIRS.clear();
		OCCUPIED_ALIVE_OCCUPANTS.clear();
		rescueActive = false;
		rescueProgressTicks = 0;
		holdingChairPos = null;
		prevSpaceDown = false;
		SkillCheckOverlay.clear();
		EyeTransitionOverlay.clear();
	}
}
