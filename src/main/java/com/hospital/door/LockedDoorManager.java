package com.hospital.door;

import com.hospital.HospitalMod;
import com.hospital.block.LockedDoorBlock;
import com.hospital.core.MatchState;
import com.hospital.core.NotificationService;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.objective.ObjectiveItemInstance;
import com.hospital.objective.SurvivorInventoryManager;
import com.hospital.sound.ModSounds;
import com.hospital.spawn.RoomCatalog;
import com.hospital.spawn.RoomDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Authoritative registry for locked room doors & linked zone doors (Basement W1+E1, Roof W3+E3).
 * Unlocking ANY door in a group permanently unlocks ALL doors in that group for the match,
 * turning them into ordinary instant-click doors for BOTH Survivors and Doctor.
 * Locked doors block Doctor too!
 */
public final class LockedDoorManager {
	private static final Map<BlockPos, DoorRecord> DOORS = new HashMap<>();
	private static final Map<String, List<BlockPos>> DOORS_BY_GROUP = new HashMap<>();
	private static final Set<String> LOCKED_GROUPS = new HashSet<>();
	private static final Set<BlockPos> INITIALIZED_THIS_MATCH = new HashSet<>();
	private static final Map<BlockPos, String> CATALOG_DOOR_GROUPS = buildCatalogDoorGroups();
	private static boolean matchActive = false;

	private LockedDoorManager() {
	}

	private static Map<BlockPos, String> buildCatalogDoorGroups() {
		Map<BlockPos, String> map = new HashMap<>();
		RoomCatalog catalog = RoomCatalog.createDefaultHospitalCatalog();
		for (RoomDefinition room : catalog.getRooms()) {
			for (RoomDefinition.Pos3 p : room.doorPositions()) {
				map.put(new BlockPos(p.x(), p.y(), p.z()), room.roomId());
			}
		}
		for (RoomCatalog.ZoneGate gate : catalog.getZoneGates()) {
			for (RoomDefinition.Pos3 p : gate.doorPositions()) {
				map.put(new BlockPos(p.x(), p.y(), p.z()), gate.groupId());
			}
		}
		return Map.copyOf(map);
	}

	/**
	 * Auto-recovers missing/blank door GroupIds from RoomCatalog coordinates
	 * (e.g., b1_04_storage_a at (-169, 1, 10) after map edits) without mutating map NBT.
	 */
	public static String resolveEffectiveGroupId(BlockPos pos, String rawGroupId) {
		if (rawGroupId != null && !rawGroupId.isBlank()) {
			return rawGroupId.trim();
		}
		if (pos == null) {
			return "";
		}
		return CATALOG_DOOR_GROUPS.getOrDefault(pos.immutable(), "");
	}

	/**
	 * Pure-Java lazy-load door initialization decision for headless tests & chunk-load handling.
	 */
	public static boolean needsLazyMatchInit(boolean isMatchActive, BlockPos pos, Set<BlockPos> initializedThisMatch) {
		return isMatchActive && pos != null && initializedThisMatch != null && !initializedThisMatch.contains(pos);
	}

	private static final class DoorRecord {
		final BlockPos lowerPos;
		final ServerLevel level;
		String groupId;

		DoorRecord(BlockPos lowerPos, ServerLevel level, String groupId) {
			this.lowerPos = lowerPos.immutable();
			this.level = level;
			this.groupId = groupId == null ? "" : groupId;
		}
	}

	public static void registerDoor(ServerLevel level, BlockPos pos, String groupId) {
		if (level == null || pos == null) {
			return;
		}
		BlockPos imm = pos.immutable();
		String effectiveGroup = resolveEffectiveGroupId(imm, groupId);
		DoorRecord existing = DOORS.get(imm);
		if (existing == null || existing.level != level) {
			if (existing != null) {
				removeFromGroup(existing.groupId, imm);
			}
			DOORS.put(imm, new DoorRecord(imm, level, effectiveGroup));
			addToGroup(effectiveGroup, imm);
		} else if (!existing.groupId.equals(effectiveGroup)) {
			removeFromGroup(existing.groupId, imm);
			existing.groupId = effectiveGroup;
			addToGroup(effectiveGroup, imm);
		}
		// Lazy chunk-load init: deterministically close & lock/unlock uninitialized doors when chunks load during ACTIVE
		if (needsLazyMatchInit(matchActive, imm, INITIALIZED_THIS_MATCH) && level.isLoaded(imm)) {
			boolean shouldLock = !effectiveGroup.isEmpty() && LOCKED_GROUPS.contains(effectiveGroup);
			setDoorState(level, imm, shouldLock, false);
			INITIALIZED_THIS_MATCH.add(imm);
		}
	}

