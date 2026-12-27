package com.hospital.spawn;

import java.util.List;
import java.util.Set;

/**
 * Metadata for a single lockable room on the Hospital map.
 * Pure Java (no Minecraft level references) for headless 1,000-seed testing.
 */
public record RoomDefinition(
		String roomId,
		String displayNameKey,
		Zone zone,
		Tier tier,
		int interiorCells,
		Set<Tag> tags,
		List<Pos3> doorPositions,
		List<Pos3> spawnPositions
) {
	public enum Zone {
		F1, F2, B1, ROOF, SEWER
	}

	public enum Tier {
		TIER1_F1,
		TIER2_F2,
		TIER2_B1
	}

	public enum Tag {
		DOCTOR_OFFICE,
		TECH,
		ELECTRICAL_PANEL_ROOM,
		ALWAYS_UNLOCKED_VENT_ROOM,
		ALWAYS_UNLOCKED_WINDOW_ROOM
	}

	public record Pos3(int x, int y, int z) {
	}

	public static final int MIN_VALID_INTERIOR_CELLS = 10; // Excludes 3x3 (<=9) tiny closets

	public boolean isTinyExcluded() {
		return this.interiorCells < MIN_VALID_INTERIOR_CELLS;
	}

	public boolean hasTag(Tag tag) {
		return this.tags != null && this.tags.contains(tag);
	}

	public boolean isAlwaysUnlocked() {
		return hasTag(Tag.ALWAYS_UNLOCKED_VENT_ROOM) || hasTag(Tag.ALWAYS_UNLOCKED_WINDOW_ROOM);
	}
}
