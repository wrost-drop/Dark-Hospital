package com.hospital.escape.solo;

import com.hospital.HospitalMod;
import com.hospital.block.ModBlocks;
import com.hospital.block.SoloEscapeWindowBlock;
import com.hospital.block.SoloHatchBlock;
import com.hospital.combat.CombatManager;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.NotificationService;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.doctor.DoctorAbilityManager;
import com.hospital.door.LockedDoorManager;
import com.hospital.network.HospitalPayloads;
import com.hospital.objective.SurvivorInventoryManager;
import com.hospital.pallet.PalletManager;
import com.hospital.sound.ModSounds;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Authoritative manager for the mutually exclusive 1v1 solo escape mechanic:
 * - Broken Window on F1 (5 unobstructed exterior windows)
 * - Hatch in B1/SEWER (22 corridor floor spots, placed directly on floor surface)
 * Zero through-wall aura (ExitAuraRegistry untouched) and zero spoiler notification.
 */
public final class SoloEscapeManager {
	private static final SoloEscapeStateMachine SM = new SoloEscapeStateMachine();
	private static final Random RNG = new Random();
	private static final Map<BlockPos, BlockState> SAVED_BLOCKS = new HashMap<>();
	private static final Set<BlockPos> ACTIVE_TARGET_CELLS = new HashSet<>();
	private static final Map<UUID, HoldSession> ACTIVE_HOLDS = new HashMap<>();

	private static ServerLevel activeLevel = null;
	private static BlockPos anchorPos = BlockPos.ZERO;
	private static Direction activeFacing = Direction.NORTH;
	private static SoloEscapeCatalog.WindowCandidate activeWindow = null;
	private static SoloEscapeCatalog.HatchCandidate activeHatch = null;

	private SoloEscapeManager() {
	}

	private static final class HoldSession {
		final UUID playerId;
		final PlayerRole role;
		final double startX;
		final double startZ;
		final int totalTicks;
		final String labelKey;
		int progressTicks = 0;

		HoldSession(UUID playerId, PlayerRole role, double startX, double startZ, int totalTicks, String labelKey) {
			this.playerId = playerId;
			this.role = role;
			this.startX = startX;
			this.startZ = startZ;
			this.totalTicks = Math.max(1, totalTicks);
			this.labelKey = labelKey;
		}
	}

	public static SoloEscapeStateMachine getStateMachine() {
		return SM;
	}

	public static void checkTrigger(MinecraftServer server, int totalSurvivors, int activeSurvivors, int onChairSurvivors) {
		if (server == null || !HospitalMod.getConfig().soloEscapeEnabled) {
			return;
		}
		if (!SM.shouldTrigger(HospitalMod.getMatchManager().getState(), totalSurvivors, activeSurvivors, onChairSurvivors)) {
			return;
		}
		boolean basementUnlocked = !LockedDoorManager.isGroupLocked("ZONE_BASEMENT");
		spawnRoute(server, basementUnlocked, SoloEscapeType.NONE);
	}

