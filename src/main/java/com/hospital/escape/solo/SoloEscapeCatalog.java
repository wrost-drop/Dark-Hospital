package com.hospital.escape.solo;

import com.hospital.spawn.RoomCatalog;
import com.hospital.spawn.RoomDefinition.Zone;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Verified MAP/Hospital_Final spawn catalog for the 1v1 solo escape mechanic:
 * - 5 unobstructed exterior Floor 1 barred windows (excludes W1 bench & N1 reception)
 * - 22 B1 + SEWER corridor floor spots (excludes s_c01/s_c02 main sewer escape lane)
 */
public final class SoloEscapeCatalog {
	public record WindowCandidate(
			String id,
			BlockPos anchorPos,
			List<BlockPos> cells,
			Direction inwardFacing,
			double dropX,
			double dropY,
			double dropZ
	) {
		public BlockPos dropBlockPos() {
			return BlockPos.containing(dropX, dropY, dropZ);
		}
	}

	public record HatchCandidate(String id, String zone, BlockPos feetPos) {
	}

	private static final Set<String> EXCLUDED_SEWER_IDS = Set.of("s_c01", "s_c02");

	private static final List<WindowCandidate> WINDOWS = List.of(
			new WindowCandidate(
					"W2",
					new BlockPos(-172, 11, 9),
					List.of(
							new BlockPos(-172, 11, 9),
							new BlockPos(-172, 11, 8),
							new BlockPos(-172, 12, 8),
							new BlockPos(-172, 12, 9)
					),
					Direction.EAST,
					-173.4, 10.05, 9.0
			),
			new WindowCandidate(
					"N2",
					new BlockPos(-152, 11, -15),
					List.of(
							new BlockPos(-152, 11, -15),
							new BlockPos(-151, 11, -15),
							new BlockPos(-152, 12, -15),
							new BlockPos(-151, 12, -15)
					),
					Direction.SOUTH,
					-151.0, 10.05, -16.4
			),
			new WindowCandidate(
					"N3",
					new BlockPos(-146, 11, -15),
					List.of(
							new BlockPos(-146, 11, -15),
							new BlockPos(-145, 11, -15),
							new BlockPos(-146, 12, -15),
							new BlockPos(-145, 12, -15)
					),
					Direction.SOUTH,
					-145.0, 10.05, -16.4
			),
			new WindowCandidate(
					"S1",
					new BlockPos(-151, 11, 28),
					List.of(
							new BlockPos(-151, 11, 28),
							new BlockPos(-152, 11, 28),
							new BlockPos(-152, 12, 28),
							new BlockPos(-151, 12, 28)
					),
					Direction.NORTH,
					-151.0, 10.05, 29.4
			),
			new WindowCandidate(
					"S2",
					new BlockPos(-145, 11, 28),
					List.of(
							new BlockPos(-145, 11, 28),
							new BlockPos(-146, 11, 28),
							new BlockPos(-146, 12, 28),
							new BlockPos(-145, 12, 28)
					),
					Direction.NORTH,
					-145.0, 10.05, 29.4
			)
	);

	private static final List<HatchCandidate> HATCHES = buildHatchCandidates();

	private SoloEscapeCatalog() {
	}

	private static List<HatchCandidate> buildHatchCandidates() {
		RoomCatalog catalog = RoomCatalog.createDefaultHospitalCatalog();
		List<HatchCandidate> out = new ArrayList<>();
		for (RoomCatalog.CorridorSpawn cs : catalog.getCorridorSpawns()) {
			if (cs.zone() == Zone.B1 && cs.id().startsWith("b1_c")) {
				out.add(new HatchCandidate(cs.id(), "B1", new BlockPos(cs.pos().x(), cs.pos().y(), cs.pos().z())));
			} else if (cs.zone() == Zone.SEWER && !EXCLUDED_SEWER_IDS.contains(cs.id())) {
				out.add(new HatchCandidate(cs.id(), "SEWER", new BlockPos(cs.pos().x(), cs.pos().y(), cs.pos().z())));
			}
		}
		return Collections.unmodifiableList(out);
	}

	public static List<WindowCandidate> getWindowCandidates() {
		return WINDOWS;
	}

	public static List<HatchCandidate> getHatchCandidates() {
		return HATCHES;
	}
}
