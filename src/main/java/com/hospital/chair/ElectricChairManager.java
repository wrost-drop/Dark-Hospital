package com.hospital.chair;

import com.hospital.HospitalMod;
import com.hospital.anim.HospitalAnimClips;
import com.hospital.anim.PlayerAnimBroadcaster;
import com.hospital.block.ElectricChairBlock;
import com.hospital.combat.CombatManager;
import com.hospital.combat.HealingManager;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.NotificationService;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.network.HospitalPayloads;
import com.hospital.window.VaultManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Authoritative manager for Electric Chairs:
 * - Same-floor nearest free selection (with adjacent-floor emergency fallback)
 * - Eyelid close (10t) -> mid-blink teleport -> hold (6t) -> open (12t)
 * - Stage 1 (90s) -> Stage 2 (90s + ~5s linear skill checks, -10s penalty on fail/miss)
 * - Rescue via 1.0s RMB hold -> INJURED + 5.0s invulnerability (healable immediately)
 * - Stage 3 (3rd placement or Stage 2 timeout) -> 2.0s execution placeholder -> Spectator
 *   -> chair stays OCCUPIED_CORPSE for 300s (5 min) -> DISSOLVING (2.0s) -> FREE
 */
public final class ElectricChairManager {
	public static final double RESCUE_REACH_BLOCKS = 2.25;
	public static final int EYE_CLOSE_TICKS = 8;
	public static final int TELEPORT_DELAY_TICKS = 14;
	public static final int EYE_HOLD_TICKS = 12;
	public static final int EYE_OPEN_TICKS = 12;
	public static final int EXEC_DURATION_TICKS = 40; // 2.0s placeholder

	private static final Random RNG = new Random();
	private static final Map<BlockPos, ChairRecord> CHAIRS = new HashMap<>();
	private static final Map<UUID, RescueSession> RESCUE_BY_RESCUER = new HashMap<>();
	private static int nextCheckId = 1;
	private static int serverTickCounter = 0;

	private ElectricChairManager() {
	}

	private static final class ChairRecord {
		final BlockPos basePos;
		final ServerLevel level;
		ChairOccupancy occupancy = ChairOccupancy.FREE;
		UUID occupantId = null;
		int stage = 0;
		int stageTimerTicks = 0;
		int corpseRemainingTicks = 0;
		int dissolveTicks = 0;
		int dissolveTotalTicks = 40;
		int teleportDelayTicks = 0;
		double preTeleportX = 0.0;
		double preTeleportZ = 0.0;
		int executionTicks = 0;
		boolean deathTransitionSent = false;
		int sparkTicks = 0;

		// Stage 2 skill check state
		int nextSkillCheckCooldown = 100;
		int activeCheckId = -1;
		int checkWarningTicks = 0;
		int checkSweepElapsed = 0;
		float checkZoneStart = 0.4f;
		float checkZoneWidth = SkillCheckManager.ZONE_WIDTH;
		boolean checkActive = false;
		boolean checkResolved = false;

		ChairRecord(BlockPos basePos, ServerLevel level) {
			this.basePos = basePos.immutable();
			this.level = level;
		}
	}

	private static final class RescueSession {
		final UUID rescuerId;
		final BlockPos chairPos;
		final double startX;
		final double startZ;
		final int totalTicks;
		int progressTicks = 0;
		int lastHeartbeatTick;

		RescueSession(UUID rescuerId, BlockPos chairPos, double sx, double sz, int totalTicks, int startTick) {
			this.rescuerId = rescuerId;
			this.chairPos = chairPos.immutable();
			this.startX = sx;
			this.startZ = sz;
			this.totalTicks = Math.max(1, totalTicks);
			this.lastHeartbeatTick = startTick;
		}
	}

	public static boolean isRescuing(UUID playerId) {
		return playerId != null && RESCUE_BY_RESCUER.containsKey(playerId);
	}

	public static void registerChair(ServerLevel level, BlockPos basePos) {
		BlockPos imm = basePos.immutable();
		ChairRecord existing = CHAIRS.get(imm);
		if (existing == null || existing.level != level) {
			CHAIRS.put(imm, new ChairRecord(imm, level));
		}
	}

	public static void unregisterChair(BlockPos basePos) {
		CHAIRS.remove(basePos);
	}

