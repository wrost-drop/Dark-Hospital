package com.hospital.objective;

import com.hospital.HospitalMod;
import com.hospital.block.PalletBlock;
import com.hospital.block.WindowBlock;
import com.hospital.chair.ElectricChairManager;
import com.hospital.combat.HealingManager;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.escape.helicopter.HelicopterManager;
import com.hospital.network.HospitalPayloads;
import com.hospital.pallet.PalletManager;
import com.hospital.window.VaultManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Authoritative manager for Special Slot (Slot 1) active items:
 * - Medkit: routes RMB hold to HealingManager self-heal (75% speed, 16 charges)
 * - Pebble: throws single-use ballistic stone that stuns the Doctor for 1.0s (no blindness)
 */
public final class SpecialItemManager {
	private static final Map<UUID, ActivePebble> ACTIVE_PEBBLES = new HashMap<>();
	private static final BlockPos.MutableBlockPos PROBE_POS = new BlockPos.MutableBlockPos();

	private SpecialItemManager() {
	}

	private static final class ActivePebble {
		final UUID id;
		final UUID throwerId;
		final ServerLevel level;
		PebbleBallistics.State state;

		ActivePebble(UUID id, UUID throwerId, ServerLevel level, PebbleBallistics.State state) {
			this.id = id;
			this.throwerId = throwerId;
			this.level = level;
			this.state = state;
		}
	}

	public static void handleUseInput(ServerPlayer player, boolean holding) {
		if (player == null) {
			return;
		}
		if (!holding) {
			HealingManager.handleSelfHealHold(player, false);
			return;
		}
		if (!player.isAlive() || player.isSpectator()) {
			return;
		}
		if (HospitalMod.getMatchManager().getState() != MatchState.ACTIVE) {
			return;
		}
		UUID id = player.getUUID();
		if (HospitalMod.getMatchManager().getRoleManager().getRole(id) != PlayerRole.SURVIVOR) {
			return;
		}
		PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(id);
		SurvivorHealthState hs = data.getHealthState();
		if (hs != SurvivorHealthState.HEALTHY && hs != SurvivorHealthState.INJURED) {
			return;
		}
		if (data.isInVent()
				|| VaultManager.isVaulting(id)
				|| ElectricChairManager.isRescuing(id)
				|| HelicopterManager.isPlayerInHelicopter(id)) {
			return;
		}
		if (SurvivorInventoryManager.getSelectedSlot(id) != 0) {
			return;
		}
		ObjectiveItemInstance special = SurvivorInventoryManager.getSpecialItem(id);
		if (special == null || special.charges() <= 0) {
			return;
		}

		if (special.type() == ObjectiveItemType.MEDKIT) {
			HealingManager.handleSelfHealHold(player, true);
		} else if (special.type() == ObjectiveItemType.PEBBLE) {
			throwPebble(player);
		}
	}

	private static void throwPebble(ServerPlayer player) {
		ObjectiveItemInstance removed = SurvivorInventoryManager.consumeSpecialItem(player);
		if (removed == null || removed.type() != ObjectiveItemType.PEBBLE) {
			return;
		}
		HospitalConfig cfg = HospitalMod.getConfig();
		Vec3 look = player.getLookAngle();
		double sx = player.getX() + look.x * 0.45;
		double sy = player.getEyeY() - 0.12 + look.y * 0.35;
		double sz = player.getZ() + look.z * 0.45;
		PebbleBallistics.State init = PebbleBallistics.initialState(
				sx, sy, sz, look.x, look.y, look.z, cfg.pebbleThrowSpeed
		);
		UUID projId = UUID.randomUUID();
		ActivePebble pebble = new ActivePebble(projId, player.getUUID(), player.serverLevel(), init);
		ACTIVE_PEBBLES.put(projId, pebble);

		player.serverLevel().playSound(null, sx, sy, sz,
				SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.75f, 0.78f);
		broadcastPebble(pebble.level, pebble, true);
	}

