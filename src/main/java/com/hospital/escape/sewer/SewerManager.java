package com.hospital.escape.sewer;

import com.hospital.HospitalMod;
import com.hospital.aura.ExitAuraRegistry;
import com.hospital.aura.ExitStatus;
import com.hospital.aura.ExitType;
import com.hospital.block.SewerBarrierBlock;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.NotificationService;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.escape.sewer.SewerStateMachine.InteractCheck;
import com.hospital.escape.sewer.SewerStateMachine.Stage;
import com.hospital.network.HospitalPayloads;
import com.hospital.objective.SurvivorInventoryManager;
import com.hospital.sound.ModSounds;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Authoritative manager for the reusable Sewer Escape (strict NEW order:
 * B1 Boards [Crowbar] -> B2 Metal Bar [Wire Cutters] -> B3 Hatch [Screwdriver]).
 * Tools are NOT consumed. Unlocking B3 sends a UI notification ONLY (per Q30).
 */
public final class SewerManager {
	private static final SewerStateMachine SM = new SewerStateMachine();
	private static final Map<BlockPos, BarrierRecord> BARRIERS = new HashMap<>();
	private static final Map<Stage, BlockPos> PRIMARY_BY_STAGE = new EnumMap<>(Stage.class);
	private static final Map<UUID, HoldSession> ACTIVE_HOLDS = new HashMap<>();

	private SewerManager() {
	}

	private static final class BarrierRecord {
		final BlockPos pos;
		final ServerLevel level;
		final Stage stage;

		BarrierRecord(BlockPos pos, ServerLevel level, Stage stage) {
			this.pos = pos.immutable();
			this.level = level;
			this.stage = stage;
		}
	}

	private static final class HoldSession {
		final UUID playerId;
		final BlockPos pos;
		final Stage stage;
		final double startX;
		final double startZ;
		final int totalTicks;
		int progressTicks = 0;

		HoldSession(UUID playerId, BlockPos pos, Stage stage, double startX, double startZ, int totalTicks) {
			this.playerId = playerId;
			this.pos = pos.immutable();
			this.stage = stage;
			this.startX = startX;
			this.startZ = startZ;
			this.totalTicks = Math.max(1, totalTicks);
		}
	}

	public static SewerStateMachine getStateMachine() {
		return SM;
	}

	public static void registerBarrier(ServerLevel level, BlockPos pos, Stage stage, boolean isCenter) {
		if (level == null || pos == null || stage == null) {
			return;
		}
		BlockPos imm = pos.immutable();
		BarrierRecord existing = BARRIERS.get(imm);
		if (existing == null || existing.level != level || existing.stage != stage) {
			BARRIERS.put(imm, new BarrierRecord(imm, level, stage));
		}
		if (isCenter) {
			PRIMARY_BY_STAGE.put(stage, imm);
		} else {
			PRIMARY_BY_STAGE.putIfAbsent(stage, imm);
		}
	}