	public static void captureSurvivor(MinecraftServer server, ServerPlayer victim) {
		if (victim == null) {
			return;
		}
		VaultManager.cancelVault(victim);
		HealingManager.interruptForPlayer(server, victim.getUUID());
		cancelRescueForPlayer(server, victim.getUUID());

		PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(victim.getUUID());
		data.setPostHitBoostTicks(0);
		data.setDischargeSlowTicks(0);
		HospitalConfig cfg = HospitalMod.getConfig();

		int nextStage = Math.min(3, data.getChairStages() + 1);
		data.setChairStages(nextStage);

		List<ChairSelector.ChairCandidate> candidates = new ArrayList<>(CHAIRS.size());
		for (ChairRecord rec : CHAIRS.values()) {
			if (rec.level == victim.serverLevel()) {
				candidates.add(new ChairSelector.ChairCandidate(rec.basePos, rec.occupancy));
			}
		}
		BlockPos chosenPos = ChairSelector.selectChair(
				victim.getX(), victim.getY(), victim.getZ(), candidates, cfg
		);

		if (chosenPos == null) {
			// Edge case: zero free chairs anywhere on the map -> instant death without soft-locking
			HospitalMod.LOGGER.warn("No free Electric Chair available for {}; applying death directly.", victim.getScoreboardName());
			com.hospital.objective.SurvivorInventoryManager.dropAllAtPlayer(server, victim);
			ServerPlayNetworking.send(victim, new HospitalPayloads.EyeTransitionPayload(6, 10, 12, "TO_SPECTATOR"));
			victim.setGameMode(GameType.SPECTATOR);
			data.setHealthState(SurvivorHealthState.DEAD);
			data.setStageTimerTicks(0);
			PlayerAnimBroadcaster.clear(victim);
			CombatManager.syncHealthState(server, victim);
			HospitalMod.getMatchManager().checkAutoEndMatch(server);
			return;
		}

		ChairRecord chair = CHAIRS.get(chosenPos);
		chair.occupancy = ChairOccupancy.OCCUPIED_ALIVE;
		chair.occupantId = victim.getUUID();
		chair.stage = nextStage;
		chair.stageTimerTicks = HospitalConfig.secondsToTicks(cfg.chairStageSeconds);
		chair.teleportDelayTicks = TELEPORT_DELAY_TICKS;
		chair.preTeleportX = victim.getX();
		chair.preTeleportZ = victim.getZ();
		chair.executionTicks = 0;
		chair.deathTransitionSent = false;
		chair.sparkTicks = 0;
		chair.checkActive = false;
		chair.checkResolved = false;
		chair.nextSkillCheckCooldown = SkillCheckManager.nextIntervalTicks(RNG, cfg);

		data.setHealthState(SurvivorHealthState.ON_CHAIR);
		data.setPendingChairPos(chosenPos);
		data.setSeatedChairPos(chosenPos);
		data.setStageTimerTicks(chair.stageTimerTicks);
		data.setEyelidTeleportTicks(TELEPORT_DELAY_TICKS);
		data.setHealProgressTicks(0);

		ElectricChairBlock.setOccupancy(chair.level, chair.basePos, ChairOccupancy.OCCUPIED_ALIVE);
		ServerPlayNetworking.send(victim, new HospitalPayloads.EyeTransitionPayload(
				EYE_CLOSE_TICKS, EYE_HOLD_TICKS, EYE_OPEN_TICKS, "TO_CHAIR"
		));
		victim.setDeltaMovement(Vec3.ZERO);
		victim.hurtMarked = true;

		broadcastChairState(server, chair);
		CombatManager.syncHealthState(server, victim);
	}

