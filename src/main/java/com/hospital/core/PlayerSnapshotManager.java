package com.hospital.core;

import com.hospital.HospitalMod;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Stashes each player's GameType and vanilla Inventory at match start,
 * switches assigned SURVIVOR/DOCTOR players cleanly into ADVENTURE with empty hands
 * (preventing accidental block placement, vanilla Q drops, or useItemOn hijacking),
 * and restores everything identically on match stop/reset, disconnect, or server stop.
 */
public final class PlayerSnapshotManager {
	private record Snapshot(
			GameType gameMode,
			ItemStack[] main,
			ItemStack[] armor,
			ItemStack[] offhand
	) {
	}

	private static final Map<UUID, Snapshot> STASH = new HashMap<>();

	private PlayerSnapshotManager() {
	}

	public static void captureAndLockForMatch(MinecraftServer server, PlayerRoleManager roleManager) {
		if (server == null || roleManager == null) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			PlayerRole role = roleManager.getRole(player.getUUID());
			if (role != PlayerRole.SURVIVOR && role != PlayerRole.DOCTOR) {
				HospitalMod.LOGGER.debug("Skipping match lock for {} (role={})", player.getScoreboardName(), role);
				continue;
			}
			lockPlayerForMatch(player);
		}
	}

	/**
	 * Captures a player's pre-match state once and enforces ADVENTURE mode with cleared
	 * vanilla inventory/cursor and full hunger so Creative/blocks/Q-drops cannot leak into gameplay.
	 */
	public static void lockPlayerForMatch(ServerPlayer player) {
		if (player == null) {
			return;
		}
		GameType prevMode = player.gameMode.getGameModeForPlayer();
		capturePlayerIfAbsent(player);
		player.setGameMode(GameType.ADVENTURE);
		player.getInventory().clearContent();
		player.containerMenu.setCarried(ItemStack.EMPTY);
		player.getInventory().setChanged();
		player.inventoryMenu.broadcastChanges();
		player.containerMenu.broadcastChanges();
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(20.0f);
		player.getFoodData().setExhaustion(0.0f);
		HospitalMod.LOGGER.info("Locked {} for match ({} -> ADVENTURE, vanilla inventory cleared)",
				player.getScoreboardName(), prevMode);
	}

	public static void capturePlayerIfAbsent(ServerPlayer player) {
		if (player == null) {
			return;
		}
		UUID id = player.getUUID();
		if (STASH.containsKey(id)) {
			return;
		}
		Inventory inv = player.getInventory();
		ItemStack[] main = new ItemStack[inv.items.size()];
		for (int i = 0; i < main.length; i++) {
			main[i] = inv.items.get(i).copy();
		}
		ItemStack[] armor = new ItemStack[inv.armor.size()];
		for (int i = 0; i < armor.length; i++) {
			armor[i] = inv.armor.get(i).copy();
		}
		ItemStack[] offhand = new ItemStack[inv.offhand.size()];
		for (int i = 0; i < offhand.length; i++) {
			offhand[i] = inv.offhand.get(i).copy();
		}
		GameType mode = player.gameMode.getGameModeForPlayer();
		if (mode == GameType.SPECTATOR) {
			mode = GameType.ADVENTURE;
		}
		STASH.put(id, new Snapshot(mode, main, armor, offhand));
	}

	public static void restorePlayer(ServerPlayer player) {
		if (player == null) {
			return;
		}
		Snapshot snap = STASH.remove(player.getUUID());
		if (snap == null) {
			return;
		}
		Inventory inv = player.getInventory();
		inv.clearContent();
		for (int i = 0; i < Math.min(inv.items.size(), snap.main.length); i++) {
			inv.items.set(i, snap.main[i].copy());
		}
		for (int i = 0; i < Math.min(inv.armor.size(), snap.armor.length); i++) {
			inv.armor.set(i, snap.armor[i].copy());
		}
		for (int i = 0; i < Math.min(inv.offhand.size(), snap.offhand.length); i++) {
			inv.offhand.set(i, snap.offhand[i].copy());
		}
		inv.setChanged();
		player.containerMenu.broadcastChanges();
		player.setGameMode(snap.gameMode);
	}

	public static void restoreAll(MinecraftServer server) {
		if (server != null) {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				restorePlayer(player);
			}
		}
		STASH.clear();
	}

	public static boolean hasSnapshot(UUID id) {
		return id != null && STASH.containsKey(id);
	}

	public static void clearServerState() {
		STASH.clear();
	}
}
