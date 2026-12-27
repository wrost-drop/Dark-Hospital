package com.hospital.escape.elevator;

import com.hospital.HospitalMod;
import com.hospital.aura.ExitAuraRegistry;
import com.hospital.aura.ExitStatus;
import com.hospital.aura.ExitType;
import com.hospital.block.ElevatorDoorBlock;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.NotificationService;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.escape.elevator.ElevatorStateMachine.ArrivalEvent;
import com.hospital.escape.elevator.ElevatorStateMachine.Phase;
import com.hospital.escape.elevator.ElevatorStateMachine.Side;
import com.hospital.network.HospitalPayloads;
import com.hospital.objective.ObjectiveItemType;
import com.hospital.objective.SurvivorInventoryManager;
import com.hospital.sound.ModSounds;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Authoritative manager for Elevators (West & East), shared Power (T1 Fuse + T2 Board),
 * 10.0s bidirectional enclosed cabins (F2 <-> B1 Garage), and reusable Garage Gate escape.
 * Notifications strictly follow Q30:
 * - Power restored: LOUD GLOBAL SOUND ONLY (no UI banner).
 * - Elevator W/E unlocked: UI NOTIFICATION + LOUD GLOBAL SOUND.
 */
public final class ElevatorManager {
	private static final ElevatorStateMachine SM = new ElevatorStateMachine();

	// Cabin floor anchors (min X,Y,Z corner inside each 2x2 enclosed cabin)
	private static final BlockPos WEST_F2_CABIN = new BlockPos(-168, 19, -16);
	private static final BlockPos WEST_B1_CABIN = new BlockPos(-146, 1, -17);
	private static final BlockPos EAST_F2_CABIN = new BlockPos(-136, 19, -16);
	private static final BlockPos EAST_B1_CABIN = new BlockPos(-133, 1, -17);

	private static final Map<Side, Set<BlockPos>> WEST_EAST_F2_DOORS = new EnumMap<>(Side.class);
	private static final Map<Side, Set<BlockPos>> WEST_EAST_B1_DOORS = new EnumMap<>(Side.class);
	private static final Set<BlockPos> ELECTRICAL_PANELS = new HashSet<>();
	private static final Set<BlockPos> ELEVATOR_READERS = new HashSet<>();
	private static ServerLevel activeLevel = null;
	private static int syncTicker = 0;

	static {
		WEST_EAST_F2_DOORS.put(Side.WEST, new HashSet<>());
		WEST_EAST_F2_DOORS.put(Side.EAST, new HashSet<>());
		WEST_EAST_B1_DOORS.put(Side.WEST, new HashSet<>());
		WEST_EAST_B1_DOORS.put(Side.EAST, new HashSet<>());
	}

	private ElevatorManager() {
	}

	public static ElevatorStateMachine getStateMachine() {
		return SM;
	}

	public static void registerDoor(ServerLevel level, BlockPos pos, Side side, boolean isF2) {
		if (level == null || pos == null || side == null) {
			return;
		}
		if (activeLevel != level) {
			activeLevel = level;
		}
		(isF2 ? WEST_EAST_F2_DOORS : WEST_EAST_B1_DOORS).get(side).add(pos.immutable());
	}

	public static void unregisterDoor(BlockPos pos) {
		for (Set<BlockPos> set : WEST_EAST_F2_DOORS.values()) {
			set.remove(pos);
		}
		for (Set<BlockPos> set : WEST_EAST_B1_DOORS.values()) {
			set.remove(pos);
		}
	}

	public static void registerPanel(ServerLevel level, BlockPos pos) {
		if (level != null && pos != null) {
			activeLevel = level;
			ELECTRICAL_PANELS.add(pos.immutable());
		}
	}

	public static void registerReader(ServerLevel level, BlockPos pos) {
		if (level != null && pos != null) {
			activeLevel = level;
			ELEVATOR_READERS.add(pos.immutable());
		}
	}

	public static boolean handleElectricalPanelUse(ServerPlayer player, ServerLevel level, BlockPos pos, boolean isFusePanel) {
		if (player == null || level == null || HospitalMod.getMatchManager().getState() != MatchState.ACTIVE) {
			return false;
		}
		PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(player.getUUID());
		if (role != PlayerRole.SURVIVOR) {
			return true;
		}
		ObjectiveItemType needed = isFusePanel ? ObjectiveItemType.FUSE : ObjectiveItemType.CIRCUIT_BOARD;
		boolean already = isFusePanel ? SM.isFuseInserted() : SM.isBoardInserted();
		if (already) {
			return true;
		}
		if (!SurvivorInventoryManager.consumeOneByType(player, needed)) {
			NotificationService.sendPrompt(player, "hospital.elevator.need_part",
					net.minecraft.network.chat.Component.translatable(needed.getTranslationKey()));
			return true;
		}

		boolean powerJustOn = isFusePanel ? SM.insertFuse() : SM.insertBoard();
		level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
				ModSounds.ELEVATOR_UNLOCK, SoundSource.BLOCKS, 0.85f, 1.0f);