	public static void handleRescueHold(ServerPlayer rescuer, BlockPos clickedPos, boolean holding) {
		if (rescuer == null || clickedPos == null) {
			return;
		}
		UUID id = rescuer.getUUID();
		MinecraftServer server = rescuer.getServer();
		if (server == null) {
			return;
		}
		if (!holding) {
			cancelRescueForPlayer(server, id);
			return;
		}
		int totalTicks = HospitalConfig.secondsToTicks(HospitalMod.getConfig().chairRescueSeconds);
		if (HospitalMod.getMatchManager().getState() != MatchState.ACTIVE
				|| rescuer.isSpectator() || !rescuer.isAlive()) {
			ServerPlayNetworking.send(rescuer, new HospitalPayloads.ChairRescueProgressPayload(clickedPos, false, 0, totalTicks));
			return;
		}

		ServerLevel level = rescuer.serverLevel();
		if (!level.isLoaded(clickedPos)) {
			ServerPlayNetworking.send(rescuer, new HospitalPayloads.ChairRescueProgressPayload(clickedPos, false, 0, totalTicks));
			return;
		}
		BlockState state = level.getBlockState(clickedPos);
		if (!(state.getBlock() instanceof ElectricChairBlock)) {
			ServerPlayNetworking.send(rescuer, new HospitalPayloads.ChairRescueProgressPayload(clickedPos, false, 0, totalTicks));
			return;
		}
		BlockPos basePos = ElectricChairBlock.getBasePos(clickedPos, state);

		// Keep-alive heartbeat for an existing rescue session on the same chair
		RescueSession existing = RESCUE_BY_RESCUER.get(id);
		if (existing != null) {
			if (existing.chairPos.equals(basePos)) {
				existing.lastHeartbeatTick = serverTickCounter;
				return;
			}
			cancelRescueForPlayer(server, id);
		}

		PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(id);
		if (role != PlayerRole.SURVIVOR) {
			ServerPlayNetworking.send(rescuer, new HospitalPayloads.ChairRescueProgressPayload(basePos, false, 0, totalTicks));
			return;
		}
		PlayerMatchData rData = HospitalMod.getMatchManager().getRoleManager().getData(id);
		if (rData.getHealthState() != SurvivorHealthState.HEALTHY && rData.getHealthState() != SurvivorHealthState.INJURED) {
			ServerPlayNetworking.send(rescuer, new HospitalPayloads.ChairRescueProgressPayload(basePos, false, 0, totalTicks));
			return;
		}
		if (VaultManager.isVaulting(id) || rData.isInVent()) {
			ServerPlayNetworking.send(rescuer, new HospitalPayloads.ChairRescueProgressPayload(basePos, false, 0, totalTicks));
			return;
		}

		ChairRecord chair = CHAIRS.get(basePos);
		if (chair == null || chair.occupancy != ChairOccupancy.OCCUPIED_ALIVE || chair.executionTicks > 0 || chair.teleportDelayTicks > 0) {
			ServerPlayNetworking.send(rescuer, new HospitalPayloads.ChairRescueProgressPayload(basePos, false, 0, totalTicks));
			return;
		}
		if (chair.occupantId == null || chair.occupantId.equals(id)) {
			ServerPlayNetworking.send(rescuer, new HospitalPayloads.ChairRescueProgressPayload(basePos, false, 0, totalTicks));
			return;
		}
		double dx = (basePos.getX() + 0.5) - rescuer.getX();
		double dz = (basePos.getZ() + 0.5) - rescuer.getZ();
		double reach = HospitalMod.getConfig().chairRescueReachBlocks;
		if (dx * dx + dz * dz > reach * reach) {
			ServerPlayNetworking.send(rescuer, new HospitalPayloads.ChairRescueProgressPayload(basePos, false, 0, totalTicks));
			return;
		}

		HealingManager.interruptForPlayer(server, id);
		RESCUE_BY_RESCUER.put(id, new RescueSession(id, basePos, rescuer.getX(), rescuer.getZ(), totalTicks, serverTickCounter));
		sendRescueProgress(server, chair, rescuer, 0, totalTicks, true);
		PlayerAnimBroadcaster.broadcast(rescuer, HospitalAnimClips.SURVIVOR_CHAIR_RESCUE_GIVE, totalTicks, false);
	}

	public static void handleSkillCheckInput(ServerPlayer player, int checkId, float clientProgress) {
		if (player == null) {
			return;
		}
		PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(player.getUUID());
		if (data.getHealthState() != SurvivorHealthState.ON_CHAIR || data.getSeatedChairPos() == null) {
			return;
		}
		ChairRecord chair = CHAIRS.get(data.getSeatedChairPos());
		if (chair == null || !chair.checkActive || chair.checkResolved || chair.activeCheckId != checkId) {
			return;
		}
		if (chair.checkWarningTicks > 0) {
			// Pressed during warning chime before sweep started -> fail
			resolveSkillCheck(player.getServer(), chair, player, false);
			return;
		}
		boolean success = SkillCheckManager.isHitSuccess(
				clientProgress, chair.checkZoneStart, chair.checkZoneWidth, HospitalMod.getConfig());
		resolveSkillCheck(player.getServer(), chair, player, success);
	}

