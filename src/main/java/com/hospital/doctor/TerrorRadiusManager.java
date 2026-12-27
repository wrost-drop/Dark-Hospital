package com.hospital.doctor;

import com.hospital.HospitalMod;
import com.hospital.config.HospitalConfig;
import com.hospital.core.PlayerRole;
import com.hospital.network.HospitalPayloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Computes true 3D spherical Terror Radius (15.0 blocks default) for Survivors.
 * Syncs intensity every 4 ticks; sends 0.0f once when exiting radius.
 */
public final class TerrorRadiusManager {
	private static final Map<UUID, Float> LAST_INTENSITY = new HashMap<>();
	private static int tickCounter = 0;

	private TerrorRadiusManager() {
	}

	public static float computeIntensity(double distanceBlocks, double radiusBlocks) {
		if (radiusBlocks <= 0.0 || distanceBlocks >= radiusBlocks) {
			return 0.0f;
		}
		double raw = 1.0 - (Math.max(0.0, distanceBlocks) / radiusBlocks);
		return (float) Math.max(0.0, Math.min(1.0, raw));
	}

	/**
	 * Interpolates double-beat heartbeat interval: 20 ticks (~60 BPM) at edge -> 7 ticks (~170 BPM) close up.
	 */
	public static int computeBeatIntervalTicks(float intensity) {
		float clamped = Math.max(0.0f, Math.min(1.0f, intensity));
		return Math.max(7, Math.round(20.0f - clamped * 13.0f));
	}

	public static void tick(MinecraftServer server) {
		if (HospitalMod.getMatchManager().getState() != com.hospital.core.MatchState.ACTIVE) {
			if (!LAST_INTENSITY.isEmpty()) {
				resetAll(server);
			}
			return;
		}
		tickCounter++;
		if (tickCounter % 4 != 0) {
			return;
		}
		HospitalConfig cfg = HospitalMod.getConfig();
		double radius = cfg.terrorRadiusBlocks;

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			UUID id = player.getUUID();
			PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(id);
			if (role != PlayerRole.SURVIVOR || !player.isAlive() || player.isSpectator()) {
				clearIfActive(player);
				continue;
			}

			double minDist = Double.MAX_VALUE;
			for (ServerPlayer other : player.serverLevel().players()) {
				if (other == player || !other.isAlive()) {
					continue;
				}
				if (HospitalMod.getMatchManager().getRoleManager().getRole(other.getUUID()) == PlayerRole.DOCTOR) {
					double d = Math.sqrt(player.distanceToSqr(other));
					if (d < minDist) {
						minDist = d;
					}
				}
			}

			float intensity = minDist == Double.MAX_VALUE ? 0.0f : computeIntensity(minDist, radius);
			float prev = LAST_INTENSITY.getOrDefault(id, 0.0f);
			if (intensity > 0.0f || prev > 0.0f) {
				LAST_INTENSITY.put(id, intensity);
				ServerPlayNetworking.send(player, new HospitalPayloads.TerrorRadiusSyncPayload(
						intensity, minDist == Double.MAX_VALUE ? -1.0f : (float) minDist
				));
			}
		}
	}

	private static void clearIfActive(ServerPlayer player) {
		Float prev = LAST_INTENSITY.remove(player.getUUID());
		if (prev != null && prev > 0.0f) {
			ServerPlayNetworking.send(player, new HospitalPayloads.TerrorRadiusSyncPayload(0.0f, -1.0f));
		}
	}

	public static void onPlayerDisconnect(UUID playerId) {
		LAST_INTENSITY.remove(playerId);
	}

	public static void clearServerState() {
		LAST_INTENSITY.clear();
		tickCounter = 0;
	}

	public static void resetAll(MinecraftServer server) {
		LAST_INTENSITY.clear();
		tickCounter = 0;
		HospitalPayloads.TerrorRadiusSyncPayload zero = new HospitalPayloads.TerrorRadiusSyncPayload(0.0f, -1.0f);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, zero);
		}
	}
}