	public static void unregisterDoor(BlockPos pos) {
		if (pos == null) {
			return;
		}
		DoorRecord removed = DOORS.remove(pos);
		if (removed != null) {
			removeFromGroup(removed.groupId, pos);
		}
	}

	private static void addToGroup(String groupId, BlockPos pos) {
		if (groupId == null || groupId.isEmpty()) {
			return;
		}
		List<BlockPos> list = DOORS_BY_GROUP.computeIfAbsent(groupId, k -> new ArrayList<>());
		if (!list.contains(pos)) {
			list.add(pos);
		}
	}

	private static void removeFromGroup(String groupId, BlockPos pos) {
		if (groupId == null || groupId.isEmpty()) {
			return;
		}
		List<BlockPos> list = DOORS_BY_GROUP.get(groupId);
		if (list != null) {
			list.remove(pos);
			if (list.isEmpty()) {
				DOORS_BY_GROUP.remove(groupId);
			}
		}
	}

	public static void applyLockedGroups(Set<String> lockedGroups) {
		matchActive = true;
		INITIALIZED_THIS_MATCH.clear();
		LOCKED_GROUPS.clear();
		if (lockedGroups != null) {
			LOCKED_GROUPS.addAll(lockedGroups);
		}
		for (DoorRecord rec : DOORS.values()) {
			if (!rec.level.isLoaded(rec.lowerPos)) {
				continue;
			}
			boolean shouldLock = !rec.groupId.isEmpty() && LOCKED_GROUPS.contains(rec.groupId);
			setDoorState(rec.level, rec.lowerPos, shouldLock, false);
			INITIALIZED_THIS_MATCH.add(rec.lowerPos);
		}
	}

	public static boolean isGroupLocked(String groupId) {
		return groupId != null && !groupId.isEmpty() && LOCKED_GROUPS.contains(groupId);
	}

	public static int getDoorCount() {
		return DOORS.size();
	}

	public static boolean handleDoorUse(ServerPlayer player, ServerLevel level, BlockPos clickedPos, BlockState state) {
		if (player == null || level == null || !(state.getBlock() instanceof LockedDoorBlock)) {
			return false;
		}
		BlockPos lowerPos = state.getValue(LockedDoorBlock.HALF) == DoubleBlockHalf.UPPER
				? clickedPos.below()
				: clickedPos;
		BlockState lowerState = level.getBlockState(lowerPos);
		if (!(lowerState.getBlock() instanceof LockedDoorBlock)) {
			return false;
		}

		// Outside ACTIVE match (LOBBY/creative building): toggle freely
		if (HospitalMod.getMatchManager().getState() != MatchState.ACTIVE) {
			boolean nextOpen = !lowerState.getValue(LockedDoorBlock.OPEN);
			setDoorState(level, lowerPos, lowerState.getValue(LockedDoorBlock.LOCKED), nextOpen);
			return true;
		}

		if (player.isSpectator() || !player.isAlive()) {
			return true;
		}
		PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(player.getUUID());
		PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(player.getUUID());
		if (role == PlayerRole.SPECTATOR || data.isInVent()) {
			return true;
		}
		if (role == PlayerRole.SURVIVOR) {
			SurvivorHealthState hs = data.getHealthState();
			if (hs != SurvivorHealthState.HEALTHY && hs != SurvivorHealthState.INJURED) {
				return true;
			}
		}

		// Unlocked door -> instant click open/close for BOTH Survivors and Doctor!
		if (!lowerState.getValue(LockedDoorBlock.LOCKED)) {
			boolean nextOpen = !lowerState.getValue(LockedDoorBlock.OPEN);
			setDoorState(level, lowerPos, false, nextOpen);
			level.playSound(null, lowerPos.getX() + 0.5, lowerPos.getY() + 1.0, lowerPos.getZ() + 0.5,
					ModSounds.ELEVATOR_DOOR, SoundSource.BLOCKS, 0.55f, nextOpen ? 1.15f : 0.9f);
			return true;
		}

		// Locked door -> Doctor CANNOT open or break locked doors
		if (role == PlayerRole.DOCTOR) {
			level.playSound(null, lowerPos.getX() + 0.5, lowerPos.getY() + 1.0, lowerPos.getZ() + 0.5,
					ModSounds.DOOR_LOCKED_RATTLE, SoundSource.BLOCKS, 0.7f, 0.8f);
			NotificationService.sendPrompt(player, "hospital.door.locked_generic");
			return true;
		}

		// Locked door -> Survivor checks 3-slot inventory for matching key
		DoorRecord rec = DOORS.get(lowerPos);
		String groupId = rec == null ? "" : rec.groupId;
		int slot = SurvivorInventoryManager.findSlotWithUnlockingKey(player.getUUID(), groupId);
		if (slot >= 0) {
			ObjectiveItemInstance key = SurvivorInventoryManager.getSlot(player.getUUID(), slot);
			if (HospitalMod.getConfig().consumeKeysOnUnlock && key != null) {
				SurvivorInventoryManager.consumeSlot(player, slot);
			}
			unlockGroup(groupId, lowerPos);
			level.playSound(null, lowerPos.getX() + 0.5, lowerPos.getY() + 1.0, lowerPos.getZ() + 0.5,
					ModSounds.DOOR_UNLOCK, SoundSource.BLOCKS, 0.85f, 1.0f);
			return true;
		}

		// Missing required key -> rattle & tell Survivor which key is needed
		level.playSound(null, lowerPos.getX() + 0.5, lowerPos.getY() + 1.0, lowerPos.getZ() + 0.5,
				ModSounds.DOOR_LOCKED_RATTLE, SoundSource.BLOCKS, 0.7f, 0.85f);
		if ("ZONE_BASEMENT".equals(groupId)) {
			NotificationService.sendPrompt(player, "hospital.door.requires_key", Component.translatable("item.hospital.key_basement"));
		} else if ("ZONE_ROOF".equals(groupId)) {
			NotificationService.sendPrompt(player, "hospital.door.requires_key", Component.translatable("item.hospital.key_roof"));
		} else if (!groupId.isEmpty()) {
			String roomKey = groupId.startsWith("room.") ? groupId : ("room.hospital." + shortenRoomKey(groupId));
			NotificationService.sendPrompt(player, "hospital.door.requires_key", Component.translatable(roomKey));
		} else {
			NotificationService.sendPrompt(player, "hospital.door.locked_generic");
		}
		return true;
	}

