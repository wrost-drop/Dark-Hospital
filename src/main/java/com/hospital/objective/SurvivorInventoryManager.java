package com.hospital.objective;

import com.hospital.HospitalMod;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.NotificationService;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.network.HospitalPayloads;
import com.hospital.sound.ModSounds;
import com.hospital.spawn.SpawnPlan;
import com.hospital.window.VaultManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Authoritative manager for Phase 5 flat ground objective items (zero vanilla ItemEntity physics)
 * and strict 3-slot Survivor inventories (completely decoupled from vanilla hotbar).
 */
public final class SurvivorInventoryManager {
	public static final int DEFAULT_SLOT_COUNT = 3;
	private static final Random RNG = new Random();

	private static final Map<UUID, ObjectiveItemInstance[]> INVENTORIES = new HashMap<>();
	private static final Map<UUID, Integer> SELECTED_SLOT = new HashMap<>();
	private static final Map<UUID, GroundItemRecord> GROUND_ITEMS = new HashMap<>();

	private SurvivorInventoryManager() {
	}

	public static final class GroundItemRecord {
		public final ObjectiveItemInstance item;
		public final ServerLevel level;
		public final double x;
		public final double y;
		public final double z;
		public final float yawDeg;

		GroundItemRecord(ObjectiveItemInstance item, ServerLevel level, double x, double y, double z, float yawDeg) {
			this.item = item;
			this.level = level;
			this.x = x;
			this.y = y;
			this.z = z;
			this.yawDeg = yawDeg;
		}

		HospitalPayloads.GroundItemNetEntry toNet() {
			return new HospitalPayloads.GroundItemNetEntry(
					this.item.instanceId(),
					this.item.type().getId(),
					this.item.targetRoomId(),
					this.item.displayKey(),
					this.item.displayArg(),
					this.x, this.y, this.z, this.yawDeg
			);
		}
	}

	public static int getMaxSlots() {
		HospitalConfig cfg = HospitalMod.getConfig();
		return cfg == null ? DEFAULT_SLOT_COUNT : Math.max(1, cfg.survivorMaxObjectiveItems);
	}

	private static ObjectiveItemInstance[] getOrCreateSlots(UUID playerId) {
		int cap = getMaxSlots();
		ObjectiveItemInstance[] slots = INVENTORIES.get(playerId);
		if (slots == null || slots.length != cap) {
			ObjectiveItemInstance[] next = new ObjectiveItemInstance[cap];
			if (slots != null) {
				System.arraycopy(slots, 0, next, 0, Math.min(slots.length, cap));
			}
			INVENTORIES.put(playerId, next);
			return next;
		}
		return slots;
	}

	public static int getSelectedSlot(UUID playerId) {
		int cap = getMaxSlots();
		int sel = SELECTED_SLOT.getOrDefault(playerId, 0);
		return Math.max(0, Math.min(cap - 1, sel));
	}

	public static void handleSelectSlot(ServerPlayer player, int slotIndex) {
		if (player == null) {
			return;
		}
		int clamped = Math.max(0, Math.min(getMaxSlots() - 1, slotIndex));
		SELECTED_SLOT.put(player.getUUID(), clamped);
		syncInventoryToPlayer(player);
	}

	public static boolean hasItem(UUID playerId, ObjectiveItemType type) {
		if (playerId == null || type == null) {
			return false;
		}
		ObjectiveItemInstance[] slots = INVENTORIES.get(playerId);
		if (slots == null) {
			return false;
		}
		for (ObjectiveItemInstance item : slots) {
			if (item != null && item.type() == type) {
				return true;
			}
		}
		return false;
	}

	public static int findSlotWithUnlockingKey(UUID playerId, String groupId) {
		ObjectiveItemInstance[] slots = INVENTORIES.get(playerId);
		if (slots == null || groupId == null) {
			return -1;
		}
		for (int i = 0; i < slots.length; i++) {
			if (slots[i] != null && slots[i].unlocksGroup(groupId)) {
				return i;
			}
		}
		return -1;
	}