		MinecraftServer server = level.getServer();
		if (powerJustOn) {
			// Q30: LOUD GLOBAL SOUND ONLY — NO UI banner!
			broadcastGlobalSound(server, "power_restored", 1.0f, 0.85f);
		}
		broadcastState(server);
		return true;
	}

	public static boolean handleReaderUse(ServerPlayer player, ServerLevel level, BlockPos pos, Side side) {
		if (player == null || level == null || HospitalMod.getMatchManager().getState() != MatchState.ACTIVE) {
			return false;
		}
		if (HospitalMod.getMatchManager().getRoleManager().getRole(player.getUUID()) != PlayerRole.SURVIVOR) {
			return true;
		}
		if (!SM.isPowerRestored()) {
			NotificationService.sendPrompt(player, "hospital.elevator.no_power");
			level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
					ModSounds.DOOR_LOCKED_RATTLE, SoundSource.BLOCKS, 0.7f, 0.8f);
			return true;
		}
		if (SM.unit(side).isUnlocked()) {
			return true;
		}
		ObjectiveItemType neededCard = side == Side.WEST
				? ObjectiveItemType.KEYCARD_ELEVATOR_WEST
				: ObjectiveItemType.KEYCARD_ELEVATOR_EAST;
		if (!SurvivorInventoryManager.hasItem(player.getUUID(), neededCard)) {
			NotificationService.sendPrompt(player, "hospital.elevator.need_card",
					net.minecraft.network.chat.Component.translatable(neededCard.getTranslationKey()));
			level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
					ModSounds.DOOR_LOCKED_RATTLE, SoundSource.BLOCKS, 0.7f, 0.85f);
			return true;
		}
		if (HospitalMod.getConfig().consumeKeysOnUnlock) {
			SurvivorInventoryManager.consumeOneByType(player, neededCard);
		}
		if (SM.unlockElevator(side, true)) {
			MinecraftServer server = level.getServer();
			activeLevel = level;
			setDoorsOpen(level, side, true, true);
			setDoorsOpen(level, side, false, false);
			ExitType exitType = side == Side.WEST ? ExitType.ELEVATOR_WEST : ExitType.ELEVATOR_EAST;
			ExitAuraRegistry.setStatusByType(server, exitType, ExitStatus.READY);
			// Q30: UI notification + loud global sound!
			NotificationService.broadcastGlobal(server,
					side == Side.WEST ? "hospital.notify.elevator_west_unlocked" : "hospital.notify.elevator_east_unlocked");
			broadcastGlobalSound(server, "elevator_unlock", 1.0f, 1.0f);
			broadcastState(server);
		}
		return true;
	}

	public static boolean handleButtonUse(ServerPlayer player, ServerLevel level, BlockPos pos, Side side, boolean isF2, boolean isInterior) {
		if (player == null || level == null || HospitalMod.getMatchManager().getState() != MatchState.ACTIVE) {
			return false;
		}
		PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(player.getUUID());
		if (role != PlayerRole.SURVIVOR && role != PlayerRole.DOCTOR) {
			return true;
		}
		if (!SM.unit(side).isUnlocked()) {
			NotificationService.sendPrompt(player, "hospital.elevator.locked");
			return true;
		}
		if (SM.unit(side).isMoving()) {
			NotificationService.sendPrompt(player, "hospital.elevator.moving",
					Math.max(1, (int) Math.ceil(SM.unit(side).getRemainingTicks() / 20.0)));
			return true;
		}

		activeLevel = level;
		int travelTicks = HospitalConfig.secondsToTicks(HospitalMod.getConfig().elevatorTravelSeconds); // 200t = 10.0s

		if (isInterior) {
			// Interior Go Down / Go Up closes doors IMMEDIATELY (traps everyone inside cabin, incl. Doctor!)
			boolean targetF2 = !isF2;
			if (SM.startRide(side, targetF2, travelTicks)) {
				setDoorsOpen(level, side, true, false);
				setDoorsOpen(level, side, false, false);
				level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
						ModSounds.ELEVATOR_DOOR, SoundSource.BLOCKS, 0.85f, 0.85f);
				level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
						ModSounds.ELEVATOR_MOVE_LOOP, SoundSource.BLOCKS, 0.75f, 0.75f);
				broadcastState(level.getServer());
			}
		} else {
			// Exterior call button: if idle here -> open doors; if idle at other floor -> send empty cabin
			if (SM.unit(side).isIdleAt(isF2)) {
				setDoorsOpen(level, side, isF2, true);
				level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
						ModSounds.ELEVATOR_DOOR, SoundSource.BLOCKS, 0.8f, 1.05f);
			} else if (SM.startRide(side, isF2, travelTicks)) {
				setDoorsOpen(level, side, true, false);
				setDoorsOpen(level, side, false, false);
				level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
						ModSounds.ELEVATOR_MOVE_LOOP, SoundSource.BLOCKS, 0.65f, 0.85f);
				broadcastState(level.getServer());
			}
		}
		return true;
	}

	public static void tick(MinecraftServer server) {
		if (HospitalMod.getMatchManager().getState() != MatchState.ACTIVE) {
			return;
		}
		boolean changed = false;
		for (Side side : Side.values()) {
			ArrivalEvent ev = SM.tickSide(side);
			if (ev != null) {
				onArrival(server, side, ev.arrivedAtF2());
				changed = true;
			}
		}

		// Garage Gate G (-139, 1, -19, 6x2 opening, X: -142..-136, Z <= -19)
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!p.isAlive() || p.isSpectator()) {
				continue;
			}
			if (p.getY() >= 0.0 && p.getY() <= 4.5 && p.getX() >= -143.5 && p.getX() <= -134.5) {
				PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(p.getUUID());
				if (role == PlayerRole.DOCTOR && p.getZ() < -18.35) {
					// Hard server-side clamp backup so Doctor can never glitch/lunge past Garage gate
					p.teleportTo(p.serverLevel(), p.getX(), p.getY(), -18.30, p.getYRot(), p.getXRot());
					p.setDeltaMovement(Vec3.ZERO);
				} else if (role == PlayerRole.SURVIVOR && p.getZ() <= -19.25) {
					PlayerMatchData d = HospitalMod.getMatchManager().getRoleManager().getData(p.getUUID());
					if (d.getHealthState() == SurvivorHealthState.HEALTHY || d.getHealthState() == SurvivorHealthState.INJURED) {
						escapeViaGarage(server, p, d);
					}
				}
			}
		}

		syncTicker++;
		if (changed || (syncTicker % 10 == 0 && (SM.unit(Side.WEST).isMoving() || SM.unit(Side.EAST).isMoving()))) {
			broadcastState(server);
		}
	}

	public static AABB buildCabinBox(BlockPos anchor) {
		return new AABB(
				anchor.getX() - 0.05, anchor.getY() - 0.25, anchor.getZ() - 0.05,
				anchor.getX() + 2.05, anchor.getY() + 3.2, anchor.getZ() + 2.05
		);
	}

	private static void onArrival(MinecraftServer server, Side side, boolean arrivedAtF2) {
		BlockPos fromAnchor = cabinAnchor(side, !arrivedAtF2);
		BlockPos toAnchor = cabinAnchor(side, arrivedAtF2);
		AABB cabinBox = buildCabinBox(fromAnchor);
		// Atomically teleport ALL living players inside the departing 2x2 cabin to safe interior offset in destination
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!p.isAlive() || p.isSpectator() || !cabinBox.contains(p.position())) {
				continue;
			}
			double dx = Math.max(0.35, Math.min(1.65, p.getX() - fromAnchor.getX()));
			double dy = Math.max(0.0, Math.min(1.5, p.getY() - fromAnchor.getY()));
			double dz = Math.max(0.35, Math.min(1.65, p.getZ() - fromAnchor.getZ()));
			double destX = toAnchor.getX() + dx;
			double destY = toAnchor.getY() + dy;
			double destZ = toAnchor.getZ() + dz;
			p.teleportTo(p.serverLevel(), destX, destY, destZ, p.getYRot(), p.getXRot());
			com.hospital.combat.CombatManager.reanchorHitLock(p.getUUID(), destX, destZ);
			com.hospital.pallet.PalletManager.reanchorDoctorLock(p.getUUID(), destX, destZ);
			p.setDeltaMovement(Vec3.ZERO);
			p.hurtMarked = true;
		}
		if (activeLevel != null) {
			setDoorsOpen(activeLevel, side, arrivedAtF2, true);
			setDoorsOpen(activeLevel, side, !arrivedAtF2, false);
			activeLevel.playSound(null, toAnchor.getX() + 1.0, toAnchor.getY() + 1.0, toAnchor.getZ() + 1.0,
					ModSounds.ELEVATOR_DOOR, SoundSource.BLOCKS, 0.85f, 1.05f);
		}
	}

	public static BlockPos cabinAnchor(Side side, boolean f2) {
		if (side == Side.WEST) {
			return f2 ? WEST_F2_CABIN : WEST_B1_CABIN;
		}
		return f2 ? EAST_F2_CABIN : EAST_B1_CABIN;
	}

	private static void setDoorsOpen(ServerLevel level, Side side, boolean isF2, boolean open) {
		Set<BlockPos> set = (isF2 ? WEST_EAST_F2_DOORS : WEST_EAST_B1_DOORS).get(side);
		for (BlockPos p : set) {
			if (level.isLoaded(p)) {
				BlockState st = level.getBlockState(p);
				if (st.getBlock() instanceof ElevatorDoorBlock) {
					level.setBlock(p, st.setValue(ElevatorDoorBlock.OPEN, open), Block.UPDATE_ALL);
				}
			}
		}
	}

	private static void escapeViaGarage(MinecraftServer server, ServerPlayer p, PlayerMatchData d) {
		SurvivorInventoryManager.dropAllAtEscapeThreshold(server, p.serverLevel(), p.getUUID(), new BlockPos(-139, 1, -17));
		d.setEscapeRoute("ELEVATOR");
		d.setHealthState(SurvivorHealthState.ESCAPED);
		p.setGameMode(GameType.SPECTATOR);
		HospitalMod.getMatchManager().getRoleManager().syncRosterToAll(server);
		HospitalMod.getMatchManager().checkAutoEndMatch(server);
	}

	private static void broadcastGlobalSound(MinecraftServer server, String soundId, float vol, float pitch) {
		HospitalPayloads.GlobalSoundEventPayload payload = new HospitalPayloads.GlobalSoundEventPayload(soundId, vol, pitch);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, payload);
		}
	}

	public static void forceUnlockAll(MinecraftServer server) {
		SM.forceUnlockAll();
		if (activeLevel != null) {
			setDoorsOpen(activeLevel, Side.WEST, true, true);
			setDoorsOpen(activeLevel, Side.EAST, true, true);
		}
		ExitAuraRegistry.setStatusByType(server, ExitType.ELEVATOR_WEST, ExitStatus.READY);
		ExitAuraRegistry.setStatusByType(server, ExitType.ELEVATOR_EAST, ExitStatus.READY);
		broadcastState(server);
	}

	public static void broadcastState(MinecraftServer server) {
		if (server == null) {
			return;
		}
		HospitalPayloads.ElevatorStatePayload payload = buildPayload();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, payload);
		}
	}

	public static void syncToPlayer(ServerPlayer p) {
		ServerPlayNetworking.send(p, buildPayload());
	}

	private static HospitalPayloads.ElevatorStatePayload buildPayload() {
		return new HospitalPayloads.ElevatorStatePayload(
				SM.isPowerRestored(),
				SM.isFuseInserted(),
				SM.isBoardInserted(),
				SM.unit(Side.WEST).isUnlocked(),
				SM.unit(Side.WEST).getPhase().name(),
				SM.unit(Side.WEST).getRemainingTicks(),
				SM.unit(Side.EAST).isUnlocked(),
				SM.unit(Side.EAST).getPhase().name(),
				SM.unit(Side.EAST).getRemainingTicks()
		);
	}

	public static void resetAll(MinecraftServer server) {
		SM.reset();
		if (activeLevel != null) {
			for (Side s : Side.values()) {
				setDoorsOpen(activeLevel, s, true, false);
				setDoorsOpen(activeLevel, s, false, false);
			}
			for (BlockPos p : ELECTRICAL_PANELS) {
				if (activeLevel.isLoaded(p)) {
					BlockState st = activeLevel.getBlockState(p);
					if (st.getBlock() instanceof com.hospital.block.ElectricalPanelBlock
							&& st.getValue(com.hospital.block.ElectricalPanelBlock.ACTIVATED)) {
						activeLevel.setBlock(p, st.setValue(com.hospital.block.ElectricalPanelBlock.ACTIVATED, false), Block.UPDATE_ALL);
					}
				}
			}
			for (BlockPos p : ELEVATOR_READERS) {
				if (activeLevel.isLoaded(p)) {
					BlockState st = activeLevel.getBlockState(p);
					if (st.getBlock() instanceof com.hospital.block.ElevatorReaderBlock
							&& st.getValue(com.hospital.block.ElevatorReaderBlock.UNLOCKED)) {
						activeLevel.setBlock(p, st.setValue(com.hospital.block.ElevatorReaderBlock.UNLOCKED, false), Block.UPDATE_ALL);
					}
				}
			}
		}
		broadcastState(server);
	}

	public static void clearServerState() {
		SM.reset();
		for (Set<BlockPos> set : WEST_EAST_F2_DOORS.values()) {
			set.clear();
		}
		for (Set<BlockPos> set : WEST_EAST_B1_DOORS.values()) {
			set.clear();
		}
		ELECTRICAL_PANELS.clear();
		ELEVATOR_READERS.clear();
		activeLevel = null;
	}
}