	public static void tick(MinecraftServer server) {
		serverTickCounter++;
		HospitalConfig cfg = HospitalMod.getConfig();

		// 1. Tick chairs
		for (ChairRecord chair : CHAIRS.values()) {
			if (chair.sparkTicks > 0) {
				chair.sparkTicks--;
			}
			if (chair.occupancy == ChairOccupancy.OCCUPIED_ALIVE) {
				ServerPlayer victim = chair.occupantId == null ? null : server.getPlayerList().getPlayer(chair.occupantId);
				if (victim == null || !victim.isAlive()) {
					if (chair.occupantId != null) {
						PlayerMatchData missingData = HospitalMod.getMatchManager().getRoleManager().getData(chair.occupantId);
						missingData.setHealthState(SurvivorHealthState.DEAD);
						missingData.setSeatedChairPos(null);
						missingData.setPendingChairPos(null);
						missingData.setStageTimerTicks(0);
					}
					startCorpsePhase(server, chair, cfg);
					HospitalMod.getMatchManager().checkAutoEndMatch(server);
					continue;
				}
				PlayerMatchData vData = HospitalMod.getMatchManager().getRoleManager().getData(victim.getUUID());

				// Mid-blackout teleport delay (pins victim so they can't move before teleport)
				if (chair.teleportDelayTicks > 0) {
					pinOnPosition(victim, chair.preTeleportX, chair.preTeleportZ);
					chair.teleportDelayTicks--;
					vData.setEyelidTeleportTicks(chair.teleportDelayTicks);
					if (chair.teleportDelayTicks == 0) {
						teleportToChair(chair, victim);
						if (chair.stage >= 3) {
							startStage3Execution(server, chair, victim, vData, cfg);
						} else {
							broadcastChairState(server, chair);
						}
					}
					continue;
				}

				// Pin seated victim onto the chair seat
				pinOnChair(chair, victim);

				// Stage 3 execution shock placeholder (2.0s)
				if (chair.executionTicks > 0) {
					chair.executionTicks--;
					if (!chair.deathTransitionSent && chair.executionTicks <= EYE_CLOSE_TICKS) {
						chair.deathTransitionSent = true;
						ServerPlayNetworking.send(victim, new HospitalPayloads.EyeTransitionPayload(
								EYE_CLOSE_TICKS, 10, 12, "TO_SPECTATOR"
						));
					}
					if (chair.executionTicks % 4 == 0) {
						chair.level.sendParticles(
								ParticleTypes.ELECTRIC_SPARK,
								chair.basePos.getX() + 0.5, chair.basePos.getY() + 1.5, chair.basePos.getZ() + 0.5,
								10, 0.3, 0.4, 0.3, 0.08
						);
					}
					if (chair.executionTicks == 0) {
						finishExecution(server, chair, victim, vData, cfg);
					}
					continue;
				}

				// Stage 1 / Stage 2 countdown
				chair.stageTimerTicks = Math.max(0, chair.stageTimerTicks - 1);
				vData.setStageTimerTicks(chair.stageTimerTicks);

				// Stage 2 linear skill checks (~4-6s)
				if (chair.stage == 2) {
					tickSkillCheck(server, chair, victim, cfg);
				}

				if (chair.stageTimerTicks % 20 == 0) {
					broadcastChairState(server, chair);
					CombatManager.syncHealthState(server, victim);
				}

				if (chair.stageTimerTicks <= 0) {
					if (chair.stage == 1) {
						chair.stage = 2;
						chair.stageTimerTicks = HospitalConfig.secondsToTicks(cfg.chairStageSeconds);
						chair.nextSkillCheckCooldown = SkillCheckManager.nextIntervalTicks(RNG, cfg);
						vData.setChairStages(2);
						vData.setStageTimerTicks(chair.stageTimerTicks);
						chair.level.playSound(null, chair.basePos.getX() + 0.5, chair.basePos.getY() + 1.2, chair.basePos.getZ() + 0.5,
								SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8f, 0.6f);
						broadcastChairState(server, chair);
						CombatManager.syncHealthState(server, victim);
					} else {
						startStage3Execution(server, chair, victim, vData, cfg);
					}
				}
			} else if (chair.occupancy == ChairOccupancy.OCCUPIED_CORPSE) {
				chair.corpseRemainingTicks--;
				if (chair.corpseRemainingTicks <= 0) {
					chair.occupancy = ChairOccupancy.DISSOLVING;
					chair.dissolveTotalTicks = HospitalConfig.secondsToTicks(cfg.chairDissolveSeconds);
					chair.dissolveTicks = chair.dissolveTotalTicks;
					ElectricChairBlock.setOccupancy(chair.level, chair.basePos, ChairOccupancy.DISSOLVING);
					broadcastChairState(server, chair);
				}
			} else if (chair.occupancy == ChairOccupancy.DISSOLVING) {
				chair.dissolveTicks--;
				if (chair.dissolveTicks % 4 == 0) {
					chair.level.sendParticles(
							ParticleTypes.SMOKE,
							chair.basePos.getX() + 0.5, chair.basePos.getY() + 1.0, chair.basePos.getZ() + 0.5,
							6, 0.25, 0.45, 0.25, 0.02
					);
				}
				if (chair.dissolveTicks <= 0) {
					chair.occupancy = ChairOccupancy.FREE;
					chair.occupantId = null;
					chair.stage = 0;
					ElectricChairBlock.setOccupancy(chair.level, chair.basePos, ChairOccupancy.FREE);
					broadcastChairState(server, chair);
				}
			}
		}

		// 1b. Auto-execute all seated Survivors if zero free living Survivors remain
		if (HospitalMod.getMatchManager().getState() == MatchState.ACTIVE && cfg.autoExecuteWhenAllSurvivorsOnChair) {
			checkAllCapturedAutoExecution(server, cfg);
		}

		// 2. Tick active 1.0s RMB-hold rescues (with heartbeat safety check & continuous reach check)
		if (!RESCUE_BY_RESCUER.isEmpty()) {
			double maxReach = cfg.chairRescueReachBlocks + 0.35;
			double maxReachSq = maxReach * maxReach;
			Iterator<Map.Entry<UUID, RescueSession>> it = RESCUE_BY_RESCUER.entrySet().iterator();
			while (it.hasNext()) {
				RescueSession rs = it.next().getValue();
				ServerPlayer rescuer = server.getPlayerList().getPlayer(rs.rescuerId);
				ChairRecord chair = CHAIRS.get(rs.chairPos);
				if (rescuer == null || !rescuer.isAlive() || rescuer.isSpectator() || chair == null
						|| chair.occupancy != ChairOccupancy.OCCUPIED_ALIVE || chair.executionTicks > 0) {
					it.remove();
					if (rescuer != null && chair != null) {
						sendRescueProgress(server, chair, rescuer, 0, rs.totalTicks, false);
						PlayerAnimBroadcaster.clear(rescuer);
					}
					continue;
				}
				PlayerMatchData rData = HospitalMod.getMatchManager().getRoleManager().getData(rs.rescuerId);
				double moveDx = rescuer.getX() - rs.startX;
				double moveDz = rescuer.getZ() - rs.startZ;
				double chairDx = (rs.chairPos.getX() + 0.5) - rescuer.getX();
				double chairDz = (rs.chairPos.getZ() + 0.5) - rescuer.getZ();
				boolean heartbeatExpired = (serverTickCounter - rs.lastHeartbeatTick) > 10;
				boolean movedTooFar = (moveDx * moveDx + moveDz * moveDz) > (0.12 * 0.12);
				boolean outOfReach = (chairDx * chairDx + chairDz * chairDz) > maxReachSq;
				boolean stateInvalid = VaultManager.isVaulting(rs.rescuerId)
						|| rData.isInVent()
						|| (rData.getHealthState() != SurvivorHealthState.HEALTHY && rData.getHealthState() != SurvivorHealthState.INJURED);
				if (heartbeatExpired || movedTooFar || outOfReach || stateInvalid) {
					it.remove();
					sendRescueProgress(server, chair, rescuer, 0, rs.totalTicks, false);
					PlayerAnimBroadcaster.clear(rescuer);
					continue;
				}
				rs.progressTicks++;
				if (rs.progressTicks % 2 == 0) {
					sendRescueProgress(server, chair, rescuer, rs.progressTicks, rs.totalTicks, true);
				}
				if (rs.progressTicks >= rs.totalTicks) {
					it.remove();
					completeRescue(server, chair, rescuer, rs.totalTicks, cfg);
				}
			}
		}
	}