	public static int findSlotWithType(UUID playerId, ObjectiveItemType type) {
		ObjectiveItemInstance[] slots = INVENTORIES.get(playerId);
		if (slots == null || type == null) {
			return -1;
		}
		for (int i = 0; i < slots.length; i++) {
			if (slots[i] != null && slots[i].type() == type) {
				return i;
			}
		}
		return -1;
	}

	public static ObjectiveItemInstance getSlot(UUID playerId, int slotIndex) {
		ObjectiveItemInstance[] slots = INVENTORIES.get(playerId);
		if (slots == null || slotIndex < 0 || slotIndex >= slots.length) {
			return null;
		}
		return slots[slotIndex];
	}

	public static boolean tryAddItem(ServerPlayer player, ObjectiveItemInstance item) {
		if (player == null || item == null) {
			return false;
		}
		ObjectiveItemInstance[] slots = getOrCreateSlots(player.getUUID());
		for (int i = 0; i < slots.length; i++) {
			if (slots[i] == null) {
				slots[i] = item;
				syncInventoryToPlayer(player);
				return true;
			}
		}
		return false;
	}

	public static ObjectiveItemInstance consumeSlot(ServerPlayer player, int slotIndex) {
		if (player == null) {
			return null;
		}
		ObjectiveItemInstance[] slots = INVENTORIES.get(player.getUUID());
		if (slots == null || slotIndex < 0 || slotIndex >= slots.length || slots[slotIndex] == null) {
			return null;
		}
		ObjectiveItemInstance removed = slots[slotIndex];
		slots[slotIndex] = null;
		syncInventoryToPlayer(player);
		return removed;
	}

	public static boolean consumeOneByType(ServerPlayer player, ObjectiveItemType type) {
		int slot = findSlotWithType(player.getUUID(), type);
		if (slot < 0) {
			return false;
		}
		consumeSlot(player, slot);
		return true;
	}

	public static int countOccupiedSlots(UUID playerId) {
		ObjectiveItemInstance[] slots = INVENTORIES.get(playerId);
		if (slots == null) {
			return 0;
		}
		int c = 0;
		for (ObjectiveItemInstance item : slots) {
			if (item != null) {
				c++;
			}
		}
		return c;
	}

	public static int countGroundItems() {
		return GROUND_ITEMS.size();
	}

	public static void spawnFromPlan(MinecraftServer server, ServerLevel level, SpawnPlan plan) {
		GROUND_ITEMS.clear();
		if (level == null || plan == null) {
			return;
		}
		java.util.Map<com.hospital.spawn.RoomDefinition.Pos3, Integer> sameCellCount = new HashMap<>();
		for (SpawnPlan.PlannedItem pi : plan.items()) {
			int idx = sameCellCount.getOrDefault(pi.pos(), 0);
			sameCellCount.put(pi.pos(), idx + 1);
			// Sub-block stagger when 2 keys share one verified open cell (stays well inside the 1x1 open tile!)
			double ox = (idx == 0) ? 0.0 : ((idx % 2 == 1) ? 0.24 : -0.24);
			double oz = (idx == 0) ? 0.0 : ((idx / 2 % 2 == 1) ? 0.22 : -0.18);
			float yaw = RNG.nextFloat() * 360.0f;
			GROUND_ITEMS.put(
					pi.item().instanceId(),
					new GroundItemRecord(pi.item(), level, pi.pos().x() + 0.5 + ox, pi.pos().y() + 0.03, pi.pos().z() + 0.5 + oz, yaw)
			);
		}
		broadcastAllGroundItems(server);
	}

