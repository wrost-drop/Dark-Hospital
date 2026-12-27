package com.hospital.doctor;

import com.hospital.HospitalMod;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.network.HospitalPayloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Emits fading DbD scratch mark crack decals (5.0s default) on floor AND adjacent walls
 * when a Survivor sprints. Uses tracked per-tick (x, z) position deltas instead of
 * ServerPlayer.getDeltaMovement() (which is always zero on server for player motion).
 * By default, ONLY the Doctor receives ScratchMarkSpawnPayload.
 */
public final class ScratchMarkManager {
	public static final byte FACE_FLOOR_UP = 0;
	public static final byte FACE_WALL_NORTH = 1; // wall is NORTH of player -> decal faces SOUTH (+Z)
	public static final byte FACE_WALL_SOUTH = 2; // wall is SOUTH of player -> decal faces NORTH (-Z)
	public static final byte FACE_WALL_WEST = 3;  // wall is WEST of player  -> decal faces EAST (+X)
	public static final byte FACE_WALL_EAST = 4;  // wall is EAST of player  -> decal faces WEST (-X)

	private static final double BROADCAST_RANGE_SQ = 48.0 * 48.0;
	private static final double MIN_SPRINT_DIST_SQ = 0.001;
	private static final Random RNG = new Random();
	private static final Map<UUID, Integer> COOLDOWNS = new HashMap<>();
	private static final Map<UUID, double[]> LAST_POS = new HashMap<>();
	private static final BlockPos.MutableBlockPos MUT_POS = new BlockPos.MutableBlockPos();
	private static final Direction[] HORIZ_DIRS = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

	private ScratchMarkManager() {
	}

	public static boolean shouldEmit(
			MatchState state,
			PlayerRole role,
			SurvivorHealthState health,
			boolean sprinting,
			boolean onGround,
			double horizSpeedSq
	) {
		if (state != MatchState.ACTIVE || role != PlayerRole.SURVIVOR) {
			return false;
		}
		if (health != SurvivorHealthState.HEALTHY && health != SurvivorHealthState.INJURED) {
			return false;
		}
		return sprinting && onGround && horizSpeedSq > MIN_SPRINT_DIST_SQ;
	}

	public static double updateAndComputeMoveDistSq(UUID playerId, double x, double z) {
		double[] prev = LAST_POS.get(playerId);
		if (prev == null) {
			LAST_POS.put(playerId, new double[]{x, z});
			return 0.0;
		}
		double dx = x - prev[0];
		double dz = z - prev[1];
		prev[0] = x;
		prev[1] = z;
		return dx * dx + dz * dz;
	}

	public static void tick(MinecraftServer server) {
		MatchState state = HospitalMod.getMatchManager().getState();
		if (state != MatchState.ACTIVE) {
			return;
		}
		HospitalConfig cfg = HospitalMod.getConfig();
		int durationTicks = HospitalConfig.secondsToTicks(cfg.scratchMarkDurationSeconds);

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			UUID id = player.getUUID();
			if (!player.isAlive() || player.isSpectator()) {
				LAST_POS.remove(id);
				COOLDOWNS.remove(id);
				continue;
			}
			double px = player.getX();
			double py = player.getY();
			double pz = player.getZ();
			double horizDistSq = updateAndComputeMoveDistSq(id, px, pz);

			PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(id);
			PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(id);

			if (!shouldEmit(state, role, data.getHealthState(), player.isSprinting(), player.onGround(), horizDistSq)) {
				COOLDOWNS.remove(id);
				continue;
			}

			int cd = COOLDOWNS.getOrDefault(id, 0);
			if (cd > 0) {
				COOLDOWNS.put(id, cd - 1);
				continue;
			}
			COOLDOWNS.put(id, 3 + RNG.nextInt(2)); // 3-4 ticks between bursts

			ServerLevel level = player.serverLevel();
			// 2 floor decals directly around the Survivor's feet
			for (int k = 0; k < 2; k++) {
				double ox = (RNG.nextDouble() - 0.5) * 1.1;
				double oz = (RNG.nextDouble() - 0.5) * 1.1;
				emitMark(level, px + ox, py, pz + oz,
						(float) (RNG.nextDouble() * Math.PI * 2.0), durationTicks, (byte) RNG.nextInt(4), FACE_FLOOR_UP, cfg);
			}

			// 1-2 adjacent wall-hugging decals on nearby solid walls (DbD style)
			int bx = player.blockPosition().getX();
			int by = player.blockPosition().getY();
			int bz = player.blockPosition().getZ();
			int wallEmitted = 0;
			for (Direction dir : HORIZ_DIRS) {
				if (wallEmitted >= 2) {
					break;
				}
				int dy = RNG.nextBoolean() ? 0 : 1;
				MUT_POS.set(bx + dir.getStepX(), by + dy, bz + dir.getStepZ());
				if (!level.isLoaded(MUT_POS)) {
					continue;
				}
				BlockState st = level.getBlockState(MUT_POS);
				if (!st.isSolidRender(level, MUT_POS)) {
					continue;
				}
				double wx = MUT_POS.getX() + 0.5;
				double wy = MUT_POS.getY() + 0.5 + (RNG.nextDouble() - 0.5) * 0.3;
				double wz = MUT_POS.getZ() + 0.5;
				byte face = switch (dir) {
					case NORTH -> {
						wz = MUT_POS.getZ() + 1.03;
						yield FACE_WALL_NORTH;
					}
					case SOUTH -> {
						wz = MUT_POS.getZ() - 0.03;
						yield FACE_WALL_SOUTH;
					}
					case WEST -> {
						wx = MUT_POS.getX() + 1.03;
						yield FACE_WALL_WEST;
					}
					case EAST -> {
						wx = MUT_POS.getX() - 0.03;
						yield FACE_WALL_EAST;
					}
					default -> FACE_FLOOR_UP;
				};
				emitMark(level, wx, wy, wz, 0.0f, durationTicks, (byte) RNG.nextInt(4), face, cfg);
				wallEmitted++;
			}
		}
	}

	private static void emitMark(
			ServerLevel level, double x, double y, double z,
			float yawRad, int durationTicks, byte variant, byte face, HospitalConfig cfg
	) {
		HospitalPayloads.ScratchMarkSpawnPayload payload = new HospitalPayloads.ScratchMarkSpawnPayload(
				x, y, z, yawRad, durationTicks, variant, face
		);
		for (ServerPlayer recipient : level.players()) {
			if (recipient.distanceToSqr(x, y, z) > BROADCAST_RANGE_SQ) {
				continue;
			}
			if (cfg.scratchMarksDoctorOnly
					&& HospitalMod.getMatchManager().getRoleManager().getRole(recipient.getUUID()) != PlayerRole.DOCTOR) {
				continue;
			}
			ServerPlayNetworking.send(recipient, payload);
		}
	}

	public static void onPlayerDisconnect(UUID playerId) {
		COOLDOWNS.remove(playerId);
		LAST_POS.remove(playerId);
	}

	public static void resetAll() {
		COOLDOWNS.clear();
		LAST_POS.clear();
	}
}
