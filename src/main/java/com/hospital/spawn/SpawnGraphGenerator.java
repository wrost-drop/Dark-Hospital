package com.hospital.spawn;

import com.hospital.objective.ObjectiveItemInstance;
import com.hospital.objective.ObjectiveItemType;
import com.hospital.spawn.RoomCatalog.CorridorSpawn;
import com.hospital.spawn.RoomDefinition.Pos3;
import com.hospital.spawn.RoomDefinition.Tag;
import com.hospital.spawn.RoomDefinition.Tier;
import com.hospital.spawn.RoomDefinition.Zone;
import com.hospital.spawn.SpawnPlan.PlannedItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Deterministic, acyclic DAG random item spawn generator (Option A: Tier 1 -> Tier 2 -> Tier 3).
 * Guarantees zero softlocks via SpawnGraphVerifier BFS fixed-point check.
 */
public final class SpawnGraphGenerator {
	private static final int MAX_ATTEMPTS = 50;

	private static final List<ObjectiveItemType> ALL_LOCKED_TIER3 = List.of(
			ObjectiveItemType.ROTOR_BLADE,
			ObjectiveItemType.WINDSHIELD,
			ObjectiveItemType.FUSE,
			ObjectiveItemType.KEYCARD_ELEVATOR_WEST,
			ObjectiveItemType.KEYCARD_ELEVATOR_EAST,
			ObjectiveItemType.CIRCUIT_BOARD,
			ObjectiveItemType.SCREWDRIVER,
			ObjectiveItemType.CROWBAR,
			ObjectiveItemType.WIRE_CUTTERS
	);

	private static final Set<ObjectiveItemType> RARE_TIER1_ELIGIBLE = EnumSet.of(
			ObjectiveItemType.FUSE,
			ObjectiveItemType.KEYCARD_ELEVATOR_WEST,
			ObjectiveItemType.KEYCARD_ELEVATOR_EAST
	);

	private SpawnGraphGenerator() {
	}

	public static final int DEFAULT_MEDKIT_SPAWN_COUNT = 3;
	public static final int DEFAULT_MEDKIT_MAX_CHARGES = 16;
	public static final int DEFAULT_PEBBLE_SPAWN_COUNT = 6;

	public static SpawnPlan generate(
			long baseSeed,
			RoomCatalog catalog,
			int fuelRequired,
			double rareTier1DirectDropChance
	) {
		return generate(
				baseSeed,
				catalog,
				fuelRequired,
				rareTier1DirectDropChance,
				DEFAULT_MEDKIT_SPAWN_COUNT,
				DEFAULT_MEDKIT_MAX_CHARGES,
				DEFAULT_PEBBLE_SPAWN_COUNT
		);
	}