	private static String shortenRoomKey(String roomId) {
		int first = roomId.indexOf('_');
		if (first < 0) {
			return roomId;
		}
		int second = roomId.indexOf('_', first + 1);
		return second < 0 ? roomId : roomId.substring(0, second);
	}

	public static void unlockGroup(String groupId, BlockPos openImmediatelyPos) {
		if (groupId != null && !groupId.isEmpty()) {
			LOCKED_GROUPS.remove(groupId);
			List<BlockPos> list = DOORS_BY_GROUP.get(groupId);
			if (list != null) {
				for (BlockPos p : list) {
					DoorRecord r = DOORS.get(p);
					if (r != null && r.level.isLoaded(p)) {
						boolean open = openImmediatelyPos != null && p.equals(openImmediatelyPos);
						setDoorState(r.level, p, false, open);
					}
				}
			}
		} else if (openImmediatelyPos != null) {
			DoorRecord r = DOORS.get(openImmediatelyPos);
			if (r != null && r.level.isLoaded(openImmediatelyPos)) {
				setDoorState(r.level, openImmediatelyPos, false, true);
			}
		}
	}

	public static void unlockAll() {
		LOCKED_GROUPS.clear();
		for (DoorRecord r : DOORS.values()) {
			if (r.level.isLoaded(r.lowerPos)) {
				setDoorState(r.level, r.lowerPos, false, false);
			}
		}
	}

	public static void setDoorState(ServerLevel level, BlockPos lowerPos, boolean locked, boolean open) {
		BlockState lower = level.getBlockState(lowerPos);
		if (lower.getBlock() instanceof LockedDoorBlock) {
			level.setBlock(lowerPos, lower.setValue(LockedDoorBlock.LOCKED, locked).setValue(LockedDoorBlock.OPEN, open), Block.UPDATE_ALL);
		}
		BlockPos upperPos = lowerPos.above();
		BlockState upper = level.getBlockState(upperPos);
		if (upper.getBlock() instanceof LockedDoorBlock) {
			level.setBlock(upperPos, upper.setValue(LockedDoorBlock.LOCKED, locked).setValue(LockedDoorBlock.OPEN, open), Block.UPDATE_ALL);
		}
	}

	public static void resetAll(MinecraftServer server) {
		matchActive = false;
		INITIALIZED_THIS_MATCH.clear();
		LOCKED_GROUPS.clear();
		for (DoorRecord r : DOORS.values()) {
			if (r.level.isLoaded(r.lowerPos)) {
				setDoorState(r.level, r.lowerPos, false, false);
			}
		}
	}

	public static void clearServerState() {
		matchActive = false;
		INITIALIZED_THIS_MATCH.clear();
		DOORS.clear();
		DOORS_BY_GROUP.clear();
		LOCKED_GROUPS.clear();
	}
}