	public static void spawnRoute(MinecraftServer server, boolean basementUnlocked, SoloEscapeType forcedType) {
		if (server == null) {
			return;
		}
		restoreWorldBlocks();
		cancelAllHolds(server);

		ServerLevel overworld = server.overworld();
		SoloEscapeType chosen = SM.selectRoute(basementUnlocked, forcedType, RNG);
		activeLevel = overworld;

		if (chosen == SoloEscapeType.BROKEN_WINDOW) {
			List<SoloEscapeCatalog.WindowCandidate> pool = SoloEscapeCatalog.getWindowCandidates();
			SoloEscapeCatalog.WindowCandidate wc = pool.get(RNG.nextInt(pool.size()));
			activeWindow = wc;
			activeHatch = null;
			anchorPos = wc.anchorPos();
			activeFacing = wc.inwardFacing();

			for (BlockPos cell : wc.cells()) {
				if (overworld.isLoaded(cell)) {
					SAVED_BLOCKS.put(cell.immutable(), overworld.getBlockState(cell));
				}
				boolean isCenter = cell.equals(wc.anchorPos());
				BlockState placed = ModBlocks.SOLO_ESCAPE_WINDOW.defaultBlockState()
						.setValue(SoloEscapeWindowBlock.FACING, wc.inwardFacing())
						.setValue(SoloEscapeWindowBlock.BOARDED, false)
						.setValue(SoloEscapeWindowBlock.CENTER, isCenter);
				overworld.setBlock(cell, placed, Block.UPDATE_ALL);
				ACTIVE_TARGET_CELLS.add(cell.immutable());
			}
			SM.trigger(SoloEscapeType.BROKEN_WINDOW, wc.id());
			HospitalMod.LOGGER.info("Solo escape triggered: BROKEN_WINDOW spot={} anchor={}", wc.id(), wc.anchorPos());
		} else {
			List<SoloEscapeCatalog.HatchCandidate> pool = SoloEscapeCatalog.getHatchCandidates();
			SoloEscapeCatalog.HatchCandidate hc = pool.get(RNG.nextInt(pool.size()));
			activeHatch = hc;
			activeWindow = null;
			anchorPos = hc.feetPos();
			activeFacing = Direction.NORTH;

			if (overworld.isLoaded(hc.feetPos())) {
				SAVED_BLOCKS.put(hc.feetPos().immutable(), overworld.getBlockState(hc.feetPos()));
			}
			BlockState placed = ModBlocks.SOLO_HATCH.defaultBlockState()
					.setValue(SoloHatchBlock.FACING, Direction.NORTH)
					.setValue(SoloHatchBlock.OPEN, true);
			overworld.setBlock(hc.feetPos(), placed, Block.UPDATE_ALL);
			ACTIVE_TARGET_CELLS.add(hc.feetPos().immutable());
			SM.trigger(SoloEscapeType.HATCH, hc.id());
			HospitalMod.LOGGER.info("Solo escape triggered: HATCH spot={} zone={} pos={}", hc.id(), hc.zone(), hc.feetPos());
		}

		// Global notification & spawn chime without revealing route type or coordinates
		HospitalPayloads.GlobalSoundEventPayload snd =
				new HospitalPayloads.GlobalSoundEventPayload("solo_escape_spawn", 0.9f, 1.0f);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, snd);
		}
		NotificationService.broadcastGlobal(server, "hospital.notify.solo_escape_opened");
		broadcastState(server);
	}

	public static void handleHold(ServerPlayer player, BlockPos pos, boolean holding) {
		if (player == null || pos == null) {
			return;
		}
		UUID id = player.getUUID();
		if (!holding) {
			if (ACTIVE_HOLDS.remove(id) != null) {
				ServerPlayNetworking.send(player, new HospitalPayloads.SyncObjectiveProgressPayload(false, "", 0, 1));
			}
			return;
		}
		if (HospitalMod.getMatchManager().getState() != MatchState.ACTIVE
				|| SM.getPhase() != SoloEscapePhase.OPEN
				|| !player.isAlive()
				|| player.isSpectator()) {
			return;
		}
		if (activeLevel == null || activeLevel != player.serverLevel() || !ACTIVE_TARGET_CELLS.contains(pos)) {
			return;
		}
		if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 3.8 * 3.8) {
			return;
		}

		PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(id);
		HospitalConfig cfg = HospitalMod.getConfig();
		boolean isHatch = (SM.getActiveType() == SoloEscapeType.HATCH);

		if (role == PlayerRole.SURVIVOR) {
			PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(id);
			if (data.isInVent()
					|| (data.getHealthState() != SurvivorHealthState.HEALTHY
					&& data.getHealthState() != SurvivorHealthState.INJURED)) {
				return;
			}
			int ticks = HospitalConfig.secondsToTicks(cfg.soloEscapeSurvivorSeconds);
			String label = isHatch ? "hospital.solo_escape.progress_hatch_escape" : "hospital.solo_escape.progress_window_escape";
			ACTIVE_HOLDS.put(id, new HoldSession(id, role, player.getX(), player.getZ(), ticks, label));
			ServerPlayNetworking.send(player, new HospitalPayloads.SyncObjectiveProgressPayload(true, label, 0, ticks));
		} else if (role == PlayerRole.DOCTOR) {
			if (PalletManager.isDoctorLocked(id)
					|| CombatManager.isDoctorActionLocked(id)
					|| DoctorAbilityManager.isDoctorActionBlocked(id)) {
				return;
			}
			int ticks = HospitalConfig.secondsToTicks(cfg.soloEscapeDoctorCloseSeconds);
			String label = isHatch ? "hospital.solo_escape.progress_hatch_close" : "hospital.solo_escape.progress_window_board";
			ACTIVE_HOLDS.put(id, new HoldSession(id, role, player.getX(), player.getZ(), ticks, label));
			ServerPlayNetworking.send(player, new HospitalPayloads.SyncObjectiveProgressPayload(true, label, 0, ticks));
		}
	}

	public static void tick(MinecraftServer server) {
		if (ACTIVE_HOLDS.isEmpty()) {
			return;
		}
		if (SM.getPhase() != SoloEscapePhase.OPEN) {
			cancelAllHolds(server);
			return;
		}

		Iterator<Map.Entry<UUID, HoldSession>> it = ACTIVE_HOLDS.entrySet().iterator();
		while (it.hasNext()) {
			HoldSession h = it.next().getValue();
			ServerPlayer p = server.getPlayerList().getPlayer(h.playerId);
			boolean invalid = (p == null || !p.isAlive() || p.isSpectator()
					|| Math.hypot(p.getX() - h.startX, p.getZ() - h.startZ) > 0.75);
			if (!invalid && h.role == PlayerRole.SURVIVOR) {
				PlayerMatchData d = HospitalMod.getMatchManager().getRoleManager().getData(h.playerId);
				invalid = d.isInVent()
						|| (d.getHealthState() != SurvivorHealthState.HEALTHY
						&& d.getHealthState() != SurvivorHealthState.INJURED);
			} else if (!invalid && h.role == PlayerRole.DOCTOR) {
				invalid = PalletManager.isDoctorLocked(h.playerId)
						|| CombatManager.isDoctorActionLocked(h.playerId)
						|| DoctorAbilityManager.isDoctorActionBlocked(h.playerId);
			}
			if (invalid) {
				it.remove();
				if (p != null) {
					ServerPlayNetworking.send(p, new HospitalPayloads.SyncObjectiveProgressPayload(false, "", 0, 1));
				}
				continue;
			}
			h.progressTicks++;
			if (h.progressTicks >= h.totalTicks) {
				it.remove();
				ServerPlayNetworking.send(p, new HospitalPayloads.SyncObjectiveProgressPayload(false, "", 0, 1));
				if (h.role == PlayerRole.SURVIVOR) {
					completeSurvivorEscape(server, p);
				} else {
					completeDoctorClose(server);
				}
				return;
			} else if (h.progressTicks % 4 == 0) {
				ServerPlayNetworking.send(p, new HospitalPayloads.SyncObjectiveProgressPayload(
						true, h.labelKey, h.progressTicks, h.totalTicks));
			}
		}
	}

	private static void completeSurvivorEscape(MinecraftServer server, ServerPlayer p) {
		SoloEscapeType type = SM.getActiveType();
		if (!SM.escape()) {
			return;
		}
		cancelAllHolds(server);

		BlockPos dropPos = (type == SoloEscapeType.BROKEN_WINDOW && activeWindow != null)
				? activeWindow.dropBlockPos()
				: anchorPos;
		if (activeLevel != null) {
			SurvivorInventoryManager.dropAllAtEscapeThreshold(server, activeLevel, p.getUUID(), dropPos);
		}
		SoundEvent snd = (type == SoloEscapeType.HATCH) ? ModSounds.HATCH_ESCAPE : ModSounds.WINDOW_ESCAPE;
		p.serverLevel().playSound(null, anchorPos.getX() + 0.5, anchorPos.getY() + 0.5, anchorPos.getZ() + 0.5,
				snd, SoundSource.PLAYERS, 1.0f, 1.0f);

		PlayerMatchData d = HospitalMod.getMatchManager().getRoleManager().getData(p.getUUID());
		d.setEscapeRoute(type == SoloEscapeType.HATCH ? "HATCH" : "BROKEN_WINDOW");
		d.setHealthState(SurvivorHealthState.ESCAPED);
		p.setGameMode(GameType.SPECTATOR);
		broadcastState(server);
		HospitalMod.getMatchManager().getRoleManager().syncRosterToAll(server);
		HospitalMod.getMatchManager().checkAutoEndMatch(server);
	}

	private static void completeDoctorClose(MinecraftServer server) {
		SoloEscapeType type = SM.getActiveType();
		if (!SM.closeByDoctor()) {
			return;
		}
		cancelAllHolds(server);
		applyClosedBlockStates();
		if (activeLevel != null) {
			SoundEvent snd = (type == SoloEscapeType.HATCH) ? ModSounds.HATCH_CLOSE : ModSounds.WINDOW_BOARD;
			activeLevel.playSound(null, anchorPos.getX() + 0.5, anchorPos.getY() + 0.5, anchorPos.getZ() + 0.5,
					snd, SoundSource.BLOCKS, 1.0f, 0.9f);
		}
		NotificationService.broadcastGlobal(server, "hospital.notify.solo_escape_closed");
		broadcastState(server);
	}

	private static void applyClosedBlockStates() {
		if (activeLevel == null) {
			return;
		}
		if (SM.getActiveType() == SoloEscapeType.HATCH) {
			if (activeLevel.isLoaded(anchorPos)) {
				BlockState st = activeLevel.getBlockState(anchorPos);
				if (st.getBlock() instanceof SoloHatchBlock) {
					activeLevel.setBlock(anchorPos, st.setValue(SoloHatchBlock.OPEN, false), Block.UPDATE_ALL);
				}
			}
		} else if (SM.getActiveType() == SoloEscapeType.BROKEN_WINDOW) {
			for (BlockPos cell : ACTIVE_TARGET_CELLS) {
				if (activeLevel.isLoaded(cell)) {
					BlockState st = activeLevel.getBlockState(cell);
					if (st.getBlock() instanceof SoloEscapeWindowBlock) {
						activeLevel.setBlock(cell, st.setValue(SoloEscapeWindowBlock.BOARDED, true), Block.UPDATE_ALL);
					}
				}
			}
		}
	}

	public static String forceCommand(MinecraftServer server, String rawMode) {
		String mode = rawMode == null ? "random" : rawMode.toLowerCase(Locale.ROOT);
		return switch (mode) {
			case "random" -> {
				boolean unlocked = !LockedDoorManager.isGroupLocked("ZONE_BASEMENT");
				spawnRoute(server, unlocked, SoloEscapeType.NONE);
				yield SM.getActiveType().name() + " @ " + SM.getActiveSpotId() + " (" + anchorPos.toShortString() + ")";
			}
			case "window" -> {
				spawnRoute(server, true, SoloEscapeType.BROKEN_WINDOW);
				yield "BROKEN_WINDOW @ " + SM.getActiveSpotId() + " (" + anchorPos.toShortString() + ")";
			}
			case "hatch" -> {
				spawnRoute(server, true, SoloEscapeType.HATCH);
				yield "HATCH @ " + SM.getActiveSpotId() + " (" + anchorPos.toShortString() + ")";
			}
			case "close" -> {
				if (SM.getPhase() != SoloEscapePhase.OPEN) {
					yield "NOT_OPEN";
				}
				completeDoctorClose(server);
				yield "CLOSED";
			}
			case "reset" -> {
				resetAll(server);
				yield "RESET";
			}
			default -> "UNKNOWN_MODE";
		};
	}

	private static void cancelAllHolds(MinecraftServer server) {
		if (ACTIVE_HOLDS.isEmpty()) {
			return;
		}
		if (server != null) {
			for (UUID id : ACTIVE_HOLDS.keySet()) {
				ServerPlayer p = server.getPlayerList().getPlayer(id);
				if (p != null) {
					ServerPlayNetworking.send(p, new HospitalPayloads.SyncObjectiveProgressPayload(false, "", 0, 1));
				}
			}
		}
		ACTIVE_HOLDS.clear();
	}

	private static void restoreWorldBlocks() {
		if (activeLevel != null && !SAVED_BLOCKS.isEmpty()) {
			for (Map.Entry<BlockPos, BlockState> entry : SAVED_BLOCKS.entrySet()) {
				BlockPos pos = entry.getKey();
				if (activeLevel.isLoaded(pos)) {
					activeLevel.setBlock(pos, entry.getValue(), Block.UPDATE_ALL);
				}
			}
		}
		SAVED_BLOCKS.clear();
		ACTIVE_TARGET_CELLS.clear();
		activeWindow = null;
		activeHatch = null;
		anchorPos = BlockPos.ZERO;
		activeFacing = Direction.NORTH;
		activeLevel = null;
	}

	public static HospitalPayloads.SoloEscapeStatePayload buildPayload() {
		boolean open = (SM.getPhase() == SoloEscapePhase.OPEN);
		float radius = (float) HospitalMod.getConfig().soloEscapeAmbientRadiusBlocks;
		return new HospitalPayloads.SoloEscapeStatePayload(
				SM.getActiveType().name(),
				SM.getPhase().name(),
				open,
				open ? anchorPos : BlockPos.ZERO,
				activeFacing.getName(),
				radius
		);
	}

	public static void broadcastState(MinecraftServer server) {
		if (server == null) {
			return;
		}
		HospitalPayloads.SoloEscapeStatePayload payload = buildPayload();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, payload);
		}
	}

	public static void syncToPlayer(ServerPlayer p) {
		if (p != null) {
			ServerPlayNetworking.send(p, buildPayload());
		}
	}

	public static void onPlayerDisconnect(ServerPlayer p) {
		if (p != null) {
			ACTIVE_HOLDS.remove(p.getUUID());
		}
	}

	public static void resetAll(MinecraftServer server) {
		cancelAllHolds(server);
		restoreWorldBlocks();
		SM.reset();
		broadcastState(server);
	}

	public static void clearServerState() {
		ACTIVE_HOLDS.clear();
		restoreWorldBlocks();
		SM.reset();
	}
}