	public static void spawnGroundItem(MinecraftServer server, ServerLevel level, ObjectiveItemInstance item, double x, double y, double z) {
		if (item == null || level == null) {
			return;
		}
		float yaw = RNG.nextFloat() * 360.0f;
		GroundItemRecord rec = new GroundItemRecord(item, level, x, y + 0.03, z, yaw);
		GROUND_ITEMS.put(item.instanceId(), rec);
		if (server != null) {
			HospitalPayloads.GroundItemDeltaPayload delta = new HospitalPayloads.GroundItemDeltaPayload(true, item.instanceId(), rec.toNet());
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				ServerPlayNetworking.send(p, delta);
			}
		}
	}

	public static void handlePickupRequest(ServerPlayer player, UUID instanceId) {
		if (player == null || instanceId == null || !player.isAlive() || player.isSpectator()) {
			return;
		}
		if (HospitalMod.getMatchManager().getState() != MatchState.ACTIVE) {
			return;
		}
		PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(player.getUUID());
		if (role != PlayerRole.SURVIVOR) {
			return; // Doctor can see items but NEVER pick up!
		}
		PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(player.getUUID());
		SurvivorHealthState hs = data.getHealthState();
		if (hs != SurvivorHealthState.HEALTHY && hs != SurvivorHealthState.INJURED) {
			return;
		}
		if (data.isInVent() || VaultManager.isVaulting(player.getUUID())) {
			return;
		}

		GroundItemRecord rec = GROUND_ITEMS.get(instanceId);
		if (rec == null || rec.level != player.serverLevel()) {
			return;
		}
		double maxReach = HospitalMod.getConfig().groundItemPickupReachBlocks + 0.85; // mild latency grace
		double dx = rec.x - player.getX();
		double dy = rec.y - (player.getY() + 0.7);
		double dz = rec.z - player.getZ();
		if (dx * dx + dy * dy + dz * dz > maxReach * maxReach) {
			return;
		}

		if (!tryAddItem(player, rec.item)) {
			NotificationService.sendPrompt(player, "hospital.inventory.full",
					countOccupiedSlots(player.getUUID()), getMaxSlots());
			return;
		}

		GROUND_ITEMS.remove(instanceId);
		player.serverLevel().playSound(null, rec.x, rec.y, rec.z,
				ModSounds.ITEM_PICKUP, SoundSource.PLAYERS, 0.7f, 1.05f);
		MinecraftServer server = player.getServer();
		if (server != null) {
			HospitalPayloads.GroundItemDeltaPayload delta = new HospitalPayloads.GroundItemDeltaPayload(false, instanceId, null);
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				ServerPlayNetworking.send(p, delta);
			}
		}
	}

	public static void handleDropRequest(ServerPlayer player, int slotIndex) {
		if (player == null || !player.isAlive() || player.isSpectator()) {
			return;
		}
		if (HospitalMod.getMatchManager().getState() != MatchState.ACTIVE) {
			return;
		}
		if (HospitalMod.getMatchManager().getRoleManager().getRole(player.getUUID()) != PlayerRole.SURVIVOR) {
			return;
		}
		PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(player.getUUID());
		SurvivorHealthState hs = data.getHealthState();
		if (hs != SurvivorHealthState.HEALTHY && hs != SurvivorHealthState.INJURED) {
			return;
		}
		if (data.isInVent()) {
			return;
		}
		ObjectiveItemInstance dropped = consumeSlot(player, slotIndex);
		if (dropped == null) {
			return;
		}
		Vec3 look = player.getLookAngle();
		double len = Math.hypot(look.x, look.z);
		double fx = len > 1e-4 ? look.x / len : 0.0;
		double fz = len > 1e-4 ? look.z / len : 1.0;
		double tx = player.getX() + fx * 0.65;
		double tz = player.getZ() + fz * 0.65;
		BlockPos probe = BlockPos.containing(tx, player.getY() + 0.1, tz);
		if (player.serverLevel().getBlockState(probe).isSolidRender(player.serverLevel(), probe)) {
			tx = player.getX();
			tz = player.getZ();
		}
		double fy = Math.floor(player.getY());
		spawnGroundItem(player.getServer(), player.serverLevel(), dropped, tx, fy, tz);
		player.serverLevel().playSound(null, tx, fy + 0.2, tz,
				ModSounds.ITEM_DROP, SoundSource.PLAYERS, 0.55f, 0.95f);
	}

	/**
	 * Drops all carried items on walkable floor tiles near a chair (used on DEATH, NOT while alive on chair!).
	 */
	public static void dropAllNear(MinecraftServer server, ServerLevel level, UUID playerId, BlockPos center) {
		ObjectiveItemInstance[] slots = INVENTORIES.remove(playerId);
		SELECTED_SLOT.remove(playerId);
		if (slots == null || level == null || center == null) {
			return;
		}
		int idx = 0;
		for (ObjectiveItemInstance item : slots) {
			if (item == null) {
				continue;
			}
			double angle = idx * 2.0943951023931953;
			double dist = 0.75 + (idx / 3) * 0.4;
			double tx = center.getX() + 0.5 + Math.cos(angle) * dist;
			double tz = center.getZ() + 0.5 + Math.sin(angle) * dist;
			BlockPos probe = BlockPos.containing(tx, center.getY(), tz);
			if (level.getBlockState(probe).isSolidRender(level, probe)) {
				tx = center.getX() + 0.5;
				tz = center.getZ() + 0.5;
			}
			spawnGroundItem(server, level, item, tx, center.getY(), tz);
			idx++;
		}
		if (server != null) {
			ServerPlayer p = server.getPlayerList().getPlayer(playerId);
			if (p != null) {
				syncInventoryToPlayer(p);
			}
		}
	}

	/**
	 * Softlock guard: drops any carried reusable tools, unused keys/keycards, or uninstalled parts/fuel
	 * at the escape threshold when a Survivor escapes, so remaining teammates can still finish.
	 */
	public static void dropAllAtEscapeThreshold(MinecraftServer server, ServerLevel level, UUID playerId, BlockPos dropPos) {
		dropAllNear(server, level, playerId, dropPos);
	}

	public static void dropAllAtPlayer(MinecraftServer server, ServerPlayer player) {
		if (player == null) {
			return;
		}
		dropAllNear(server, player.serverLevel(), player.getUUID(), player.blockPosition());
	}

	public static void syncInventoryToPlayer(ServerPlayer player) {
		if (player == null) {
			return;
		}
		ObjectiveItemInstance[] slots = getOrCreateSlots(player.getUUID());
		List<HospitalPayloads.InventorySlotNetEntry> list = new ArrayList<>(slots.length);
		for (ObjectiveItemInstance item : slots) {
			if (item == null) {
				list.add(HospitalPayloads.InventorySlotNetEntry.EMPTY);
			} else {
				list.add(new HospitalPayloads.InventorySlotNetEntry(
						true, item.instanceId(), item.type().getId(),
						item.targetRoomId(), item.displayKey(), item.displayArg()
				));
			}
		}
		ServerPlayNetworking.send(player, new HospitalPayloads.SyncInventoryPayload(getSelectedSlot(player.getUUID()), list));
	}

	public static void syncGroundItemsToPlayer(ServerPlayer player) {
		if (player == null) {
			return;
		}
		List<HospitalPayloads.GroundItemNetEntry> list = new ArrayList<>(GROUND_ITEMS.size());
		for (GroundItemRecord rec : GROUND_ITEMS.values()) {
			list.add(rec.toNet());
		}
		ServerPlayNetworking.send(player, new HospitalPayloads.SyncGroundItemsPayload(list));
	}

	public static void broadcastAllGroundItems(MinecraftServer server) {
		if (server == null) {
			return;
		}
		List<HospitalPayloads.GroundItemNetEntry> list = new ArrayList<>(GROUND_ITEMS.size());
		for (GroundItemRecord rec : GROUND_ITEMS.values()) {
			list.add(rec.toNet());
		}
		HospitalPayloads.SyncGroundItemsPayload payload = new HospitalPayloads.SyncGroundItemsPayload(list);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, payload);
		}
	}

	public static void resetAll(MinecraftServer server) {
		INVENTORIES.clear();
		SELECTED_SLOT.clear();
		GROUND_ITEMS.clear();
		if (server != null) {
			broadcastAllGroundItems(server);
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				syncInventoryToPlayer(p);
			}
		}
	}

	public static void clearServerState() {
		INVENTORIES.clear();
		SELECTED_SLOT.clear();
		GROUND_ITEMS.clear();
	}
}
