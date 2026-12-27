package com.hospital.spawn;

import com.hospital.spawn.RoomDefinition.Pos3;
import com.hospital.spawn.RoomDefinition.Tag;
import com.hospital.spawn.RoomDefinition.Tier;
import com.hospital.spawn.RoomDefinition.Zone;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Catalog of all valid non-tiny rooms, zone gates (Basement/Roof), and corridor/open-room spawn markers.
 * Built-in defaults match MAP/Hospital_Final (28 disjoint rooms > 9 cells, 184 verified visible spawn spots).
 */
public final class RoomCatalog {
	public record CorridorSpawn(String id, Zone zone, Pos3 pos, boolean openAtStart) {
	}

	public record ZoneGate(String groupId, Zone unlocksZone, List<Pos3> doorPositions) {
	}

	private final List<RoomDefinition> rooms;
	private final Map<String, RoomDefinition> roomsById;
	private final List<ZoneGate> zoneGates;
	private final List<CorridorSpawn> corridorSpawns;

	public RoomCatalog(
			List<RoomDefinition> rooms,
			List<ZoneGate> zoneGates,
			List<CorridorSpawn> corridorSpawns
	) {
		this.rooms = new ArrayList<>();
		this.roomsById = new HashMap<>();
		for (RoomDefinition r : rooms) {
			if (!r.isTinyExcluded()) {
				this.rooms.add(r);
				this.roomsById.put(r.roomId(), r);
			}
		}
		this.zoneGates = List.copyOf(zoneGates);
		this.corridorSpawns = List.copyOf(corridorSpawns);
	}

	public List<RoomDefinition> getRooms() {
		return Collections.unmodifiableList(this.rooms);
	}

	public RoomDefinition getRoom(String roomId) {
		return roomId == null ? null : this.roomsById.get(roomId);
	}

	public List<ZoneGate> getZoneGates() {
		return this.zoneGates;
	}

	public List<CorridorSpawn> getCorridorSpawns() {
		return this.corridorSpawns;
	}

	public List<RoomDefinition> getRoomsByTier(Tier tier) {
		List<RoomDefinition> out = new ArrayList<>();
		for (RoomDefinition r : this.rooms) {
			if (r.tier() == tier) {
				out.add(r);
			}
		}
		return out;
	}

	public List<CorridorSpawn> getOpenCorridorSpawns() {
		List<CorridorSpawn> out = new ArrayList<>();
		for (CorridorSpawn s : this.corridorSpawns) {
			if (s.openAtStart()) {
				out.add(s);
			}
		}
		return out;
	}

