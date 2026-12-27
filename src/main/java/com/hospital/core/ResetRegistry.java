package com.hospital.core;

import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ResetRegistry {
	private final Map<String, Resettable> entries = new LinkedHashMap<>();

	public void register(Resettable resettable) {
		this.entries.put(resettable.getResetId(), resettable);
	}

	public void unregister(String resetId) {
		this.entries.remove(resetId);
	}

	public int size() {
		return this.entries.size();
	}

	public void clear() {
		this.entries.clear();
	}

	public int resetAll(MinecraftServer server) {
		List<Resettable> snapshot = new ArrayList<>(this.entries.values());
		for (Resettable resettable : snapshot) {
			resettable.resetForNewMatch(server);
		}
		return snapshot.size();
	}
}