	private static void tickSkillCheck(MinecraftServer server, ChairRecord chair, ServerPlayer victim, HospitalConfig cfg) {
		if (!chair.checkActive) {
			chair.nextSkillCheckCooldown--;
			if (chair.nextSkillCheckCooldown <= 0) {
				chair.activeCheckId = nextCheckId++;
				chair.checkWarningTicks = SkillCheckManager.WARNING_TICKS;
				chair.checkSweepElapsed = 0;
				chair.checkZoneWidth = SkillCheckManager.zoneWidth(cfg);
				chair.checkZoneStart = SkillCheckManager.randomZoneStart(RNG, chair.checkZoneWidth);
				chair.checkActive = true;
				chair.checkResolved = false;
				int sweepTicks = SkillCheckManager.sweepTicks(cfg);
				ServerPlayNetworking.send(victim, new HospitalPayloads.SkillCheckStartPayload(
						chair.activeCheckId,
						SkillCheckManager.WARNING_TICKS,
						sweepTicks,
						chair.checkZoneStart,
						chair.checkZoneWidth
				));
				victim.serverLevel().playSound(null, victim.getX(), victim.getY() + 1.4, victim.getZ(),
						SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8f, 1.5f);
			}
			return;
		}
		if (chair.checkWarningTicks > 0) {
			chair.checkWarningTicks--;
			return;
		}
		chair.checkSweepElapsed++;
		if (chair.checkSweepElapsed >= SkillCheckManager.sweepTicks(cfg)) {
			resolveSkillCheck(server, chair, victim, false);
		}
	}

	private static void resolveSkillCheck(MinecraftServer server, ChairRecord chair, ServerPlayer victim, boolean success) {
		chair.checkActive = false;
		chair.checkResolved = true;
		HospitalConfig cfg = HospitalMod.getConfig();
		chair.nextSkillCheckCooldown = SkillCheckManager.nextIntervalTicks(RNG, cfg);

		if (!success) {
			chair.sparkTicks = 9;
			chair.stageTimerTicks = SkillCheckManager.applyFailPenalty(chair.stageTimerTicks, cfg);
			PlayerMatchData vData = HospitalMod.getMatchManager().getRoleManager().getData(victim.getUUID());
			vData.setStageTimerTicks(chair.stageTimerTicks);
			chair.level.playSound(null, chair.basePos.getX() + 0.5, chair.basePos.getY() + 1.3, chair.basePos.getZ() + 0.5,
					SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 0.65f, 1.6f);
			chair.level.sendParticles(
					ParticleTypes.ELECTRIC_SPARK,
					chair.basePos.getX() + 0.5, chair.basePos.getY() + 1.4, chair.basePos.getZ() + 0.5,
					16, 0.35, 0.4, 0.35, 0.1
			);
			PlayerAnimBroadcaster.broadcast(victim, HospitalAnimClips.SURVIVOR_CHAIR_SHOCK_FAIL, 9, false);
			NotificationService.sendPrompt(victim, "hospital.chair.skillcheck_failed");
		} else {
			chair.level.playSound(null, chair.basePos.getX() + 0.5, chair.basePos.getY() + 1.3, chair.basePos.getZ() + 0.5,
					SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5f, 1.6f);
		}
		ServerPlayNetworking.send(victim, new HospitalPayloads.SkillCheckResultPayload(
				chair.activeCheckId, success, chair.stageTimerTicks
		));
		broadcastChairState(server, chair);
		CombatManager.syncHealthState(server, victim);
	}

