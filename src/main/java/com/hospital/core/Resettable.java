package com.hospital.core;

import net.minecraft.server.MinecraftServer;

public interface Resettable {
	String getResetId();

	void resetForNewMatch(MinecraftServer server);
}
