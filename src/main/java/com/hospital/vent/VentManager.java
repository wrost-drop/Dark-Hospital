package com.hospital.vent;

import com.hospital.HospitalMod;
import com.hospital.anim.PlayerAnimBroadcaster;
import com.hospital.combat.CombatManager;
import com.hospital.combat.HealingManager;
import com.hospital.chair.ElectricChairManager;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.doctor.DoctorAbilityManager;
import com.hospital.network.HospitalPayloads;
import com.hospital.pallet.PalletManager;
import com.hospital.sound.ModSounds;
import com.hospital.window.VaultManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * Authoritative manager for concurrent-safe one-way top-down vents (F2 -> F1, V1-V4).
 * Uses VentSessionTracker keyed strictly by player UUID (zero per-hatch lock, zero cooldown).
 * Both Survivors and Doctor can traverse sequentially on consecutive ticks without conflicts.
 */
public final class VentManager {
	private static final VentSessionTracker TRACKER = new VentSessionTracker();

	private VentManager() {
	}

	public static boolean isInVent(UUID playerId) {
		return TRACKER.isInVent(playerId);
	}

	/**
	 * Computes {closeTicks, holdTicks, openTicks} for the vent blackout overlay so the screen
	 * remains 100% solid opaque black through the server teleport tick and a 12-tick settle buffer.
	 */
	public static int[] computeVentTransitionTicks(int totalTicks) {
		int safeTotal = Math.max(10, totalTicks);
		int closeTicks = Math.min(8, Math.max(2, safeTotal / 6));
		int postTeleportBlackoutTicks = 12;
		int holdTicks = Math.max(12, safeTotal - closeTicks + postTeleportBlackoutTicks);
		int openTicks = 14;
		return new int[]{closeTicks, holdTicks, openTicks};
	}

	public static int getActiveCount() {
		return TRACKER.activeCount();
	}

	public static boolean tryEnterVent(ServerPlayer player, BlockPos hatchPos, String ventId, Vec3 exitPos, float exitYaw) {
		if (player == null || !player.isAlive() || player.isSpectator() || exitPos == null) {
			return false;
		}
		if (HospitalMod.getMatchManager().getState() != MatchState.ACTIVE) {
			return false;
		}
		UUID id = player.getUUID();
		PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(id);
		if (role != PlayerRole.SURVIVOR && role != PlayerRole.DOCTOR) {
			return false;
		}
		PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(id);
		if (role == PlayerRole.SURVIVOR) {
			SurvivorHealthState hs = data.getHealthState();
			if (hs != SurvivorHealthState.HEALTHY && hs != SurvivorHealthState.INJURED) {
				return false;
			}
		}
		if (TRACKER.isInVent(id) || VaultManager.isVaulting(id)) {
			return false;
		}
		if (role == PlayerRole.DOCTOR && (PalletManager.isDoctorLocked(id) || CombatManager.isDoctorActionLocked(id))) {
			return false;
		}

		MinecraftServer server = player.getServer();
		if (server == null) {
			return false;
		}

		// Cancel any active actions cleanly before disappearing into the vent
		if (role == PlayerRole.DOCTOR) {
			DoctorAbilityManager.onDoctorStunned(player);
		} else {
			HealingManager.interruptForPlayer(server, id);
			ElectricChairManager.cancelRescueForPlayer(server, id);
		}
		PlayerAnimBroadcaster.clear(player);

		int totalTicks = HospitalConfig.secondsToTicks(HospitalMod.getConfig().ventTravelSeconds); // default 60t = 3.0s
		boolean entered = TRACKER.tryEnter(
				id, ventId,
				player.getX(), player.getY(), player.getZ(),
				exitPos.x, exitPos.y, exitPos.z,
				exitYaw, totalTicks
		);
		if (!entered) {
			return false;
		}

		data.setInVent(true);
		player.setInvisible(true);
		player.setDeltaMovement(Vec3.ZERO);
		player.hurtMarked = true;

		int[] transition = computeVentTransitionTicks(totalTicks);
		ServerPlayNetworking.send(player, new HospitalPayloads.EyeTransitionPayload(
				transition[0], transition[1], transition[2], "VENT"));

		ServerLevel level = player.serverLevel();
		level.playSound(null, hatchPos.getX() + 0.5, hatchPos.getY() + 0.5, hatchPos.getZ() + 0.5,
				ModSounds.VENT_OPEN, SoundSource.BLOCKS, 0.75f, 1.0f);
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				ModSounds.VENT_CRAWL, SoundSource.PLAYERS, 0.65f, 0.95f);

