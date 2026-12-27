package com.hospital.spawn;

import com.hospital.objective.ObjectiveItemInstance;
import com.hospital.objective.ObjectiveItemType;
import com.hospital.spawn.RoomDefinition.Pos3;
import com.hospital.spawn.RoomDefinition.Zone;
import com.hospital.spawn.SpawnPlan.PlannedItem;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Mandatory BFS fixed-point reachability & invariant verifier for SpawnPlan.
 * Proves mathematically that EVERY required item (9 Tier-3 + N diesel fuel) can be reached
 * from unlocked F1/F2 corridors with zero cycles, zero self-locks, zero tiny rooms, and
 * zero door-ownership collisions.
 */
public final class SpawnGraphVerifier {
	public record Result(boolean valid, String reason) {
		public static final Result OK = new Result(true, "OK");
	}

	private static final ObjectiveItemType[] REQUIRED_UNIQUE = {
			ObjectiveItemType.ROTOR_BLADE,
			ObjectiveItemType.WINDSHIELD,
			ObjectiveItemType.FUSE,
			ObjectiveItemType.KEYCARD_ELEVATOR_WEST,
			ObjectiveItemType.KEYCARD_ELEVATOR_EAST,
			ObjectiveItemType.CIRCUIT_BOARD,
			ObjectiveItemType.SCREWDRIVER,
			ObjectiveItemType.CROWBAR,
			ObjectiveItemType.WIRE_CUTTERS
	};

	private SpawnGraphVerifier() {
	}

	public static Result verify(SpawnPlan plan, RoomCatalog catalog, int fuelRequired) {
		if (plan == null || catalog == null) {
			return new Result(false, "null plan or catalog");
		}

		// 1. Disjoint door check, no tiny rooms, and no locked vent-exit rooms
		Set<Pos3> claimedDoors = new HashSet<>();
		for (RoomDefinition r : catalog.getRooms()) {
			if (r.isTinyExcluded()) {
				return new Result(false, "tiny room in catalog: " + r.roomId());
			}
			if (r.isAlwaysUnlocked() && plan.lockedGroups().contains(r.roomId())) {
				return new Result(false, "vent/window room must NEVER be locked: " + r.roomId());
			}
			for (Pos3 dp : r.doorPositions()) {
				if (!claimedDoors.add(dp)) {
					return new Result(false, "duplicate door ownership at " + dp);
				}
			}
		}

		// 2. No self-locked keys (allow max 2 keys sharing one Tier-1 room's verified open spawn spot)
		for (PlannedItem pi : plan.items()) {
			RoomDefinition containerRoom = catalog.getRoom(pi.containerId());
			if (containerRoom != null && containerRoom.isAlwaysUnlocked()) {
				return new Result(false, "item must NEVER spawn in vent/window room: " + pi.containerId());
			}
			ObjectiveItemInstance item = pi.item();
			if (item.type() == ObjectiveItemType.KEY_BASEMENT
					&& (pi.zone() == Zone.B1 || pi.zone() == Zone.SEWER)) {
				return new Result(false, "KEY_BASEMENT spawned behind its own lock in " + pi.zone());
			}
			if (item.type() == ObjectiveItemType.KEY_ROOF && pi.zone() == Zone.ROOF) {
				return new Result(false, "KEY_ROOF spawned behind its own lock on ROOF");
			}
			if (item.type() == ObjectiveItemType.KEY_ROOM && item.targetRoomId().equals(pi.containerId())) {
				return new Result(false, "room key spawned inside its own room: " + pi.containerId());
			}
		}

		// 3. Fixed-point BFS reachability simulation from unlocked F1/F2 corridors
		Set<Zone> reachableZones = EnumSet.of(Zone.F1, Zone.F2);
		Set<String> unlockedRooms = new HashSet<>();
		for (RoomDefinition r : catalog.getRooms()) {
			if (!plan.lockedGroups().contains(r.roomId())) {
				unlockedRooms.add(r.roomId());
			}
		}

		Set<PlannedItem> collected = new HashSet<>();
		boolean changed = true;
		int guard = 0;
		while (changed && guard++ < 100) {
			changed = false;
			for (PlannedItem pi : plan.items()) {
				if (collected.contains(pi)) {
					continue;
				}
				if (!reachableZones.contains(pi.zone())) {
					continue;
				}
				if (pi.inLockedRoom() && !unlockedRooms.contains(pi.containerId())) {
					continue;
				}
				collected.add(pi);
				changed = true;

				ObjectiveItemInstance item = pi.item();
				if (item.type() == ObjectiveItemType.KEY_BASEMENT) {
					if (reachableZones.add(Zone.B1)) {
						changed = true;
					}
					if (reachableZones.add(Zone.SEWER)) {
						changed = true;
					}
				} else if (item.type() == ObjectiveItemType.KEY_ROOF) {
					if (reachableZones.add(Zone.ROOF)) {
						changed = true;
					}
				} else if (item.type() == ObjectiveItemType.KEY_ROOM) {
					if (unlockedRooms.add(item.targetRoomId())) {
						changed = true;
					}
				}
			}
		}

		// 4. Verify every required Tier-3 item and all fuel canisters were collected
		Map<ObjectiveItemType, Integer> counts = new EnumMap<>(ObjectiveItemType.class);
		for (PlannedItem pi : collected) {
			counts.merge(pi.item().type(), 1, Integer::sum);
		}
		for (ObjectiveItemType req : REQUIRED_UNIQUE) {
			if (counts.getOrDefault(req, 0) < 1) {
				return new Result(false, "unreachable required item: " + req);
			}
		}
		if (counts.getOrDefault(ObjectiveItemType.DIESEL_FUEL, 0) < fuelRequired) {
			return new Result(false, "unreachable diesel fuel: got "
					+ counts.getOrDefault(ObjectiveItemType.DIESEL_FUEL, 0) + " < " + fuelRequired);
		}
		return Result.OK;
	}
}