	public static void unregisterBarrier(BlockPos pos) {
		if (pos != null) {
			BARRIERS.remove(pos);
		}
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
				|| !player.isAlive() || player.isSpectator()) {
			return;
		}
		if (HospitalMod.getMatchManager().getRoleManager().getRole(id) != PlayerRole.SURVIVOR) {
			return;
		}
		PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(id);
		if (data.getHealthState() != SurvivorHealthState.HEALTHY && data.getHealthState() != SurvivorHealthState.INJURED) {
			return;
		}
		if (data.isInVent()) {
			return;
		}
		BarrierRecord rec = BARRIERS.get(pos);
		if (rec == null) {
			BlockState st = player.serverLevel().getBlockState(pos);
			if (st.getBlock() instanceof SewerBarrierBlock) {
				registerBarrier(player.serverLevel(), pos,
						st.getValue(SewerBarrierBlock.STAGE).toStage(),
						st.getValue(SewerBarrierBlock.CENTER));
				rec = BARRIERS.get(pos);
			}
		}
		if (rec == null || rec.level != player.serverLevel()) {
			return;
		}
		if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 3.8 * 3.8) {
			return;
		}

		boolean hasTool = SurvivorInventoryManager.hasItem(id, rec.stage.getRequiredTool());
		InteractCheck check = SM.canInteract(rec.stage, hasTool);
		switch (check) {
			case ALREADY_CLEARED -> {
				return;
			}
			case OUT_OF_ORDER_NEED_BOARDS -> {
				NotificationService.sendPrompt(player, "hospital.sewer.need_boards");
				return;
			}
			case OUT_OF_ORDER_NEED_BAR -> {
				NotificationService.sendPrompt(player, "hospital.sewer.need_bar");
				return;
			}
			case MISSING_TOOL -> {
				NotificationService.sendPrompt(player, "hospital.sewer.missing_tool",
						net.minecraft.network.chat.Component.translatable(rec.stage.getRequiredTool().getTranslationKey()));
				return;
			}
			case OK -> {
				int ticks = HospitalConfig.secondsToTicks(HospitalMod.getConfig().sewerActionSeconds);
				ACTIVE_HOLDS.put(id, new HoldSession(id, pos, rec.stage, player.getX(), player.getZ(), ticks));
				ServerPlayNetworking.send(player, new HospitalPayloads.SyncObjectiveProgressPayload(
						true, progressLabel(rec.stage), 0, ticks));
			}
		}
	}

	private static String progressLabel(Stage stage) {
		return switch (stage) {
			case BOARDS -> "hospital.sewer.progress_boards";
			case METAL_BAR -> "hospital.sewer.progress_bar";
			case HATCH -> "hospital.sewer.progress_hatch";
		};
	}

	public static void tick(MinecraftServer server) {
		if (!ACTIVE_HOLDS.isEmpty()) {
			Iterator<Map.Entry<UUID, HoldSession>> it = ACTIVE_HOLDS.entrySet().iterator();
			while (it.hasNext()) {
				HoldSession h = it.next().getValue();
				ServerPlayer p = server.getPlayerList().getPlayer(h.playerId);
				PlayerMatchData hd = p == null ? null : HospitalMod.getMatchManager().getRoleManager().getData(h.playerId);
				boolean stateInvalid = hd == null || hd.isInVent()
						|| (hd.getHealthState() != SurvivorHealthState.HEALTHY && hd.getHealthState() != SurvivorHealthState.INJURED);
				if (p == null || !p.isAlive() || p.isSpectator() || stateInvalid
						|| Math.hypot(p.getX() - h.startX, p.getZ() - h.startZ) > 0.75
						|| !SurvivorInventoryManager.hasItem(h.playerId, h.stage.getRequiredTool())) {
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
					completeStage(server, p.serverLevel(), h.stage);
				} else if (h.progressTicks % 4 == 0) {
					ServerPlayNetworking.send(p, new HospitalPayloads.SyncObjectiveProgressPayload(
							true, progressLabel(h.stage), h.progressTicks, h.totalTicks));
				}
			}
		}

		// Reusable sewer escape trigger check (X <= -161.6, Sewer Y band, past cleared B3 into extended collector)
		if (SM.isExitOpen() && HospitalMod.getMatchManager().getState() == MatchState.ACTIVE) {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if (!p.isAlive() || p.isSpectator()) {
					continue;
				}
				PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(p.getUUID());
				if (p.getY() >= -6.5 && p.getY() <= -2.0 && p.getZ() >= 12.0 && p.getZ() <= 16.5) {
					if (role == PlayerRole.DOCTOR && p.getX() < -161.2) {
						// Doctor cannot pass the exit trigger!
						p.teleportTo(p.serverLevel(), -161.1, p.getY(), p.getZ(), p.getYRot(), p.getXRot());
					} else if (role == PlayerRole.SURVIVOR && p.getX() <= -161.6) {
						PlayerMatchData d = HospitalMod.getMatchManager().getRoleManager().getData(p.getUUID());
						if (d.getHealthState() == SurvivorHealthState.HEALTHY || d.getHealthState() == SurvivorHealthState.INJURED) {
							escapeSurvivor(server, p, d);
						}
					}
				}
			}
		}
	}

	private static void completeStage(MinecraftServer server, ServerLevel level, Stage stage) {
		boolean opened = SM.completeStage(stage);
		// Flip all barrier blocks belonging to this stage to CLEARED
		for (BarrierRecord r : BARRIERS.values()) {
			if (r.stage == stage && r.level.isLoaded(r.pos)) {
				BlockState st = r.level.getBlockState(r.pos);
				if (st.getBlock() instanceof SewerBarrierBlock) {
					r.level.setBlock(r.pos, st.setValue(SewerBarrierBlock.CLEARED, true), Block.UPDATE_ALL);
				}
			}
		}
		BlockPos soundPos = PRIMARY_BY_STAGE.getOrDefault(stage, BlockPos.containing(-156, -4, 14));
		SoundEvent snd = switch (stage) {
			case BOARDS -> ModSounds.SEWER_PRY_BOARDS;
			case METAL_BAR -> ModSounds.SEWER_CUT_BAR;
			case HATCH -> ModSounds.SEWER_UNSCREW_HATCH;
		};
		level.playSound(null, soundPos.getX() + 0.5, soundPos.getY() + 0.5, soundPos.getZ() + 0.5,
				snd, SoundSource.BLOCKS, 0.9f, 1.0f);

		if (opened) {
			// Q30: UI notification ONLY when sewer unlocks (no global sound!)
			NotificationService.broadcastGlobal(server, "hospital.notify.sewer_unlocked");
			updateExitAura(server, ExitStatus.READY);
		}
		broadcastState(server);
	}

	private static void escapeSurvivor(MinecraftServer server, ServerPlayer p, PlayerMatchData d) {
		// Softlock guard: drop tools/keys/parts at inner sewer threshold so others can still use/escape
		SurvivorInventoryManager.dropAllAtEscapeThreshold(server, p.serverLevel(), p.getUUID(), new BlockPos(-159, -5, 14));
		p.serverLevel().playSound(null, p.getX(), p.getY() + 1.0, p.getZ(),
				ModSounds.ELEVATOR_UNLOCK, SoundSource.PLAYERS, 0.9f, 1.25f);
		d.setEscapeRoute("SEWER");
		d.setHealthState(SurvivorHealthState.ESCAPED);
		p.setGameMode(GameType.SPECTATOR);
		HospitalMod.getMatchManager().getRoleManager().syncRosterToAll(server);
		HospitalMod.getMatchManager().checkAutoEndMatch(server);
	}

	public static void forceUnlockAll(MinecraftServer server) {
		SM.forceOpenAll();
		for (BarrierRecord r : BARRIERS.values()) {
			if (r.level.isLoaded(r.pos)) {
				BlockState st = r.level.getBlockState(r.pos);
				if (st.getBlock() instanceof SewerBarrierBlock) {
					r.level.setBlock(r.pos, st.setValue(SewerBarrierBlock.CLEARED, true), Block.UPDATE_ALL);
				}
			}
		}
		updateExitAura(server, ExitStatus.READY);
		broadcastState(server);
	}

	private static void updateExitAura(MinecraftServer server, ExitStatus status) {
		ExitAuraRegistry.setStatusByType(server, ExitType.SEWER, status);
	}

	public static void cancelHoldForPlayer(MinecraftServer server, UUID playerId) {
		if (playerId != null && ACTIVE_HOLDS.remove(playerId) != null && server != null) {
			ServerPlayer p = server.getPlayerList().getPlayer(playerId);
			if (p != null) {
				ServerPlayNetworking.send(p, new HospitalPayloads.SyncObjectiveProgressPayload(false, "", 0, 1));
			}
		}
	}

	public static void broadcastState(MinecraftServer server) {
		if (server == null) {
			return;
		}
		HospitalPayloads.SewerStatePayload payload = new HospitalPayloads.SewerStatePayload(
				SM.isBoardsCleared(), SM.isBarCleared(), SM.isHatchCleared()
		);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, payload);
		}
	}

	public static void syncToPlayer(ServerPlayer p) {
		ServerPlayNetworking.send(p, new HospitalPayloads.SewerStatePayload(
				SM.isBoardsCleared(), SM.isBarCleared(), SM.isHatchCleared()
		));
	}

	public static void onPlayerDisconnect(ServerPlayer p) {
		if (p != null) {
			ACTIVE_HOLDS.remove(p.getUUID());
		}
	}

	public static void resetAll(MinecraftServer server) {
		SM.reset();
		ACTIVE_HOLDS.clear();
		for (BarrierRecord r : BARRIERS.values()) {
			if (r.level.isLoaded(r.pos)) {
				BlockState st = r.level.getBlockState(r.pos);
				if (st.getBlock() instanceof SewerBarrierBlock) {
					r.level.setBlock(r.pos, st.setValue(SewerBarrierBlock.CLEARED, false), Block.UPDATE_ALL);
				}
			}
		}
		broadcastState(server);
	}

	public static void clearServerState() {
		SM.reset();
		BARRIERS.clear();
		PRIMARY_BY_STAGE.clear();
		ACTIVE_HOLDS.clear();
	}
}
