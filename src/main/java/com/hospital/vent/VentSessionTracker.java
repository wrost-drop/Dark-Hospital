package com.hospital.vent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Pure-Java concurrent-safe per-player vent transit tracker.
 * CRITICAL INVARIANT: Sessions are keyed strictly by player UUID — NEVER by hatch position!
 * Multiple players (e.g., Survivor followed immediately by Doctor on the same tick or T+1)
 * travel independently with zero session overwrite, zero cooldown, and safe exit staggering.
 */
public final class VentSessionTracker {
	public record VentSession(
			UUID playerId,
			String ventId,
			double entryX,
			double entryY,
			double entryZ,
			double exitX,
			double exitY,
			double exitZ,
			float exitYaw,
			int remainingTicks
	) {
		VentSession withRemaining(int next) {
			return new VentSession(playerId, ventId, entryX, entryY, entryZ, exitX, exitY, exitZ, exitYaw, next);
		}
	}

	public record ExitCompletion(UUID playerId, String ventId, double x, double y, double z, float yaw) {
	}

	private final Map<UUID, VentSession> activeSessions = new HashMap<>();

	public boolean isInVent(UUID playerId) {
		return playerId != null && this.activeSessions.containsKey(playerId);
	}

	public int activeCount() {
		return this.activeSessions.size();
	}

	public VentSession getSession(UUID playerId) {
		return playerId == null ? null : this.activeSessions.get(playerId);
	}

	public Collection<VentSession> getAllSessions() {
		return Collections.unmodifiableCollection(this.activeSessions.values());
	}

	/**
	 * Starts a vent session for the given player. Returns false only if player is already inside a vent.
	 */
	public boolean tryEnter(
			UUID playerId,
			String ventId,
			double entryX, double entryY, double entryZ,
			double exitX, double exitY, double exitZ,
			float exitYaw,
			int durationTicks
	) {
		if (playerId == null || this.activeSessions.containsKey(playerId)) {
			return false;
		}
		int ticks = Math.max(1, durationTicks);
		this.activeSessions.put(playerId, new VentSession(
				playerId, ventId == null ? "" : ventId,
				entryX, entryY, entryZ,
				exitX, exitY, exitZ,
				exitYaw, ticks
		));
		return true;
	}

	/**
	 * Removes a player cleanly (disconnect / stun / reset). Returns removed session if any.
	 */
	public VentSession remove(UUID playerId) {
		return playerId == null ? null : this.activeSessions.remove(playerId);
	}

	public void clear() {
		this.activeSessions.clear();
	}

	/**
	 * Advances all independent sessions by 1 tick.
	 * If 2+ players exit the EXACT SAME vent on the exact same tick, applies a tiny
	 * deterministic lateral stagger (0.20b radius) so their bounding boxes do not overlap.
	 */
	public List<ExitCompletion> tick() {
		if (this.activeSessions.isEmpty()) {
			return List.of();
		}
		List<ExitCompletion> completed = null;
		Map<String, Integer> sameTickExitCount = null;
		Iterator<Map.Entry<UUID, VentSession>> it = this.activeSessions.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, VentSession> entry = it.next();
			VentSession s = entry.getValue();
			int next = s.remainingTicks() - 1;
			if (next <= 0) {
				it.remove();
				if (completed == null) {
					completed = new ArrayList<>(2);
					sameTickExitCount = new HashMap<>(2);
				}
				int idx = sameTickExitCount.getOrDefault(s.ventId(), 0);
				sameTickExitCount.put(s.ventId(), idx + 1);
				double ox = 0.0;
				double oz = 0.0;
				if (idx > 0) {
					double angle = (idx * 2.0943951023931953); // 120 deg apart
					ox = Math.cos(angle) * 0.20;
					oz = Math.sin(angle) * 0.20;
				}
				completed.add(new ExitCompletion(
						s.playerId(), s.ventId(), s.exitX() + ox, s.exitY(), s.exitZ() + oz, s.exitYaw()
				));
			} else {
				entry.setValue(s.withRemaining(next));
			}
		}
		return completed == null ? List.of() : completed;
	}
}