	public static void tick(MinecraftServer server) {
		if (ACTIVE_PEBBLES.isEmpty()) {
			return;
		}
		if (HospitalMod.getMatchManager().getState() != MatchState.ACTIVE) {
			resetAll(server);
			return;
		}
		HospitalConfig cfg = HospitalMod.getConfig();
		int stunTicks = HospitalConfig.secondsToTicks(cfg.pebbleStunSeconds);
		var roleMgr = HospitalMod.getMatchManager().getRoleManager();

		Iterator<Map.Entry<UUID, ActivePebble>> it = ACTIVE_PEBBLES.entrySet().iterator();
		while (it.hasNext()) {
			ActivePebble p = it.next().getValue();
			PebbleBallistics.State prev = p.state;
			PebbleBallistics.State next = PebbleBallistics.step(prev);

			// 1. Check solid wall collision fraction along swept segment (passes through air, windows, pallets)
			double wallHitT = findSolidWallFraction(p.level, prev.x(), prev.y(), prev.z(), next.x(), next.y(), next.z());

			// 2. Check swept segment vs every living DOCTOR bounding box (+margin), strictly before any solid wall!
			ServerPlayer hitDoctor = null;
			double bestDocT = wallHitT >= 0.0 ? wallHitT : 1.0001;
			for (ServerPlayer candidate : p.level.players()) {
				if (!candidate.isAlive() || candidate.isSpectator()) {
					continue;
				}
				if (roleMgr.getRole(candidate.getUUID()) != PlayerRole.DOCTOR) {
					continue;
				}
				if (roleMgr.getData(candidate.getUUID()).isInVent()) {
					continue;
				}
				AABB bb = candidate.getBoundingBox().inflate(PebbleBallistics.DOCTOR_HIT_MARGIN);
				double t = PebbleBallistics.segmentHitFraction(
						prev.x(), prev.y(), prev.z(),
						next.x(), next.y(), next.z(),
						bb.minX, bb.minY, bb.minZ,
						bb.maxX, bb.maxY, bb.maxZ
				);
				if (t >= 0.0 && t <= bestDocT) {
					bestDocT = t;
					hitDoctor = candidate;
				}
			}

			if (hitDoctor != null) {
				double hx = prev.x() + (next.x() - prev.x()) * bestDocT;
				double hy = prev.y() + (next.y() - prev.y()) * bestDocT;
				double hz = prev.z() + (next.z() - prev.z()) * bestDocT;
				PalletManager.applyExternalStun(hitDoctor, p.level, stunTicks, 0);
				p.level.playSound(null, hx, hy, hz,
						SoundEvents.STONE_HIT, SoundSource.PLAYERS, 1.0f, 0.85f);
				p.level.sendParticles(
						new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLESTONE.defaultBlockState()),
						hx, hy, hz, 16, 0.25, 0.25, 0.25, 0.10
				);
				p.state = next;
				broadcastPebble(p.level, p, false);
				it.remove();
				continue;
			}

			if (wallHitT >= 0.0 || next.ageTicks() >= PebbleBallistics.MAX_LIFE_TICKS) {
				if (wallHitT >= 0.0) {
					double wx = prev.x() + (next.x() - prev.x()) * wallHitT;
					double wy = prev.y() + (next.y() - prev.y()) * wallHitT;
					double wz = prev.z() + (next.z() - prev.z()) * wallHitT;
					p.level.playSound(null, wx, wy, wz,
							SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.55f, 1.25f);
					p.level.sendParticles(
							new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLESTONE.defaultBlockState()),
							wx, wy, wz, 6, 0.12, 0.12, 0.12, 0.05
					);
				}
				p.state = next;
				broadcastPebble(p.level, p, false);
				it.remove();
				continue;
			}

			p.state = next;
			broadcastPebble(p.level, p, true);
		}
	}

	private static double findSolidWallFraction(
			ServerLevel level,
			double x0, double y0, double z0,
			double x1, double y1, double z1
	) {
		int steps = 4;
		for (int i = 1; i <= steps; i++) {
			double t = i / (double) steps;
			double sx = x0 + (x1 - x0) * t;
			double sy = y0 + (y1 - y0) * t;
			double sz = z0 + (z1 - z0) * t;
			PROBE_POS.set(Math.floor(sx), Math.floor(sy), Math.floor(sz));
			if (!level.isLoaded(PROBE_POS)) {
				return t;
			}
			BlockState st = level.getBlockState(PROBE_POS);
			if (st.isAir() || st.getBlock() instanceof WindowBlock || st.getBlock() instanceof PalletBlock) {
				continue;
			}
			if (st.isSolidRender(level, PROBE_POS)) {
				return t;
			}
		}
		return -1.0;
	}

	private static void broadcastPebble(ServerLevel level, ActivePebble p, boolean active) {
		HospitalPayloads.PebbleProjectileSyncPayload payload = new HospitalPayloads.PebbleProjectileSyncPayload(
				p.id,
				p.state.x(), p.state.y(), p.state.z(),
				p.state.vx(), p.state.vy(), p.state.vz(),
				active
		);
		for (ServerPlayer player : level.players()) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	public static void resetAll(MinecraftServer server) {
		if (server != null && !ACTIVE_PEBBLES.isEmpty()) {
			for (ActivePebble p : ACTIVE_PEBBLES.values()) {
				broadcastPebble(p.level, p, false);
			}
		}
		ACTIVE_PEBBLES.clear();
	}

	public static void clearServerState() {
		ACTIVE_PEBBLES.clear();
	}
}
