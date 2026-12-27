package com.hospital.aura;

import com.hospital.network.HospitalPayloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Authoritative registry of exit aura markers (and future Phase 5 real escape blocks).
 * Broadcasts compact exit position/type/status lists to clients for Doctor red exit auras
 * and Phase 6 HUD exit status icons.
 */
public final class ExitAuraRegistry {
	private static final Map<BlockPos, ExitMarkerRecord> MARKERS = new HashMap<>();

	private ExitAuraRegistry() {
	}

	private static final class ExitMarkerRecord {
		final BlockPos pos;
		final ServerLevel level;
		ExitType type;
		ExitStatus status = ExitStatus.INACTIVE;

		ExitMarkerRecord(BlockPos pos, ServerLevel level, ExitType type) {
			this.pos = pos.immutable();
			this.level = level;
			this.type = type;
		}
	}

	public static void registerMarker(ServerLevel level, BlockPos pos, ExitType type) {
		if (level == null || pos == null) {
			return;
		}
		BlockPos imm = pos.immutable();
		ExitMarkerRecord existing = MARKERS.get(imm);
		if (existing == null || existing.level != level) {
			MARKERS.put(imm, new ExitMarkerRecord(imm, level, type));
		} else {
			existing.type = type;
		}
		broadcastAll(level.getServer());
	}

	public static void unregisterMarker(MinecraftServer server, BlockPos pos) {
		if (pos == null) {
			return;
		}
		if (MARKERS.remove(pos) != null && server != null) {
			broadcastAll(server);
		}
	}

	public static void updateType(ServerLevel level, BlockPos pos, ExitType type) {
		ExitMarkerRecord rec = MARKERS.get(pos);
		if (rec != null && rec.level == level) {
			rec.type = type;
		} else {
			BlockPos imm = pos.immutable();
			MARKERS.put(imm, new ExitMarkerRecord(imm, level, type));
		}
		broadcastAll(level.getServer());
	}

	public static void setStatus(MinecraftServer server, BlockPos pos, ExitStatus status) {
		ExitMarkerRecord rec = MARKERS.get(pos);
		if (rec != null && rec.status != status) {
			rec.status = status;
			broadcastAll(server);
		}
	}

	public static void setStatusByType(MinecraftServer server, ExitType type, ExitStatus status) {
		boolean changed = false;
		for (ExitMarkerRecord rec : MARKERS.values()) {
			if (rec.type == type && rec.status != status) {
				rec.status = status;
				changed = true;
			}
		}
		if (changed) {
			broadcastAll(server);
		}
	}

	public static void setMatchActive(MinecraftServer server, boolean active) {
		for (ExitMarkerRecord rec : MARKERS.values()) {
			if (rec.level.isLoaded(rec.pos)) {
				net.minecraft.world.level.block.state.BlockState st = rec.level.getBlockState(rec.pos);
				if (st.getBlock() instanceof com.hospital.block.ExitAuraMarkerBlock
						&& st.getValue(com.hospital.block.ExitAuraMarkerBlock.MATCH_HIDDEN) != active) {
					rec.level.setBlock(
							rec.pos,
							st.setValue(com.hospital.block.ExitAuraMarkerBlock.MATCH_HIDDEN, active),
							net.minecraft.world.level.block.Block.UPDATE_CLIENTS
					);
				}
			}
		}
	}

	public static void clearServerState() {
		MARKERS.clear();
	}

	public static void resetAll(MinecraftServer server) {
		for (ExitMarkerRecord rec : MARKERS.values()) {
			rec.status = ExitStatus.INACTIVE;
		}
		setMatchActive(server, false);
		broadcastAll(server);
	}

	public static void syncAllToPlayer(ServerPlayer player) {
		if (player == null) {
			return;
		}
		ServerPlayNetworking.send(player, buildPayload());
	}

	public static void broadcastAll(MinecraftServer server) {
		if (server == null) {
			return;
		}
		HospitalPayloads.SyncExitMarkersPayload payload = buildPayload();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	private static HospitalPayloads.SyncExitMarkersPayload buildPayload() {
		List<HospitalPayloads.ExitMarkerEntry> list = new ArrayList<>(MARKERS.size());
		for (ExitMarkerRecord rec : MARKERS.values()) {
			list.add(new HospitalPayloads.ExitMarkerEntry(
					rec.pos, rec.type.getSerializedName(), rec.status.name()
			));
		}
		return new HospitalPayloads.SyncExitMarkersPayload(list);
	}
}
