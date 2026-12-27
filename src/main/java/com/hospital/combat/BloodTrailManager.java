package com.hospital.combat;

import com.hospital.HospitalMod;
import com.hospital.config.HospitalConfig;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.network.HospitalPayloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Emits 5.0s fading blood-trail decals (visible to ALL players within configured range)
 * and spatial injured groans (~3.5-5.5s interval) for INJURED Survivors.
 */
public final class BloodTrailManager {
	private static final Random RNG = new Random();
	private static final Map<UUID, double[]> LAST_POS = new HashMap<>();

	private BloodTrailManager() {
	}

	public static void tick(MinecraftServer server) {
		HospitalConfig cfg = HospitalMod.getConfig();
		int bloodDurationTicks = HospitalConfig.secondsToTicks(cfg.bloodTrailDurationSeconds);
		double broadcastRangeSq = cfg.bloodTrailBroadcastRangeBlocks * cfg.bloodTrailBroadcastRangeBlocks;
		int groanMinTicks = HospitalConfig.secondsToTicks(cfg.groanIntervalMinSeconds);
		int groanMaxTicks = Math.max(groanMinTicks, HospitalConfig.secondsToTicks(cfg.groanIntervalMaxSeconds));

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!player.isAlive() || player.isSpectator()) {
				continue;
			}
			PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(player.getUUID());
			if (role != PlayerRole.SURVIVOR) {
				continue;
			}
			PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(player.getUUID());
			if (data.getHealthState() != SurvivorHealthState.INJURED
					|| data.isInVent()
					|| com.hospital.escape.helicopter.HelicopterManager.isPlayerInHelicopter(player.getUUID())) {
				continue;
			}

			// Blood floor decal emission (visible to ALL players)
			int bCd = data.getBloodEmitCooldownTicks();
			if (bCd > 0) {
				data.setBloodEmitCooldownTicks(bCd - 1);
			} else if (player.onGround()) {
				double[] prev = LAST_POS.get(player.getUUID());
				double speedSq = 0.0;
				if (prev == null) {
					LAST_POS.put(player.getUUID(), new double[]{player.getX(), player.getZ()});
				} else {
					double dx = player.getX() - prev[0];
					double dz = player.getZ() - prev[1];
					speedSq = dx * dx + dz * dz;
					prev[0] = player.getX();
					prev[1] = player.getZ();
				}
				data.setBloodEmitCooldownTicks(speedSq > 0.001 ? 14 : 24);
				byte variant = (byte) RNG.nextInt(4);
				HospitalPayloads.BloodTrailSpawnPayload payload = new HospitalPayloads.BloodTrailSpawnPayload(
						player.getX(), player.getY(), player.getZ(), bloodDurationTicks, variant
				);
				ServerLevel level = player.serverLevel();
				for (ServerPlayer recipient : level.players()) {
					if (recipient.distanceToSqr(player) <= broadcastRangeSq) {
						ServerPlayNetworking.send(recipient, payload);
					}
				}
			}

			// Injured groan audio cue (configurable interval)
			int gCd = data.getGroanCooldownTicks();
			if (gCd > 0) {
				data.setGroanCooldownTicks(gCd - 1);
			} else {
				int span = Math.max(1, groanMaxTicks - groanMinTicks + 1);
				data.setGroanCooldownTicks(groanMinTicks + RNG.nextInt(span));
				player.serverLevel().playSound(
						null,
						player.getX(),
						player.getY() + 1.2,
						player.getZ(),
						SoundEvents.VILLAGER_HURT,
						SoundSource.PLAYERS,
						0.42f,
						0.78f + RNG.nextFloat() * 0.14f
				);
			}
		}
	}

	public static void onPlayerDisconnect(UUID playerId) {
		LAST_POS.remove(playerId);
	}

	public static void resetAll() {
		LAST_POS.clear();
	}
}
