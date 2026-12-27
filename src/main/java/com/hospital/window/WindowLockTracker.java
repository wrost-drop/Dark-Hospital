package com.hospital.window;

import com.hospital.config.HospitalConfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Tracks per-player vault counts and 30s anti-abuse locks for a single window.
 */
public class WindowLockTracker {
	private final Map<UUID, Entry> entries = new HashMap<>();

	public record LockUpdate(int vaultCount, int lockTicksRemaining, boolean justLocked) {
	}

	private static final class Entry {
		int vaultCount;
		int lockTicksRemaining;
	}

	public LockUpdate recordCompletedVault(UUID playerId, boolean isDoctor, HospitalConfig cfg) {
		if (isDoctor && !cfg.windowLockAffectsDoctor) {
			return new LockUpdate(0, 0, false);
		}
		Entry entry = this.entries.computeIfAbsent(playerId, id -> new Entry());
		entry.vaultCount++;
		boolean justLocked = false;
		if (entry.vaultCount >= cfg.windowVaultLockThreshold && entry.lockTicksRemaining <= 0) {
			entry.lockTicksRemaining = HospitalConfig.secondsToTicks(cfg.windowVaultLockSeconds);
			justLocked = true;
		}
		return new LockUpdate(entry.vaultCount, entry.lockTicksRemaining, justLocked);
	}

	public boolean isLocked(UUID playerId) {
		Entry entry = this.entries.get(playerId);
		return entry != null && entry.lockTicksRemaining > 0;
	}

	public int getRemainingLockTicks(UUID playerId) {
		Entry entry = this.entries.get(playerId);
		return entry == null ? 0 : Math.max(0, entry.lockTicksRemaining);
	}

	public int getVaultCount(UUID playerId) {
		Entry entry = this.entries.get(playerId);
		return entry == null ? 0 : entry.vaultCount;
	}

	public boolean hasActiveLocks() {
		for (Entry entry : this.entries.values()) {
			if (entry.lockTicksRemaining > 0) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Decrements active lock timers by 1 tick.
	 * When a player's lock expires, their vault count resets to 0.
	 *
	 * @return UUIDs whose locks expired on this tick.
	 */
	public List<UUID> tick() {
		List<UUID> expired = null;
		Iterator<Map.Entry<UUID, Entry>> it = this.entries.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, Entry> mapEntry = it.next();
			Entry entry = mapEntry.getValue();
			if (entry.lockTicksRemaining > 0) {
				entry.lockTicksRemaining--;
				if (entry.lockTicksRemaining == 0) {
					entry.vaultCount = 0;
					if (expired == null) {
						expired = new ArrayList<>(2);
					}
					expired.add(mapEntry.getKey());
					it.remove();
				}
			}
		}
		return expired == null ? Collections.emptyList() : expired;
	}

	public void reset() {
		this.entries.clear();
	}
}