	public static boolean shouldTriggerAllCapturedExecution(Collection<SurvivorHealthState> survivorStates) {
		if (survivorStates == null || survivorStates.isEmpty()) {
			return false;
		}
		boolean anyOnChair = false;
		for (SurvivorHealthState state : survivorStates) {
			if (state == SurvivorHealthState.HEALTHY || state == SurvivorHealthState.INJURED) {
				return false;
			}
			if (state == SurvivorHealthState.ON_CHAIR) {
				anyOnChair = true;
			}
		}
		return anyOnChair;
	}

	private static void checkAllCapturedAutoExecution(MinecraftServer server, HospitalConfig cfg) {
		boolean anyPending = false;
		for (ChairRecord c : CHAIRS.values()) {
			if (c.occupancy == ChairOccupancy.OCCUPIED_ALIVE) {
				if (c.teleportDelayTicks > 0) {
					return; // Wait until the last captured victim completes blackout teleport onto their chair
				}
				if (c.executionTicks == 0) {
					anyPending = true;
				}
			}
		}
		if (!anyPending) {
			return;
		}
		List<SurvivorHealthState> states = new ArrayList<>();
		var roleMgr = HospitalMod.getMatchManager().getRoleManager();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (roleMgr.getRole(p.getUUID()) != PlayerRole.SURVIVOR) {
				continue;
			}
			SurvivorHealthState hs = roleMgr.getData(p.getUUID()).getHealthState();
			if ((!p.isAlive() || p.isSpectator()) && hs != SurvivorHealthState.ON_CHAIR) {
				states.add(SurvivorHealthState.DEAD);
			} else {
				states.add(hs);
			}
		}
		if (!shouldTriggerAllCapturedExecution(states)) {
			return;
		}
		boolean executedAny = false;
		for (ChairRecord c : CHAIRS.values()) {
			if (c.occupancy != ChairOccupancy.OCCUPIED_ALIVE || c.executionTicks > 0) {
				continue;
			}
			ServerPlayer victim = c.occupantId == null ? null : server.getPlayerList().getPlayer(c.occupantId);
			if (victim == null || !victim.isAlive()) {
				continue;
			}
			PlayerMatchData vData = roleMgr.getData(victim.getUUID());
			startStage3Execution(server, c, victim, vData, cfg);
			executedAny = true;
		}
		if (executedAny) {
			NotificationService.broadcastGlobal(server, "hospital.chair.all_captured");
		}
	}

	private static void startStage3Execution(
			MinecraftServer server,
			ChairRecord chair,
			ServerPlayer victim,
			PlayerMatchData vData,
			HospitalConfig cfg
	) {
		if (chair.checkActive) {
			ServerPlayNetworking.send(victim, new HospitalPayloads.SkillCheckResultPayload(chair.activeCheckId, false, 0));
		}
		chair.stage = 3;
		chair.stageTimerTicks = 0;
		chair.checkActive = false;
		chair.deathTransitionSent = false;
		chair.executionTicks = HospitalConfig.secondsToTicks(cfg.chairExecutionSeconds);
		vData.setChairStages(3);
		vData.setStageTimerTicks(0);
		chair.level.playSound(null, chair.basePos.getX() + 0.5, chair.basePos.getY() + 1.2, chair.basePos.getZ() + 0.5,
				SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 0.7f, 1.4f);
		PlayerAnimBroadcaster.broadcast(victim, HospitalAnimClips.SURVIVOR_CHAIR_DEATH, chair.executionTicks, false);
		broadcastChairState(server, chair);
		CombatManager.syncHealthState(server, victim);
	}

	private static void pinOnPosition(ServerPlayer player, double x, double z) {
		double dx = player.getX() - x;
		double dz = player.getZ() - z;
		if (dx * dx + dz * dz > 0.0025) {
			player.setPos(x, player.getY(), z);
			player.hurtMarked = true;
		}
		Vec3 vel = player.getDeltaMovement();
		if (vel.x != 0.0 || vel.z != 0.0 || vel.y > 0.0) {
			player.setDeltaMovement(0.0, Math.min(0.0, vel.y), 0.0);
			player.hasImpulse = true;
		}
	}

	private static void finishExecution(
			MinecraftServer server,
			ChairRecord chair,
			ServerPlayer victim,
			PlayerMatchData vData,
			HospitalConfig cfg
	) {
		// Phase 5: drop carried objective items near chair.basePos on DEATH (kept while alive on chair!)
		com.hospital.objective.SurvivorInventoryManager.dropAllNear(server, chair.level, victim.getUUID(), chair.basePos);
		vData.setHealthState(SurvivorHealthState.DEAD);
		HospitalMod.getMatchManager().checkAutoEndMatch(server);
		vData.setSeatedChairPos(null);
		vData.setPendingChairPos(null);
		vData.setStageTimerTicks(0);

		if (!chair.deathTransitionSent) {
			ServerPlayNetworking.send(victim, new HospitalPayloads.EyeTransitionPayload(8, 10, 12, "TO_SPECTATOR"));
		}
		chair.deathTransitionSent = false;
		victim.setGameMode(GameType.SPECTATOR);
		PlayerAnimBroadcaster.clear(victim);
		CombatManager.syncHealthState(server, victim);
		NotificationService.broadcastGlobal(server, "hospital.chair.player_died", victim.getScoreboardName());

		startCorpsePhase(server, chair, cfg);
	}

	private static void startCorpsePhase(MinecraftServer server, ChairRecord chair, HospitalConfig cfg) {
		chair.occupancy = ChairOccupancy.OCCUPIED_CORPSE;
		chair.corpseRemainingTicks = HospitalConfig.secondsToTicks(cfg.chairCorpseDurationSeconds);
		chair.dissolveTicks = 0;
		chair.checkActive = false;
		chair.executionTicks = 0;
		chair.deathTransitionSent = false;
		chair.sparkTicks = 0;
		ElectricChairBlock.setOccupancy(chair.level, chair.basePos, ChairOccupancy.OCCUPIED_CORPSE);
		broadcastChairState(server, chair);
	}

	private static void completeRescue(
			MinecraftServer server,
			ChairRecord chair,
			ServerPlayer rescuer,
			int totalTicks,
			HospitalConfig cfg
	) {
		ServerPlayer victim = chair.occupantId == null ? null : server.getPlayerList().getPlayer(chair.occupantId);
		sendRescueProgress(server, chair, rescuer, 0, totalTicks, false);
		PlayerAnimBroadcaster.clear(rescuer);

		if (chair.checkActive && victim != null) {
			ServerPlayNetworking.send(victim, new HospitalPayloads.SkillCheckResultPayload(chair.activeCheckId, true, 0));
		}
		chair.occupancy = ChairOccupancy.FREE;
		chair.occupantId = null;
		chair.stage = 0;
		chair.stageTimerTicks = 0;
		chair.deathTransitionSent = false;
		chair.sparkTicks = 0;
		chair.checkActive = false;
		ElectricChairBlock.setOccupancy(chair.level, chair.basePos, ChairOccupancy.FREE);
		broadcastChairState(server, chair);

		if (victim != null) {
			PlayerMatchData vData = HospitalMod.getMatchManager().getRoleManager().getData(victim.getUUID());
			vData.setHealthState(SurvivorHealthState.INJURED);
			vData.setSeatedChairPos(null);
			vData.setPendingChairPos(null);
			vData.setStageTimerTicks(0);
			vData.setInvulnerabilityTicks(HospitalConfig.secondsToTicks(cfg.postRescueInvulnerabilitySeconds));

			BlockState st = chair.level.getBlockState(chair.basePos);
			Direction facing = st.getBlock() instanceof ElectricChairBlock ? st.getValue(ElectricChairBlock.FACING) : Direction.NORTH;
			BlockPos frontPos = chair.basePos.relative(facing);
			double outX = frontPos.getX() + 0.5;
			double outY = chair.basePos.getY();
			double outZ = frontPos.getZ() + 0.5;
			BlockState frontState = chair.level.getBlockState(frontPos);
			BlockState frontAboveState = chair.level.getBlockState(frontPos.above());
			if (!frontState.getCollisionShape(chair.level, frontPos).isEmpty()
					|| !frontAboveState.getCollisionShape(chair.level, frontPos.above()).isEmpty()) {
				outX = chair.basePos.getX() + 0.5;
				outZ = chair.basePos.getZ() + 0.5;
			}
			victim.teleportTo(chair.level, outX, outY, outZ, facing.toYRot(), 0.0f);
			victim.setDeltaMovement(Vec3.ZERO);
			victim.hurtMarked = true;

			chair.level.playSound(null, outX, outY + 1.0, outZ,
					SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.85f, 1.15f);
			PlayerAnimBroadcaster.broadcast(victim, HospitalAnimClips.SURVIVOR_CHAIR_RESCUE_RECEIVE, 20, false);
			CombatManager.syncHealthState(server, victim);
		}
	}

	private static void teleportToChair(ChairRecord chair, ServerPlayer victim) {
		BlockState st = chair.level.getBlockState(chair.basePos);
		Direction facing = st.getBlock() instanceof ElectricChairBlock ? st.getValue(ElectricChairBlock.FACING) : Direction.NORTH;
		double sx = chair.basePos.getX() + 0.5;
		double sy = chair.basePos.getY() + 0.22;
		double sz = chair.basePos.getZ() + 0.5;
		victim.teleportTo(chair.level, sx, sy, sz, facing.toYRot(), 0.0f);
		victim.setDeltaMovement(Vec3.ZERO);
		victim.resetFallDistance();
		victim.hurtMarked = true;
	}

	private static void pinOnChair(ChairRecord chair, ServerPlayer victim) {
		double sx = chair.basePos.getX() + 0.5;
		double sy = chair.basePos.getY() + 0.22;
		double sz = chair.basePos.getZ() + 0.5;
		double dSq = victim.distanceToSqr(sx, sy, sz);
		if (dSq > 0.04) {
			victim.setPos(sx, sy, sz);
			victim.hurtMarked = true;
		}
		victim.setDeltaMovement(Vec3.ZERO);
		victim.resetFallDistance();
	}

	public static void cancelRescueForPlayer(MinecraftServer server, UUID playerId) {
		RescueSession rs = RESCUE_BY_RESCUER.remove(playerId);
		if (rs != null) {
			ChairRecord chair = CHAIRS.get(rs.chairPos);
			ServerPlayer rescuer = server.getPlayerList().getPlayer(playerId);
			if (chair != null && rescuer != null) {
				sendRescueProgress(server, chair, rescuer, 0, rs.totalTicks, false);
				PlayerAnimBroadcaster.clear(rescuer);
			}
		}
	}

	private static void sendRescueProgress(
			MinecraftServer server,
			ChairRecord chair,
			ServerPlayer rescuer,
			int progress,
			int total,
			boolean active
	) {
		HospitalPayloads.ChairRescueProgressPayload payload =
				new HospitalPayloads.ChairRescueProgressPayload(chair.basePos, active, progress, total);
		ServerPlayNetworking.send(rescuer, payload);
		if (chair.occupantId != null) {
			ServerPlayer victim = server.getPlayerList().getPlayer(chair.occupantId);
			if (victim != null) {
				ServerPlayNetworking.send(victim, payload);
			}
		}
	}

	private static void broadcastChairState(MinecraftServer server, ChairRecord chair) {
		boolean hasOcc = chair.occupantId != null;
		HospitalPayloads.ChairStateSyncPayload payload = new HospitalPayloads.ChairStateSyncPayload(
				chair.basePos,
				chair.occupancy.getSerializedName(),
				hasOcc,
				hasOcc ? chair.occupantId : new UUID(0L, 0L),
				chair.stage,
				chair.stageTimerTicks,
				chair.corpseRemainingTicks,
				chair.dissolveTicks,
				chair.dissolveTotalTicks,
				chair.sparkTicks,
				chair.executionTicks > 0
		);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, payload);
		}
	}

	public static void syncAllChairsToPlayer(ServerPlayer player) {
		for (ChairRecord chair : CHAIRS.values()) {
			boolean hasOcc = chair.occupantId != null;
			ServerPlayNetworking.send(player, new HospitalPayloads.ChairStateSyncPayload(
					chair.basePos,
					chair.occupancy.getSerializedName(),
					hasOcc,
					hasOcc ? chair.occupantId : new UUID(0L, 0L),
					chair.stage,
					chair.stageTimerTicks,
					chair.corpseRemainingTicks,
					chair.dissolveTicks,
					chair.dissolveTotalTicks,
					chair.sparkTicks,
					chair.executionTicks > 0
			));
		}
	}

	public static void clearServerState() {
		CHAIRS.clear();
		RESCUE_BY_RESCUER.clear();
	}

	public static void resetAll(MinecraftServer server) {
		RESCUE_BY_RESCUER.clear();
		for (ChairRecord chair : CHAIRS.values()) {
			chair.occupancy = ChairOccupancy.FREE;
			chair.occupantId = null;
			chair.stage = 0;
			chair.stageTimerTicks = 0;
			chair.corpseRemainingTicks = 0;
			chair.dissolveTicks = 0;
			chair.teleportDelayTicks = 0;
			chair.executionTicks = 0;
			chair.deathTransitionSent = false;
			chair.sparkTicks = 0;
			chair.checkActive = false;
			if (chair.level.isLoaded(chair.basePos)) {
				ElectricChairBlock.setOccupancy(chair.level, chair.basePos, ChairOccupancy.FREE);
			}
			broadcastChairState(server, chair);
		}
	}
}
