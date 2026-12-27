package com.hospital.core;

import com.hospital.network.HospitalPayloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public final class NotificationService {
	public static final int DEFAULT_BANNER_TICKS = 80;

	private NotificationService() {
	}

	public static void broadcastGlobal(MinecraftServer server, String translationKey, Object... args) {
		List<String> stringArgs = new java.util.ArrayList<>(args.length);
		for (Object arg : args) {
			stringArgs.add(String.valueOf(arg));
		}
		Component message = Component.translatable(translationKey, args);
		HospitalPayloads.GlobalNotificationPayload payload =
				new HospitalPayloads.GlobalNotificationPayload(translationKey, stringArgs, DEFAULT_BANNER_TICKS);

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(player, payload);
			player.sendSystemMessage(message);
		}
	}

	public static void sendPrompt(ServerPlayer player, String translationKey, Object... args) {
		player.displayClientMessage(Component.translatable(translationKey, args), true);
	}
}