		broadcastVentState(server, id, true);
		return true;
	}

	public static void tick(MinecraftServer server) {
		if (TRACKER.activeCount() == 0) {
			return;
		}

		// Pin frozen players & emit quiet crawl sound halfway through
		for (VentSessionTracker.VentSession s : TRACKER.getAllSessions()) {
			ServerPlayer p = server.getPlayerList().getPlayer(s.playerId());
			if (p != null && p.isAlive()) {
				double dx = p.getX() - s.entryX();
				double dz = p.getZ() - s.entryZ();
				if (dx * dx + dz * dz > 0.01) {
					p.setPos(s.entryX(), s.entryY(), s.entryZ());
					p.hurtMarked = true;
				}
				p.setDeltaMovement(Vec3.ZERO);
				if (s.remainingTicks() == 30) {
					p.serverLevel().playSound(null, s.exitX(), s.exitY() + 1.0, s.exitZ(),
							ModSounds.VENT_CRAWL, SoundSource.PLAYERS, 0.55f, 1.05f);
				}
			}
		}

		List<VentSessionTracker.ExitCompletion> done = TRACKER.tick();
		for (VentSessionTracker.ExitCompletion c : done) {
			ServerPlayer p = server.getPlayerList().getPlayer(c.playerId());
			PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(c.playerId());
			data.setInVent(false);
			if (p != null) {
				p.setInvisible(false);
				p.teleportTo(p.serverLevel(), c.x(), c.y(), c.z(), c.yaw(), p.getXRot());
				p.setDeltaMovement(Vec3.ZERO);
				p.hurtMarked = true;
				p.serverLevel().playSound(null, c.x(), c.y() + 0.5, c.z(),
						ModSounds.VENT_OPEN, SoundSource.BLOCKS, 0.7f, 0.85f);
			}
			broadcastVentState(server, c.playerId(), false);
		}
	}

	public static void onPlayerDisconnect(ServerPlayer player) {
		if (player == null) {
			return;
		}
		UUID id = player.getUUID();
		VentSessionTracker.VentSession removed = TRACKER.remove(id);
		if (removed != null) {
			HospitalMod.getMatchManager().getRoleManager().getData(id).setInVent(false);
			player.setInvisible(false);
			if (player.getServer() != null) {
				broadcastVentState(player.getServer(), id, false);
			}
		}
	}

	public static void resetAll(MinecraftServer server) {
		if (server != null) {
			for (VentSessionTracker.VentSession s : TRACKER.getAllSessions()) {
				ServerPlayer p = server.getPlayerList().getPlayer(s.playerId());
				if (p != null) {
					p.setInvisible(false);
				}
				HospitalMod.getMatchManager().getRoleManager().getData(s.playerId()).setInVent(false);
				broadcastVentState(server, s.playerId(), false);
			}
		}
		TRACKER.clear();
	}

	public static void clearServerState() {
		TRACKER.clear();
	}

	public static void syncAllToPlayer(ServerPlayer player) {
		if (player == null) {
			return;
		}
		for (VentSessionTracker.VentSession s : TRACKER.getAllSessions()) {
			ServerPlayNetworking.send(player, new HospitalPayloads.VentTransitPayload(s.playerId(), true));
		}
	}

	private static void broadcastVentState(MinecraftServer server, UUID playerId, boolean inVent) {
		if (server == null) {
			return;
		}
		HospitalPayloads.VentTransitPayload payload = new HospitalPayloads.VentTransitPayload(playerId, inVent);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, payload);
		}
	}
}