	public static RoomCatalog createDefaultHospitalCatalog() {
		List<RoomDefinition> rooms = List.of(
				new RoomDefinition("f1_13_director", "room.hospital.f1_13", Zone.F1, Tier.TIER1_F1, 22,
						Set.of(Tag.DOCTOR_OFFICE),
						List.of(new Pos3(-150, 10, 3)),
						List.of(new Pos3(-153, 10, 4), new Pos3(-157, 10, 2), new Pos3(-156, 10, 4))),
				new RoomDefinition("f1_14_pharmacy", "room.hospital.f1_14", Zone.F1, Tier.TIER1_F1, 13,
						Set.of(Tag.DOCTOR_OFFICE),
						List.of(new Pos3(-150, 10, 9), new Pos3(-149, 10, 12)),
						List.of(new Pos3(-147, 10, 9), new Pos3(-148, 10, 8))),
				new RoomDefinition("f1_15_safe", "room.hospital.f1_15", Zone.F1, Tier.TIER1_F1, 16,
						Set.of(),
						List.of(new Pos3(-142, 10, 6)),
						List.of(new Pos3(-143, 10, 8), new Pos3(-140, 10, 10), new Pos3(-144, 10, 10))),
				new RoomDefinition("f1_16_kitchen", "room.hospital.f1_16", Zone.F1, Tier.TIER1_F1, 41,
						Set.of(Tag.ALWAYS_UNLOCKED_VENT_ROOM),
						List.of(new Pos3(-164, 10, 11)),
						List.of(new Pos3(-169, 10, 10))),
				new RoomDefinition("f1_17_ward_b", "room.hospital.f1_17", Zone.F1, Tier.TIER1_F1, 63,
						Set.of(Tag.DOCTOR_OFFICE, Tag.ALWAYS_UNLOCKED_WINDOW_ROOM),
						List.of(new Pos3(-139, 10, 17)),
						List.of(new Pos3(-144, 10, 16))),
				new RoomDefinition("f1_18_dressing", "room.hospital.f1_18", Zone.F1, Tier.TIER1_F1, 22,
						Set.of(Tag.DOCTOR_OFFICE, Tag.ALWAYS_UNLOCKED_VENT_ROOM),
						List.of(new Pos3(-128, 10, 21)),
						List.of(new Pos3(-128, 10, 24))),
				new RoomDefinition("f1_19_isolation", "room.hospital.f1_19", Zone.F1, Tier.TIER1_F1, 44,
						Set.of(Tag.ALWAYS_UNLOCKED_VENT_ROOM),
						List.of(new Pos3(-150, 10, -1), new Pos3(-139, 10, -6)),
						List.of(new Pos3(-145, 10, -4))),
				new RoomDefinition("f1_20_reception", "room.hospital.f1_20", Zone.F1, Tier.TIER1_F1, 24,
						Set.of(Tag.DOCTOR_OFFICE),
						List.of(new Pos3(-166, 10, -13), new Pos3(-156, 10, -13)),
						List.of(new Pos3(-164, 10, -13), new Pos3(-158, 10, -12))),
				new RoomDefinition("f1_33_archive", "room.hospital.f1_33", Zone.F1, Tier.TIER1_F1, 28,
						Set.of(Tag.DOCTOR_OFFICE, Tag.ALWAYS_UNLOCKED_WINDOW_ROOM),
						List.of(new Pos3(-122, 10, 9)),
						List.of(new Pos3(-124, 10, 12))),
				new RoomDefinition("f1_34_security", "room.hospital.f1_34", Zone.F1, Tier.TIER1_F1, 40,
						Set.of(),
						List.of(new Pos3(-136, 10, 28)),
						List.of(new Pos3(-131, 10, 30), new Pos3(-139, 10, 32), new Pos3(-126, 10, 32), new Pos3(-135, 10, 31))),
				new RoomDefinition("f2_21_or1", "room.hospital.f2_21", Zone.F2, Tier.TIER2_F2, 17,
						Set.of(Tag.DOCTOR_OFFICE),
						List.of(new Pos3(-168, 19, 6)),
						List.of(new Pos3(-167, 19, 8), new Pos3(-170, 19, 13), new Pos3(-166, 19, 12))),
				new RoomDefinition("f2_22_or2", "room.hospital.f2_22", Zone.F2, Tier.TIER2_F2, 28,
						Set.of(Tag.DOCTOR_OFFICE),
						List.of(new Pos3(-160, 19, 6)),
						List.of(new Pos3(-162, 19, 7), new Pos3(-157, 19, 12), new Pos3(-162, 19, 13), new Pos3(-159, 19, 9))),
				new RoomDefinition("f2_23_icu", "room.hospital.f2_23", Zone.F2, Tier.TIER2_F2, 23,
						Set.of(Tag.DOCTOR_OFFICE),
						List.of(new Pos3(-150, 19, 16)),
						List.of(new Pos3(-147, 19, 15), new Pos3(-141, 19, 13), new Pos3(-143, 19, 17), new Pos3(-144, 19, 14))),
				new RoomDefinition("f2_24_lab_a", "room.hospital.f2_24", Zone.F2, Tier.TIER2_F2, 20,
						Set.of(Tag.DOCTOR_OFFICE),
						List.of(new Pos3(-145, 19, 0)),
						List.of(new Pos3(-142, 19, -5), new Pos3(-149, 19, -3), new Pos3(-146, 19, -7), new Pos3(-145, 19, -2))),
				new RoomDefinition("f2_25_infectious", "room.hospital.f2_25", Zone.F2, Tier.TIER2_F2, 45,
						Set.of(Tag.DOCTOR_OFFICE, Tag.ALWAYS_UNLOCKED_WINDOW_ROOM),
						List.of(new Pos3(-166, 19, -9), new Pos3(-164, 19, 0), new Pos3(-158, 19, -9)),
						List.of(new Pos3(-167, 19, -2))),
				new RoomDefinition("f2_26_lounge", "room.hospital.f2_26", Zone.F2, Tier.TIER2_F2, 21,
						Set.of(Tag.DOCTOR_OFFICE),
						List.of(new Pos3(-127, 19, 24)),
						List.of(new Pos3(-133, 19, 26), new Pos3(-126, 19, 28), new Pos3(-130, 19, 28))),
				new RoomDefinition("f2_27_break", "room.hospital.f2_27", Zone.F2, Tier.TIER2_F2, 19,
						Set.of(),
						List.of(new Pos3(-152, 19, 22)),
						List.of(new Pos3(-151, 19, 24), new Pos3(-155, 19, 27), new Pos3(-154, 19, 24))),
				new RoomDefinition("f2_28_locker", "room.hospital.f2_28", Zone.F2, Tier.TIER2_F2, 17,
						Set.of(Tag.ALWAYS_UNLOCKED_WINDOW_ROOM),
						List.of(new Pos3(-142, 19, 24)),
						List.of(new Pos3(-145, 19, 25))),
				new RoomDefinition("f2_29_morgue", "room.hospital.f2_29", Zone.F2, Tier.TIER2_F2, 14,
						Set.of(Tag.DOCTOR_OFFICE),
						List.of(new Pos3(-133, 19, 15)),
						List.of(new Pos3(-136, 19, 16), new Pos3(-137, 19, 14))),
				new RoomDefinition("f2_30_tech", "room.hospital.f2_30", Zone.F2, Tier.TIER2_F2, 28,
						Set.of(Tag.TECH, Tag.ALWAYS_UNLOCKED_WINDOW_ROOM),
						List.of(new Pos3(-145, 19, 6)),
						List.of(new Pos3(-145, 19, 9))),
				new RoomDefinition("b1_01_boiler", "room.hospital.b1_01", Zone.B1, Tier.TIER2_B1, 24,
						Set.of(Tag.TECH, Tag.ALWAYS_UNLOCKED_WINDOW_ROOM),
						List.of(new Pos3(-169, 1, 2)),
						List.of(new Pos3(-171, 1, -12))),
				new RoomDefinition("b1_02_control", "room.hospital.b1_02", Zone.B1, Tier.TIER2_B1, 20,
						Set.of(Tag.TECH, Tag.ALWAYS_UNLOCKED_WINDOW_ROOM),
						List.of(new Pos3(-156, 1, -10)),
						List.of(new Pos3(-158, 1, -10))),
				new RoomDefinition("b1_03_electrical", "room.hospital.b1_03", Zone.B1, Tier.TIER2_B1, 28,
						Set.of(Tag.TECH, Tag.ELECTRICAL_PANEL_ROOM),
						List.of(new Pos3(-150, 1, -10)),
						List.of(new Pos3(-149, 1, -6), new Pos3(-148, 1, -10))),
				new RoomDefinition("b1_04_storage_a", "room.hospital.b1_04", Zone.B1, Tier.TIER2_B1, 49,
						Set.of(),
						List.of(new Pos3(-169, 1, 10)),
						List.of(new Pos3(-168, 1, 5), new Pos3(-162, 1, 8), new Pos3(-167, 1, 9), new Pos3(-163, 1, 4))),
				new RoomDefinition("b1_05_storage_b", "room.hospital.b1_05", Zone.B1, Tier.TIER2_B1, 20,
						Set.of(),
						List.of(new Pos3(-152, 1, 10)),
						List.of(new Pos3(-151, 1, 6), new Pos3(-155, 1, 9), new Pos3(-154, 1, 3), new Pos3(-150, 1, 9))),
				new RoomDefinition("b1_06_workshop", "room.hospital.b1_06", Zone.B1, Tier.TIER2_B1, 38,
						Set.of(Tag.TECH),
						List.of(new Pos3(-147, 1, 18), new Pos3(-139, 1, 14)),
						List.of(new Pos3(-143, 1, 16), new Pos3(-146, 1, 20), new Pos3(-140, 1, 20), new Pos3(-145, 1, 13))),
				new RoomDefinition("b1_07_crematorium", "room.hospital.b1_07", Zone.B1, Tier.TIER2_B1, 22,
						Set.of(),
						List.of(new Pos3(-133, 1, 14)),
						List.of(new Pos3(-130, 1, 16), new Pos3(-128, 1, 13), new Pos3(-131, 1, 13))),
				new RoomDefinition("b1_09_tech_b1", "room.hospital.b1_09", Zone.B1, Tier.TIER2_B1, 55,
						Set.of(Tag.TECH, Tag.ALWAYS_UNLOCKED_WINDOW_ROOM),
						List.of(new Pos3(-147, 1, 24), new Pos3(-131, 1, 24)),
						List.of(new Pos3(-140, 1, 24)))
		);

		List<ZoneGate> gates = List.of(
				new ZoneGate("ZONE_BASEMENT", Zone.B1, List.of(
						new Pos3(-156, 10, 20), // W1 F1->B1
						new Pos3(-131, 10, 6)   // E1 F1->B1
				)),
				new ZoneGate("ZONE_ROOF", Zone.ROOF, List.of(
						new Pos3(-156, 28, 20), // W3 F2->Roof
						new Pos3(-131, 28, 6)   // E3 F2->Roof
				))
		);

		List<CorridorSpawn> corridors = List.of(
				new CorridorSpawn("f1_c01", Zone.F1, new Pos3(-162, 10, 5), true), // F1 hallway
				new CorridorSpawn("f1_c02", Zone.F1, new Pos3(-154, 10, 14), true), // F1 hallway
				new CorridorSpawn("f1_c03", Zone.F1, new Pos3(-140, 10, 1), true), // F1 hallway
				new CorridorSpawn("f1_c04", Zone.F1, new Pos3(-136, 10, 10), true), // F1 hallway
				new CorridorSpawn("f1_c05", Zone.F1, new Pos3(-131, 10, 19), true), // F1 hallway
				new CorridorSpawn("f1_c06", Zone.F1, new Pos3(-163, 10, 13), true), // F1 hallway
				new CorridorSpawn("f1_c07", Zone.F1, new Pos3(-148, 10, 25), true), // F1 hallway
				new CorridorSpawn("f1_c08", Zone.F1, new Pos3(-135, 10, 3), true), // F1 hallway
				new CorridorSpawn("f1_c09", Zone.F1, new Pos3(-168, 10, -5), true), // F1 hallway
				new CorridorSpawn("f1_c10", Zone.F1, new Pos3(-154, 10, -4), true), // F1 hallway
				new CorridorSpawn("f1_c11", Zone.F1, new Pos3(-131, 10, 14), true), // F1 hallway
				new CorridorSpawn("f1_c12", Zone.F1, new Pos3(-124, 10, 18), true), // F1 hallway
				new CorridorSpawn("f1_c13", Zone.F1, new Pos3(-134, 10, -13), true), // F1 hallway
				new CorridorSpawn("f1_c14", Zone.F1, new Pos3(-146, 10, -13), true), // F1 hallway
				new CorridorSpawn("f1_c15", Zone.F1, new Pos3(-121, 10, 7), true), // F1 hallway
				new CorridorSpawn("f1_c16", Zone.F1, new Pos3(-137, 10, 26), true), // F1 hallway
				new CorridorSpawn("f1_c17", Zone.F1, new Pos3(-148, 10, 4), true), // F1 hallway
				new CorridorSpawn("f1_c18", Zone.F1, new Pos3(-170, 10, -13), true), // F1 hallway
				new CorridorSpawn("f1_c19", Zone.F1, new Pos3(-154, 10, -14), true), // F1 hallway
				new CorridorSpawn("f1_c20", Zone.F1, new Pos3(-160, 10, -9), true), // F1 hallway
				new CorridorSpawn("f1_c21", Zone.F1, new Pos3(-135, 10, -5), true), // F1 hallway
				new CorridorSpawn("f1_c22", Zone.F1, new Pos3(-155, 10, 27), true), // F1 hallway
				new CorridorSpawn("f1_c23", Zone.F1, new Pos3(-129, 10, 7), true), // F1 hallway
				new CorridorSpawn("f1_c24", Zone.F1, new Pos3(-161, 10, -2), true), // F1 hallway
				new CorridorSpawn("f1_c25", Zone.F1, new Pos3(-141, 10, -8), true), // F1 hallway
				new CorridorSpawn("f1_c26", Zone.F1, new Pos3(-153, 10, 20), true), // F1 hallway
				new CorridorSpawn("f1_c27", Zone.F1, new Pos3(-137, 10, 18), true), // F1 hallway
				new CorridorSpawn("f1_c28", Zone.F1, new Pos3(-157, 10, 9), true), // F1 hallway
				new CorridorSpawn("f1_c29", Zone.F1, new Pos3(-151, 10, -9), true), // F1 hallway
				new CorridorSpawn("f1_c30", Zone.F1, new Pos3(-142, 10, 23), true), // F1 hallway
				new CorridorSpawn("f1_c31", Zone.F1, new Pos3(-140, 10, -13), true), // F1 hallway
				new CorridorSpawn("f1_c32", Zone.F1, new Pos3(-165, 10, -9), true), // F1 hallway
				new CorridorSpawn("f1_u01", Zone.F1, new Pos3(-169, 10, 10), true), // f1_16_kitchen (always-open room)
				new CorridorSpawn("f1_u02", Zone.F1, new Pos3(-165, 10, 6), true), // f1_16_kitchen (always-open room)
				new CorridorSpawn("f1_u03", Zone.F1, new Pos3(-171, 10, 6), true), // f1_16_kitchen (always-open room)
				new CorridorSpawn("f1_u04", Zone.F1, new Pos3(-144, 10, 16), true), // f1_17_ward_b (always-open room)
				new CorridorSpawn("f1_u05", Zone.F1, new Pos3(-149, 10, 21), true), // f1_17_ward_b (always-open room)
				new CorridorSpawn("f1_u06", Zone.F1, new Pos3(-141, 10, 21), true), // f1_17_ward_b (always-open room)
				new CorridorSpawn("f1_u07", Zone.F1, new Pos3(-128, 10, 24), true), // f1_18_dressing (always-open room)
				new CorridorSpawn("f1_u08", Zone.F1, new Pos3(-131, 10, 26), true), // f1_18_dressing (always-open room)
				new CorridorSpawn("f1_u09", Zone.F1, new Pos3(-127, 10, 27), true), // f1_18_dressing (always-open room)
				new CorridorSpawn("f1_u10", Zone.F1, new Pos3(-145, 10, -4), true), // f1_19_isolation (always-open room)
				new CorridorSpawn("f1_u11", Zone.F1, new Pos3(-140, 10, -2), true), // f1_19_isolation (always-open room)
				new CorridorSpawn("f1_u12", Zone.F1, new Pos3(-148, 10, -1), true), // f1_19_isolation (always-open room)
				new CorridorSpawn("f1_u13", Zone.F1, new Pos3(-124, 10, 12), true), // f1_33_archive (always-open room)
				new CorridorSpawn("f1_u14", Zone.F1, new Pos3(-131, 10, 10), true), // f1_33_archive (always-open room)
				new CorridorSpawn("f1_u15", Zone.F1, new Pos3(-127, 10, 10), true), // f1_33_archive (always-open room)
				new CorridorSpawn("f2_c01", Zone.F2, new Pos3(-163, 19, 3), true), // F2 hallway
				new CorridorSpawn("f2_c02", Zone.F2, new Pos3(-156, 19, 3), true), // F2 hallway
				new CorridorSpawn("f2_c03", Zone.F2, new Pos3(-152, 19, 12), true), // F2 hallway
				new CorridorSpawn("f2_c04", Zone.F2, new Pos3(-146, 19, -11), true), // F2 hallway
				new CorridorSpawn("f2_c05", Zone.F2, new Pos3(-161, 19, -12), true), // F2 hallway
				new CorridorSpawn("f2_c06", Zone.F2, new Pos3(-157, 19, 19), true), // F2 hallway
				new CorridorSpawn("f2_c07", Zone.F2, new Pos3(-136, 19, 21), true), // F2 hallway
				new CorridorSpawn("f2_c08", Zone.F2, new Pos3(-150, 19, 19), true), // F2 hallway
				new CorridorSpawn("f2_c09", Zone.F2, new Pos3(-134, 19, 3), true), // F2 hallway
				new CorridorSpawn("f2_c10", Zone.F2, new Pos3(-134, 19, -11), true), // F2 hallway
				new CorridorSpawn("f2_c11", Zone.F2, new Pos3(-126, 19, 11), true), // F2 hallway
				new CorridorSpawn("f2_c12", Zone.F2, new Pos3(-145, 19, 2), true), // F2 hallway
				new CorridorSpawn("f2_c13", Zone.F2, new Pos3(-170, 19, -6), true), // F2 hallway
				new CorridorSpawn("f2_c14", Zone.F2, new Pos3(-126, 19, 22), true), // F2 hallway
				new CorridorSpawn("f2_c15", Zone.F2, new Pos3(-137, 19, 11), true), // F2 hallway
				new CorridorSpawn("f2_c16", Zone.F2, new Pos3(-171, 19, 5), true), // F2 hallway
				new CorridorSpawn("f2_c17", Zone.F2, new Pos3(-153, 19, -14), true), // F2 hallway
				new CorridorSpawn("f2_c18", Zone.F2, new Pos3(-171, 19, -13), true), // F2 hallway
				new CorridorSpawn("f2_c19", Zone.F2, new Pos3(-131, 19, 16), true), // F2 hallway
				new CorridorSpawn("f2_c20", Zone.F2, new Pos3(-143, 19, 21), true), // F2 hallway
				new CorridorSpawn("f2_c21", Zone.F2, new Pos3(-140, 19, -13), true), // F2 hallway
				new CorridorSpawn("f2_c22", Zone.F2, new Pos3(-135, 19, -5), true), // F2 hallway
				new CorridorSpawn("f2_c23", Zone.F2, new Pos3(-151, 19, 6), true), // F2 hallway
				new CorridorSpawn("f2_c24", Zone.F2, new Pos3(-131, 19, 8), true), // F2 hallway
				new CorridorSpawn("f2_c25", Zone.F2, new Pos3(-140, 19, 4), true), // F2 hallway
				new CorridorSpawn("f2_c26", Zone.F2, new Pos3(-171, 19, -1), true), // F2 hallway
				new CorridorSpawn("f2_c27", Zone.F2, new Pos3(-166, 19, -11), true), // F2 hallway
				new CorridorSpawn("f2_c28", Zone.F2, new Pos3(-156, 19, -10), true), // F2 hallway
				new CorridorSpawn("f2_u01", Zone.F2, new Pos3(-167, 19, -2), true), // f2_25_infectious (always-open room)
				new CorridorSpawn("f2_u02", Zone.F2, new Pos3(-157, 19, -7), true), // f2_25_infectious (always-open room)
				new CorridorSpawn("f2_u03", Zone.F2, new Pos3(-160, 19, -1), true), // f2_25_infectious (always-open room)
				new CorridorSpawn("f2_u04", Zone.F2, new Pos3(-145, 19, 25), true), // f2_28_locker (always-open room)
				new CorridorSpawn("f2_u05", Zone.F2, new Pos3(-142, 19, 26), true), // f2_28_locker (always-open room)
				new CorridorSpawn("f2_u06", Zone.F2, new Pos3(-145, 19, 9), true), // f2_30_tech (always-open room)
				new CorridorSpawn("f2_u07", Zone.F2, new Pos3(-141, 19, 11), true), // f2_30_tech (always-open room)
				new CorridorSpawn("f2_u08", Zone.F2, new Pos3(-147, 19, 11), true), // f2_30_tech (always-open room)
				new CorridorSpawn("b1_c01", Zone.B1, new Pos3(-158, 1, 1), false), // B1 hallway
				new CorridorSpawn("b1_c02", Zone.B1, new Pos3(-144, 1, 3), false), // B1 hallway
				new CorridorSpawn("b1_c03", Zone.B1, new Pos3(-135, 1, 8), false), // B1 hallway
				new CorridorSpawn("b1_c04", Zone.B1, new Pos3(-158, 1, 13), false), // B1 hallway
				new CorridorSpawn("b1_c05", Zone.B1, new Pos3(-126, 1, 26), false), // B1 hallway
				new CorridorSpawn("b1_c06", Zone.B1, new Pos3(-151, 1, -13), false), // B1 hallway
				new CorridorSpawn("b1_c07", Zone.B1, new Pos3(-151, 1, 26), false), // B1 hallway
				new CorridorSpawn("b1_c08", Zone.B1, new Pos3(-137, 1, 20), false), // B1 hallway
				new CorridorSpawn("b1_c09", Zone.B1, new Pos3(-170, 1, 12), false), // B1 hallway
				new CorridorSpawn("b1_c10", Zone.B1, new Pos3(-148, 1, 16), false), // B1 hallway
				new CorridorSpawn("b1_c11", Zone.B1, new Pos3(-161, 1, -11), false), // B1 hallway
				new CorridorSpawn("b1_c12", Zone.B1, new Pos3(-126, 1, 10), false), // B1 hallway
				new CorridorSpawn("b1_c13", Zone.B1, new Pos3(-128, 1, 18), false), // B1 hallway
				new CorridorSpawn("b1_c14", Zone.B1, new Pos3(-152, 1, -4), false), // B1 hallway
				new CorridorSpawn("b1_c15", Zone.B1, new Pos3(-142, 1, 10), false), // B1 hallway
				new CorridorSpawn("b1_c16", Zone.B1, new Pos3(-155, 1, 20), false), // B1 hallway
				new CorridorSpawn("b1_u01", Zone.B1, new Pos3(-171, 1, -12), false), // b1_01_boiler (always-open room)
				new CorridorSpawn("b1_u02", Zone.B1, new Pos3(-166, 1, 1), false), // b1_01_boiler (always-open room)
				new CorridorSpawn("b1_u03", Zone.B1, new Pos3(-162, 1, -14), false), // b1_01_boiler (always-open room)
				new CorridorSpawn("b1_u04", Zone.B1, new Pos3(-158, 1, -10), false), // b1_02_control (always-open room)
				new CorridorSpawn("b1_u05", Zone.B1, new Pos3(-160, 1, -5), false), // b1_02_control (always-open room)
				new CorridorSpawn("b1_u06", Zone.B1, new Pos3(-160, 1, -14), false), // b1_02_control (always-open room)
				new CorridorSpawn("b1_u07", Zone.B1, new Pos3(-140, 1, 24), false), // b1_09_tech_b1 (always-open room)
				new CorridorSpawn("b1_u08", Zone.B1, new Pos3(-133, 1, 26), false), // b1_09_tech_b1 (always-open room)
				new CorridorSpawn("b1_u09", Zone.B1, new Pos3(-145, 1, 23), false), // b1_09_tech_b1 (always-open room)
				new CorridorSpawn("r_c01", Zone.ROOF, new Pos3(-137, 28, 11), false), // ROOF hallway
				new CorridorSpawn("r_c02", Zone.ROOF, new Pos3(-133, 28, 19), false), // ROOF hallway
				new CorridorSpawn("r_c03", Zone.ROOF, new Pos3(-171, 28, -14), false), // ROOF hallway
				new CorridorSpawn("r_c04", Zone.ROOF, new Pos3(-165, 28, 13), false), // ROOF hallway
				new CorridorSpawn("r_c05", Zone.ROOF, new Pos3(-126, 28, -14), false), // ROOF hallway
				new CorridorSpawn("r_c06", Zone.ROOF, new Pos3(-149, 28, -9), false), // ROOF hallway
				new CorridorSpawn("r_c07", Zone.ROOF, new Pos3(-151, 28, 27), false), // ROOF hallway
				new CorridorSpawn("r_c08", Zone.ROOF, new Pos3(-151, 28, 6), false), // ROOF hallway
				new CorridorSpawn("r_c09", Zone.ROOF, new Pos3(-135, 28, -3), false), // ROOF hallway
				new CorridorSpawn("r_c10", Zone.ROOF, new Pos3(-171, 28, 0), false), // ROOF hallway
				new CorridorSpawn("r_c11", Zone.ROOF, new Pos3(-161, 28, -7), false), // ROOF hallway
				new CorridorSpawn("r_c12", Zone.ROOF, new Pos3(-126, 28, 7), false), // ROOF hallway
				new CorridorSpawn("r_c13", Zone.ROOF, new Pos3(-138, 28, -14), false), // ROOF hallway
				new CorridorSpawn("r_c14", Zone.ROOF, new Pos3(-146, 28, 17), false), // ROOF hallway
				new CorridorSpawn("s_c01", Zone.SEWER, new Pos3(-149, -5, 14), false), // SEWER hallway
				new CorridorSpawn("s_c02", Zone.SEWER, new Pos3(-143, -5, 14), false), // SEWER hallway
				new CorridorSpawn("s_c03", Zone.SEWER, new Pos3(-164, -5, -10), false), // SEWER hallway
				new CorridorSpawn("s_c04", Zone.SEWER, new Pos3(-128, -5, 22), false), // SEWER hallway
				new CorridorSpawn("s_c05", Zone.SEWER, new Pos3(-162, -5, 5), false), // SEWER hallway
				new CorridorSpawn("s_c06", Zone.SEWER, new Pos3(-146, -5, 3), false), // SEWER hallway
				new CorridorSpawn("s_c07", Zone.SEWER, new Pos3(-139, -5, 24), false), // SEWER hallway
				new CorridorSpawn("s_c08", Zone.SEWER, new Pos3(-154, -5, 4), false) // SEWER hallway
		);

		return new RoomCatalog(rooms, gates, corridors);
	}
}
