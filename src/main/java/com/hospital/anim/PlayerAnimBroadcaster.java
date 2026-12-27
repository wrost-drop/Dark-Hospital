package com.hospital.anim;

import com.hospital.network.HospitalPayloads;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * Broadcasts lightweight one-shot and continuous animation events to the acting player
 * and every client tracking them (zero tick polling).
 */
public final class PlayerAnimBroadcaster {
	private PlayerAnimBroadcaster() {
	}

	public static void broadcast(ServerPlayer subject, String clipId, int durationTicks, boolean holdLastFrame) {
		if (subject == null) {
			return;
		}
		UUID subjectId = subject.getUUID();
		String safeClip = clipId == null ? "" : clipId;
		HospitalPayloads.PlayerAnimEventPayload payload = new HospitalPayloads.PlayerAnimEventPayload(
				subjectId, safeClip, Math.max(0, durationTicks), holdLastFrame
		);
		ServerPlayNetworking.send(subject, payload);
		for (ServerPlayer tracker : PlayerLookup.tracking(subject)) {
			if (!tracker.getUUID().equals(subjectId)) {
				ServerPlayNetworking.send(tracker, payload);
			}
		}
	}

	public static void clear(ServerPlayer subject) {
		broadcast(subject, "", 0, false);
	}

	public static void clearAll(MinecraftServer server) {
		if (server == null) {
			return;
		}
		var players = server.getPlayerList().getPlayers();
		for (ServerPlayer subject : players) {
			HospitalPayloads.PlayerAnimEventPayload clear =
					new HospitalPayloads.PlayerAnimEventPayload(subject.getUUID(), "", 0, false);
			for (ServerPlayer recipient : players) {
				ServerPlayNetworking.send(recipient, clear);
			}
		}
	}
}