	public static SpawnPlan generate(
			long baseSeed,
			RoomCatalog catalog,
			int fuelRequired,
			double rareTier1DirectDropChance,
			int medkitSpawnCount,
			int medkitMaxCharges,
			int pebbleSpawnCount
	) {
		int safeFuel = Math.max(1, fuelRequired);
		double safeRare = Math.max(0.0, Math.min(0.5, rareTier1DirectDropChance));
		int safeMedkits = Math.max(0, medkitSpawnCount);
		int safeMedkitCharges = Math.max(1, medkitMaxCharges);
		int safePebbles = Math.max(0, pebbleSpawnCount);

		for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
			long attemptSeed = baseSeed + attempt * 0x9E3779B97F4A7C15L;
			SpawnPlan candidate = generateSingleAttempt(
					baseSeed, attemptSeed, catalog, safeFuel, safeRare,
					safeMedkits, safeMedkitCharges, safePebbles
			);
			SpawnGraphVerifier.Result vr = SpawnGraphVerifier.verify(candidate, catalog, safeFuel);
			if (vr.valid()) {
				return candidate;
			}
		}
		throw new IllegalStateException("SpawnGraphGenerator failed to produce a valid plan after "
				+ MAX_ATTEMPTS + " attempts for seed=" + baseSeed);
	}

	private static SpawnPlan generateSingleAttempt(
			long reportedSeed,
			long rngSeed,
			RoomCatalog catalog,
			int fuelRequired,
			double rareTier1Chance,
			int medkitSpawnCount,
			int medkitMaxCharges,
			int pebbleSpawnCount
	) {
		Random rng = new Random(rngSeed);
		List<PlannedItem> placed = new ArrayList<>();
		Set<String> lockedGroups = new LinkedHashSet<>();
		Set<String> usedRoomIds = new HashSet<>();
		Set<String> usedCorridorIds = new HashSet<>();

		List<CorridorSpawn> openCorridors = new ArrayList<>(catalog.getOpenCorridorSpawns());
		Collections.shuffle(openCorridors, rng);
		List<CorridorSpawn> allCorridors = new ArrayList<>(catalog.getCorridorSpawns());
		Collections.shuffle(allCorridors, rng);

		// 1. Place Zone Keys (Basement & Roof) strictly in open F1/F2 corridors (anti-self-lock!)
		lockedGroups.add("ZONE_BASEMENT");
		lockedGroups.add("ZONE_ROOF");

		CorridorSpawn basementKeySpot = takeUnusedCorridor(openCorridors, usedCorridorIds);
		placed.add(new PlannedItem(
				ObjectiveItemInstance.create(ObjectiveItemType.KEY_BASEMENT),
				basementKeySpot.id(), basementKeySpot.zone(), basementKeySpot.pos(), false
		));

		CorridorSpawn roofKeySpot = takeUnusedCorridor(openCorridors, usedCorridorIds);
		placed.add(new PlannedItem(
				ObjectiveItemInstance.create(ObjectiveItemType.KEY_ROOF),
				roofKeySpot.id(), roofKeySpot.zone(), roofKeySpot.pos(), false
		));

		// Shuffle room pools (NEVER lock rooms containing one-way vent exits or vault windows!)
		List<RoomDefinition> tier1Pool = new ArrayList<>();
		for (RoomDefinition r : catalog.getRoomsByTier(Tier.TIER1_F1)) {
			if (!r.isAlwaysUnlocked()) {
				tier1Pool.add(r);
			}
		}
		List<RoomDefinition> tier2F2Pool = new ArrayList<>();
		for (RoomDefinition r : catalog.getRoomsByTier(Tier.TIER2_F2)) {
			if (!r.isAlwaysUnlocked()) {
				tier2F2Pool.add(r);
			}
		}
		List<RoomDefinition> tier2B1Pool = new ArrayList<>();
		for (RoomDefinition r : catalog.getRoomsByTier(Tier.TIER2_B1)) {
			if (!r.isAlwaysUnlocked()) {
				tier2B1Pool.add(r);
			}
		}
		Collections.shuffle(tier1Pool, rng);
		Collections.shuffle(tier2F2Pool, rng);
		Collections.shuffle(tier2B1Pool, rng);

		Map<String, List<ObjectiveItemInstance>> itemsByTier1Room = new LinkedHashMap<>();
		Set<String> chosenTier2RoomIds = new LinkedHashSet<>();
		int rareDirectCount = 0;

		// 2. Place Tier-3 items (9 locked items)
		List<ObjectiveItemType> shuffledT3 = new ArrayList<>(ALL_LOCKED_TIER3);
		Collections.shuffle(shuffledT3, rng);

		for (ObjectiveItemType t3 : shuffledT3) {
			boolean placedDirectlyInT1 = false;
			if (RARE_TIER1_ELIGIBLE.contains(t3) && rng.nextDouble() < rareTier1Chance) {
				RoomDefinition directT1 = pickUnusedRoom(tier1Pool, usedRoomIds, t3);
				if (directT1 != null) {
					usedRoomIds.add(directT1.roomId());
					lockedGroups.add(directT1.roomId());
					itemsByTier1Room.computeIfAbsent(directT1.roomId(), k -> new ArrayList<>())
							.add(ObjectiveItemInstance.create(t3));
					rareDirectCount++;
					placedDirectlyInT1 = true;
				}
			}

			if (!placedDirectlyInT1) {
				RoomDefinition t2Room = pickEligibleTier2Room(t3, tier2F2Pool, tier2B1Pool, usedRoomIds, rng);
				if (t2Room == null) {
					throw new IllegalStateException("Insufficient Tier-2 rooms for item " + t3);
				}
				usedRoomIds.add(t2Room.roomId());
				chosenTier2RoomIds.add(t2Room.roomId());
				lockedGroups.add(t2Room.roomId());
				List<Pos3> t2Spots = t2Room.spawnPositions();
				Pos3 t2Pos = t2Spots.get(rng.nextInt(t2Spots.size()));
				placed.add(new PlannedItem(
						ObjectiveItemInstance.create(t3),
						t2Room.roomId(), t2Room.zone(), t2Pos, true
				));
			}
		}

		// 3. Assign every used Tier-2 room's key to a Tier-1 F1 room (1-to-1 when space allows)
		List<String> t2KeyTargets = new ArrayList<>(chosenTier2RoomIds);
		Collections.shuffle(t2KeyTargets, rng);
		for (String targetT2Id : t2KeyTargets) {
			RoomDefinition targetRoom = catalog.getRoom(targetT2Id);
			RoomDefinition holderT1 = pickUnusedAny(tier1Pool, usedRoomIds);
			if (holderT1 != null) {
				usedRoomIds.add(holderT1.roomId());
				lockedGroups.add(holderT1.roomId());
			} else {
				// Fallback if fewer Tier-1 rooms than needed: share an existing Tier-1 room
				holderT1 = tier1Pool.get(rng.nextInt(tier1Pool.size()));
			}
			itemsByTier1Room.computeIfAbsent(holderT1.roomId(), k -> new ArrayList<>())
					.add(ObjectiveItemInstance.createRoomKey(targetRoom.roomId(), targetRoom.displayNameKey()));
		}

		// Emit Tier-1 room contents + place each used Tier-1 room's key in open F1/F2 corridors
		for (Map.Entry<String, List<ObjectiveItemInstance>> entry : itemsByTier1Room.entrySet()) {
			RoomDefinition r1 = catalog.getRoom(entry.getKey());
			List<ObjectiveItemInstance> contents = entry.getValue();
			List<Pos3> r1Spots = new ArrayList<>(r1.spawnPositions());
			Collections.shuffle(r1Spots, rng);
			for (int i = 0; i < contents.size(); i++) {
				Pos3 pos = r1Spots.get(i % r1Spots.size());
				placed.add(new PlannedItem(contents.get(i), r1.roomId(), r1.zone(), pos, true));
			}
			CorridorSpawn keySpot = takeUnusedCorridor(openCorridors, usedCorridorIds);
			placed.add(new PlannedItem(
					ObjectiveItemInstance.createRoomKey(r1.roomId(), r1.displayNameKey()),
					keySpot.id(), keySpot.zone(), keySpot.pos(), false
			));
		}

		// 4. Place Diesel Fuel canisters anywhere across corridors (F1, F2, B1, Roof, Sewer)
		int fuelPlaced = 0;
		for (CorridorSpawn cs : allCorridors) {
			if (fuelPlaced >= fuelRequired) {
				break;
			}
			if (usedCorridorIds.contains(cs.id())) {
				continue;
			}
			usedCorridorIds.add(cs.id());
			placed.add(new PlannedItem(
					ObjectiveItemInstance.create(ObjectiveItemType.DIESEL_FUEL),
					cs.id(), cs.zone(), cs.pos(), false
			));
			fuelPlaced++;
		}

		// 5. Place Medkits strictly on unused B1 + Roof orange fuel_anywhere markers (NEVER Sewer!)
		int medkitsPlaced = 0;
		for (CorridorSpawn cs : allCorridors) {
			if (medkitsPlaced >= medkitSpawnCount) {
				break;
			}
			if (usedCorridorIds.contains(cs.id())) {
				continue;
			}
			if (cs.openAtStart() || (cs.zone() != Zone.B1 && cs.zone() != Zone.ROOF)) {
				continue;
			}
			usedCorridorIds.add(cs.id());
			placed.add(new PlannedItem(
					ObjectiveItemInstance.createWithCharges(ObjectiveItemType.MEDKIT, medkitMaxCharges, medkitMaxCharges),
					cs.id(), cs.zone(), cs.pos(), false
			));
			medkitsPlaced++;
		}

		// 6. Place Pebbles strictly on unused green open_corridor F1/F2 markers
		int pebblesPlaced = 0;
		for (CorridorSpawn cs : openCorridors) {
			if (pebblesPlaced >= pebbleSpawnCount) {
				break;
			}
			if (usedCorridorIds.contains(cs.id())) {
				continue;
			}
			usedCorridorIds.add(cs.id());
			placed.add(new PlannedItem(
					ObjectiveItemInstance.createWithCharges(ObjectiveItemType.PEBBLE, 1, 1),
					cs.id(), cs.zone(), cs.pos(), false
			));
			pebblesPlaced++;
		}

		return new SpawnPlan(reportedSeed, placed, lockedGroups, rareDirectCount);
	}

	private static CorridorSpawn takeUnusedCorridor(List<CorridorSpawn> pool, Set<String> used) {
		for (CorridorSpawn cs : pool) {
			if (!used.contains(cs.id())) {
				used.add(cs.id());
				return cs;
			}
		}
		throw new IllegalStateException("Ran out of open corridor spawn markers!");
	}

	private static RoomDefinition pickUnusedAny(List<RoomDefinition> pool, Set<String> used) {
		for (RoomDefinition r : pool) {
			if (!used.contains(r.roomId())) {
				return r;
			}
		}
		return null;
	}

	private static RoomDefinition pickUnusedRoom(List<RoomDefinition> pool, Set<String> used, ObjectiveItemType item) {
		boolean prefersDoctorOffice = (item == ObjectiveItemType.KEYCARD_ELEVATOR_WEST
				|| item == ObjectiveItemType.KEYCARD_ELEVATOR_EAST);
		if (prefersDoctorOffice) {
			for (RoomDefinition r : pool) {
				if (!used.contains(r.roomId()) && r.hasTag(Tag.DOCTOR_OFFICE)) {
					return r;
				}
			}
		}
		return pickUnusedAny(pool, used);
	}

	private static RoomDefinition pickEligibleTier2Room(
			ObjectiveItemType item,
			List<RoomDefinition> f2Pool,
			List<RoomDefinition> b1Pool,
			Set<String> used,
			Random rng
	) {
		List<RoomDefinition> eligible = new ArrayList<>();
		switch (item) {
			case ROTOR_BLADE -> addUnused(eligible, b1Pool, used, null);
			case WINDSHIELD -> {
				addUnused(eligible, b1Pool, used, null);
				addUnused(eligible, f2Pool, used, Tag.TECH);
				if (eligible.isEmpty()) {
					addUnused(eligible, f2Pool, used, null);
				}
			}
			case FUSE, SCREWDRIVER -> addUnused(eligible, f2Pool, used, null);
			case KEYCARD_ELEVATOR_WEST, KEYCARD_ELEVATOR_EAST -> {
				addUnused(eligible, f2Pool, used, Tag.DOCTOR_OFFICE);
				if (eligible.isEmpty()) {
					addUnused(eligible, f2Pool, used, null);
				}
			}
			case CIRCUIT_BOARD -> addUnused(eligible, b1Pool, used, null);
			case CROWBAR, WIRE_CUTTERS -> {
				addUnused(eligible, b1Pool, used, null);
				addUnused(eligible, f2Pool, used, null);
			}
			default -> {
				addUnused(eligible, f2Pool, used, null);
				addUnused(eligible, b1Pool, used, null);
			}
		}
		if (eligible.isEmpty()) {
			addUnused(eligible, f2Pool, used, null);
			addUnused(eligible, b1Pool, used, null);
		}
		return eligible.isEmpty() ? null : eligible.get(rng.nextInt(eligible.size()));
	}

	private static void addUnused(List<RoomDefinition> target, List<RoomDefinition> source, Set<String> used, Tag requiredTag) {
		for (RoomDefinition r : source) {
			if (used.contains(r.roomId())) {
				continue;
			}
			if (requiredTag == null || r.hasTag(requiredTag)) {
				target.add(r);
			}
		}
	}
}
