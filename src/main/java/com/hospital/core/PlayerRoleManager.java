package com.hospital.core;

import com.hospital.item.ModItems;
import com.hospital.network.HospitalPayloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerRoleManager {
	private final Map<UUID, PlayerMatchData> playerData = new ConcurrentHashMap<>();

	public PlayerMatchData getData(UUID playerId) {
		return this.playerData.computeIfAbsent(playerId, id -> new PlayerMatchData());
	}

	public PlayerRole getRole(UUID playerId) {
		return getData(playerId).getRole();
	}

	public void setRole(ServerPlayer player, PlayerRole role, MatchState matchState) {
		PlayerMatchData data = getData(player.getUUID());
		data.setRole(role);
		if (matchState == MatchState.ACTIVE) {
			if (role == PlayerRole.SURVIVOR || role == PlayerRole.DOCTOR) {
				PlayerSnapshotManager.lockPlayerForMatch(player);
			} else {
				PlayerSnapshotManager.restorePlayer(player);
			}
		}
		syncToClient(player, matchState);
		MinecraftServer server = player.getServer();
		if (server != null) {
			syncRosterToAll(server);
		}
	}

	public void syncRosterToAll(MinecraftServer server) {
		syncRosterToAllExcept(server, null);
	}

	public void syncRosterToAllExcept(MinecraftServer server, UUID excludedId) {
		if (server == null) {
			return;
		}
		HospitalPayloads.SyncRosterPayload payload = buildRosterPayload(server, excludedId);
		for (ServerPlayer recipient : server.getPlayerList().getPlayers()) {
			if (excludedId == null || !recipient.getUUID().equals(excludedId)) {
				ServerPlayNetworking.send(recipient, payload);
			}
		}
	}

	private HospitalPayloads.SyncRosterPayload buildRosterPayload(MinecraftServer server, UUID excludedId) {
		int healTotal = com.hospital.config.HospitalConfig.secondsToTicks(
				com.hospital.HospitalMod.getConfig().healDurationSeconds);
		List<HospitalPayloads.RosterEntry> entries = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (excludedId != null && p.getUUID().equals(excludedId)) {
				continue;
			}
			PlayerMatchData d = getData(p.getUUID());
			entries.add(new HospitalPayloads.RosterEntry(
					p.getUUID(),
					p.getScoreboardName(),
					d.getRole().getId(),
					d.getHealthState().name(),
					d.getChairStages(),
					d.getStageTimerTicks(),
					d.getInvulnerabilityTicks(),
					d.getHealProgressTicks(),
					healTotal,
					d.getDischargeBlockTicks(),
					d.getPostHitBoostTicks()
			));
		}
		return new HospitalPayloads.SyncRosterPayload(entries);
	}

	public List<ServerPlayer> getPlayersByRole(MinecraftServer server, PlayerRole role) {
		List<ServerPlayer> result = new ArrayList<>();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (getRole(player.getUUID()) == role) {
				result.add(player);
			}
		}
		return result;
	}

	public void resetAllForNewMatch() {
		for (PlayerMatchData data : this.playerData.values()) {
			data.resetForNewMatch();
		}
	}

	public void clear() {
		this.playerData.clear();
	}

	public void tickAll() {
		for (PlayerMatchData data : this.playerData.values()) {
			data.tickTimers();
		}
	}

	public void syncToClient(ServerPlayer player, MatchState matchState) {
		PlayerRole role = getRole(player.getUUID());
		ServerPlayNetworking.send(player, new HospitalPayloads.SyncMatchStatePayload(
				matchState.name(),
				role.getId()
		));
	}

	public void syncAll(MinecraftServer server, MatchState matchState) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			syncToClient(player, matchState);
		}
	}
}
