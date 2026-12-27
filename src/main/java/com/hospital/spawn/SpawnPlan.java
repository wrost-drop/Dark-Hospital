package com.hospital.spawn;

import com.hospital.objective.ObjectiveItemInstance;
import com.hospital.spawn.RoomDefinition.Pos3;
import com.hospital.spawn.RoomDefinition.Zone;

import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Immutable output of SpawnGraphGenerator for a single match seed.
 */
public record SpawnPlan(
		long seed,
		List<PlannedItem> items,
		Set<String> lockedGroups,
		int rareDirectDropCount
) {
	public record PlannedItem(
			ObjectiveItemInstance item,
			String containerId, // roomId or corridorSpawnId
			Zone zone,
			Pos3 pos,
			boolean inLockedRoom
	) {
	}

	public SpawnPlan {
		items = Collections.unmodifiableList(items);
		lockedGroups = Collections.unmodifiableSet(lockedGroups);
	}
}
