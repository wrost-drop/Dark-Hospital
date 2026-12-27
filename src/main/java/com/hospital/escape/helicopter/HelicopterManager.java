package com.hospital.escape.helicopter;

import com.hospital.HospitalMod;
import com.hospital.aura.ExitAuraRegistry;
import com.hospital.aura.ExitStatus;
import com.hospital.aura.ExitType;
import com.hospital.chair.ElectricChairManager;
import com.hospital.combat.CombatManager;
import com.hospital.combat.HealingManager;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.NotificationService;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.escape.helicopter.HelicopterStateMachine.Phase;
import com.hospital.escape.helicopter.HelicopterStateMachine.TickResult;
import com.hospital.network.HospitalPayloads;
import com.hospital.objective.ObjectiveItemType;
import com.hospital.objective.SurvivorInventoryManager;
import com.hospital.sound.ModSounds;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Authoritative manager for the single-use Roof Helicopter escape.
 */
public final class HelicopterManager {
	public static final float HELI_SCALE = 1.80f;
	public static final int FLY_DURATION_TICKS = 60; // 3.0s placeholder fly-up
	private static final double INTERACT_REACH_SQ = 7.5 * 7.5;

	private static final HelicopterStateMachine SM = new HelicopterStateMachine(5);
	private static BlockPos heliPos = new BlockPos(-162, 28, 0);
	private static ServerLevel heliLevel = null;
	private static boolean placed = false;

	private static final Map<UUID, InstallHold> INSTALL_HOLDS = new HashMap<>();
	private static int syncTicker = 0;

	private static final class InstallHold {
		final UUID playerId;
		final ObjectiveItemType itemType;
		final double startX;
		final double startZ;
		final int totalTicks;
		int progressTicks = 0;

		InstallHold(UUID playerId, ObjectiveItemType itemType, double startX, double startZ, int totalTicks) {
			this.playerId = playerId;
			this.itemType = itemType;
			this.startX = startX;
			this.startZ = startZ;
			this.totalTicks = Math.max(1, totalTicks);
		}
	}

	private HelicopterManager() {
	}

	public static HelicopterStateMachine getStateMachine() {
		return SM;
	}

	public static BlockPos getHeliPos() {
		return heliPos;
	}

	public static boolean isPlayerInHelicopter(UUID playerId) {
		return SM.isPassenger(playerId);
	}

	public static boolean isHelicopterGone() {
		Phase p = SM.getPhase();
		return p == Phase.FLYING || p == Phase.DEPARTED;
	}

	public static void cancelInstallForPlayer(MinecraftServer server, UUID playerId) {
		if (playerId != null && INSTALL_HOLDS.remove(playerId) != null && server != null) {
			ServerPlayer p = server.getPlayerList().getPlayer(playerId);
			if (p != null) {
				ServerPlayNetworking.send(p, new HospitalPayloads.SyncObjectiveProgressPayload(false, "", 0, 1));
			}
		}
	}

	public static void registerHelicopter(ServerLevel level, BlockPos pos) {
		if (level == null || pos == null) {
			return;
		}
		if (heliLevel != level || !pos.equals(heliPos)) {
			heliLevel = level;
			heliPos = pos.immutable();
		}
		placed = true;
		broadcastState(level.getServer());
	}

	public static void unregisterHelicopter(BlockPos pos) {
		if (pos != null && pos.equals(heliPos)) {
			placed = false;
			heliLevel = null;
		}
	}

	private static boolean isNearHeli(ServerPlayer p) {
		if (p == null) {
			return false;
		}
		double dx = p.getX() - (heliPos.getX() + 0.5);
		double dy = p.getY() - heliPos.getY();
		double dz = p.getZ() - (heliPos.getZ() + 0.5);
		return dx * dx + dy * dy + dz * dz <= INTERACT_REACH_SQ;
	}

	public static void handleInstallHold(ServerPlayer player, boolean holding) {
		if (player == null) {
			return;
		}
		UUID id = player.getUUID();
		if (!holding) {
			if (INSTALL_HOLDS.remove(id) != null) {
				ServerPlayNetworking.send(player, new HospitalPayloads.SyncObjectiveProgressPayload(false, "", 0, 1));
			}
			return;
		}
		if (HospitalMod.getMatchManager().getState() != MatchState.ACTIVE
				|| !player.isAlive() || player.isSpectator()) {
			return;
		}
		if (HospitalMod.getMatchManager().getRoleManager().getRole(id) != PlayerRole.SURVIVOR) {
			return;
		}
		if (!isNearHeli(player)) {
			return;
		}
		PlayerMatchData d = HospitalMod.getMatchManager().getRoleManager().getData(id);
		if (d.isInVent() || (d.getHealthState() != SurvivorHealthState.HEALTHY && d.getHealthState() != SurvivorHealthState.INJURED)) {
			return;
		}

		if (SM.getPhase() == Phase.INCOMPLETE) {
			ObjectiveItemType toInstall = findInstallableItem(id);
			if (toInstall == null) {
				NotificationService.sendPrompt(player, "hospital.heli.missing_parts",
						SM.isBladeInstalled() ? "✓" : "✗",
						SM.isWindshieldInstalled() ? "✓" : "✗",
						SM.getFuelInstalled(), SM.getFuelRequired());
				return;
			}
			int ticks = HospitalConfig.secondsToTicks(HospitalMod.getConfig().helicopterInstallSeconds);
			INSTALL_HOLDS.put(id, new InstallHold(id, toInstall, player.getX(), player.getZ(), ticks));
			ServerPlayNetworking.send(player, new HospitalPayloads.SyncObjectiveProgressPayload(
					true, "hospital.heli.installing", 0, ticks));
		} else if (SM.getPhase() == Phase.READY || SM.getPhase() == Phase.BOARDING || SM.getPhase() == Phase.COUNTDOWN) {
			handleAction(player, "BOARD");
		}
	}

	private static ObjectiveItemType findInstallableItem(UUID playerId) {
		if (!SM.isBladeInstalled() && SurvivorInventoryManager.hasItem(playerId, ObjectiveItemType.ROTOR_BLADE)) {
			return ObjectiveItemType.ROTOR_BLADE;
		}
		if (!SM.isWindshieldInstalled() && SurvivorInventoryManager.hasItem(playerId, ObjectiveItemType.WINDSHIELD)) {
			return ObjectiveItemType.WINDSHIELD;
		}
		if (SM.getFuelInstalled() < SM.getFuelRequired() && SurvivorInventoryManager.hasItem(playerId, ObjectiveItemType.DIESEL_FUEL)) {
			return ObjectiveItemType.DIESEL_FUEL;
		}
		return null;
	}

	public static void handleAction(ServerPlayer player, String action) {
		if (player == null || action == null || HospitalMod.getMatchManager().getState() != MatchState.ACTIVE) {
			return;
		}
		UUID id = player.getUUID();
		MinecraftServer server = player.getServer();
		if (server == null) {
			return;
		}
		PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(id);
		if (role != PlayerRole.SURVIVOR) {
			return;
		}
		PlayerMatchData d = HospitalMod.getMatchManager().getRoleManager().getData(id);
		if (d.isInVent() || (d.getHealthState() != SurvivorHealthState.HEALTHY && d.getHealthState() != SurvivorHealthState.INJURED)) {
			return;
		}

		switch (action) {
			case "BOARD" -> {
				if (!isNearHeli(player)) {
					return;
				}
				if (SM.tryBoard(id)) {
					HealingManager.interruptForPlayer(server, id);
					ElectricChairManager.cancelRescueForPlayer(server, id);
					int seat = SM.getPassengers().indexOf(id);
					snapToSeat(player, seat);
					broadcastState(server);
				}
			}
			case "EXIT" -> {
				if (SM.tryExit(id)) {
					ejectToPerimeter(player, 0);
					broadcastState(server);
				}
			}
			case "START_ENGINE" -> {
				if (SM.getScreamBlockTicks() > 0) {
					NotificationService.sendPrompt(player, "hospital.heli.scream_blocked",
							String.format(java.util.Locale.ROOT, "%.1f", SM.getScreamBlockTicks() / 20.0));
					return;
				}
				int delayTicks = HospitalConfig.secondsToTicks(HospitalMod.getConfig().helicopterTakeoffDelaySeconds);
				if (SM.tryStartEngine(id, delayTicks)) {
					if (heliLevel != null) {
						heliLevel.playSound(null, heliPos.getX() + 0.5, heliPos.getY() + 1.5, heliPos.getZ() + 0.5,
								ModSounds.HELI_ENGINE_START, SoundSource.BLOCKS, 1.0f, 1.0f);
					}
					broadcastState(server);
				}
			}
			default -> {
			}
		}
	}

	public static void handleDoctorEjectHold(ServerPlayer doctor, boolean holding) {
		if (doctor == null) {
			return;
		}
		UUID id = doctor.getUUID();
		MinecraftServer server = doctor.getServer();
		if (!holding) {
			if (id.equals(SM.getEjectingDoctorId())) {
				SM.cancelEject();
				ServerPlayNetworking.send(doctor, new HospitalPayloads.SyncObjectiveProgressPayload(false, "", 0, 1));
				if (server != null) {
					broadcastState(server);
				}
			}
			return;
		}
		if (HospitalMod.getMatchManager().getState() != MatchState.ACTIVE
				|| !doctor.isAlive() || doctor.isSpectator()) {
			return;
		}
		if (HospitalMod.getMatchManager().getRoleManager().getRole(id) != PlayerRole.DOCTOR) {
			return;
		}
		if (com.hospital.pallet.PalletManager.isDoctorLocked(id)
				|| CombatManager.isDoctorActionLocked(id)
				|| com.hospital.doctor.DoctorAbilityManager.isDoctorActionBlocked(id)
				|| com.hospital.window.VaultManager.isVaulting(id)
				|| HospitalMod.getMatchManager().getRoleManager().getData(id).isInVent()) {
			return;
		}
		if (!isNearHeli(doctor)) {
			return;
		}
		int holdTicks = HospitalConfig.secondsToTicks(HospitalMod.getConfig().helicopterEjectHoldSeconds);
		if (SM.tryStartEject(id, holdTicks)) {
			if (heliLevel != null) {
				heliLevel.playSound(null, heliPos.getX() + 0.5, heliPos.getY() + 1.0, heliPos.getZ() + 0.5,
						ModSounds.HELI_EJECT_SHAKE, SoundSource.BLOCKS, 0.9f, 0.85f);
			}
			ServerPlayNetworking.send(doctor, new HospitalPayloads.SyncObjectiveProgressPayload(
					true, "hospital.heli.ejecting", 0, holdTicks));
			if (server != null) {
				broadcastState(server);
			}
		}
	}

	/**
	 * Hook called from DoctorAbilityManager.fireWailingScream().
	 * Blocks Helicopter takeoff for 10.0s if Doctor is within 8.0b of the helicopter.
	 * Zero effect once FLYING/DEPARTED starts.
	 */
	public static void onDoctorWailingScream(MinecraftServer server, Vec3 doctorPos) {
		if (doctorPos == null || !placed) {
			return;
		}
		double radius = HospitalMod.getConfig().helicopterScreamBlockRadiusBlocks;
		double dx = doctorPos.x - (heliPos.getX() + 0.5);
		double dy = doctorPos.y - heliPos.getY();
		double dz = doctorPos.z - (heliPos.getZ() + 0.5);
		if (dx * dx + dy * dy + dz * dz > radius * radius) {
			return;
		}
		int blockTicks = HospitalConfig.secondsToTicks(HospitalMod.getConfig().helicopterScreamBlockSeconds);
		if (SM.applyScreamBlock(blockTicks)) {
			if (heliLevel != null) {
				heliLevel.playSound(null, heliPos.getX() + 0.5, heliPos.getY() + 1.5, heliPos.getZ() + 0.5,
						ModSounds.HELI_SCREAM_BLOCK, SoundSource.BLOCKS, 1.0f, 0.8f);
			}
			for (UUID paxId : SM.getPassengers()) {
				ServerPlayer pax = server.getPlayerList().getPlayer(paxId);
				if (pax != null) {
					NotificationService.sendPrompt(pax, "hospital.heli.scream_blocked",
							String.format(java.util.Locale.ROOT, "%.0f", HospitalMod.getConfig().helicopterScreamBlockSeconds));
				}
			}
			broadcastState(server);
		}
	}

	public static void tick(MinecraftServer server) {
		// 1. Silent 1.0s install holds (no progress saved on interrupt)
		if (!INSTALL_HOLDS.isEmpty()) {
			Iterator<Map.Entry<UUID, InstallHold>> it = INSTALL_HOLDS.entrySet().iterator();
			while (it.hasNext()) {
				InstallHold h = it.next().getValue();
				ServerPlayer p = server.getPlayerList().getPlayer(h.playerId);
				PlayerMatchData hd = p == null ? null : HospitalMod.getMatchManager().getRoleManager().getData(h.playerId);
				boolean stateInvalid = hd == null || hd.isInVent()
						|| (hd.getHealthState() != SurvivorHealthState.HEALTHY && hd.getHealthState() != SurvivorHealthState.INJURED);
				if (p == null || !p.isAlive() || p.isSpectator() || stateInvalid
						|| Math.hypot(p.getX() - h.startX, p.getZ() - h.startZ) > 0.75
						|| !SurvivorInventoryManager.hasItem(h.playerId, h.itemType)) {
					it.remove();
					if (p != null) {
						ServerPlayNetworking.send(p, new HospitalPayloads.SyncObjectiveProgressPayload(false, "", 0, 1));
					}
					continue;
				}
				h.progressTicks++;
				if (h.progressTicks >= h.totalTicks) {
					it.remove();
					ServerPlayNetworking.send(p, new HospitalPayloads.SyncObjectiveProgressPayload(false, "", 0, 1));
					if (SurvivorInventoryManager.consumeOneByType(p, h.itemType)) {
						boolean becameReady = switch (h.itemType) {
							case ROTOR_BLADE -> SM.installBlade();
							case WINDSHIELD -> SM.installWindshield();
							case DIESEL_FUEL -> SM.installFuel();
							default -> false;
						};
						if (heliLevel != null) {
							heliLevel.playSound(null, heliPos.getX() + 0.5, heliPos.getY() + 1.0, heliPos.getZ() + 0.5,
									ModSounds.HELI_INSTALL, SoundSource.BLOCKS, 0.55f, 1.0f);
						}
						if (becameReady) {
							// Q30: UI notification ONLY (no global sound!)
							NotificationService.broadcastGlobal(server, "hospital.notify.heli_ready");
							ExitAuraRegistry.setStatusByType(server, ExitType.HELICOPTER, ExitStatus.READY);
						}
						broadcastState(server);
					}
				} else if (h.progressTicks % 4 == 0) {
					ServerPlayNetworking.send(p, new HospitalPayloads.SyncObjectiveProgressPayload(
							true, "hospital.heli.installing", h.progressTicks, h.totalTicks));
				}
			}
		}

		// 2. Doctor eject range guard
		UUID ejDocId = SM.getEjectingDoctorId();
		if (ejDocId != null) {
			ServerPlayer ejDoc = server.getPlayerList().getPlayer(ejDocId);
			boolean docBlocked = com.hospital.pallet.PalletManager.isDoctorLocked(ejDocId)
					|| CombatManager.isDoctorActionLocked(ejDocId)
					|| com.hospital.doctor.DoctorAbilityManager.isDoctorActionBlocked(ejDocId)
					|| com.hospital.window.VaultManager.isVaulting(ejDocId);
			if (ejDoc == null || !ejDoc.isAlive() || docBlocked || !isNearHeli(ejDoc) || SM.getPhase() != Phase.BOARDING) {
				SM.cancelEject();
				if (ejDoc != null) {
					ServerPlayNetworking.send(ejDoc, new HospitalPayloads.SyncObjectiveProgressPayload(false, "", 0, 1));
				}
				broadcastState(server);
			} else if (SM.getEjectProgressTicks() % 4 == 0) {
				ServerPlayNetworking.send(ejDoc, new HospitalPayloads.SyncObjectiveProgressPayload(
						true, "hospital.heli.ejecting", SM.getEjectProgressTicks(), SM.getEjectTotalTicks()));
			}
		}

		// 3. Pin seated passengers & lift along exact helicopter.takeoff trajectory during FLYING
		List<UUID> paxList = SM.getPassengers();
		double flyOffsetY = 0.0;
		double flyOffsetZ = 0.0;
		if (SM.getPhase() == Phase.FLYING) {
			float progress = Math.max(0.0f, Math.min(1.0f, 1.0f - (SM.getFlyTicks() / (float) FLY_DURATION_TICKS)));
			// Matches scaled helicopter.takeoff fuselage keyframes: Y 2u -> 340u, Z 0u -> -165u
			flyOffsetY = ((2.0 + 338.0 * progress * progress) / 16.0) * HELI_SCALE;
			flyOffsetZ = ((-165.0 * progress * progress) / 16.0) * HELI_SCALE;
		}
		for (int i = 0; i < paxList.size(); i++) {
			ServerPlayer pax = server.getPlayerList().getPlayer(paxList.get(i));
			if (pax != null) {
				if (SM.getPhase() == Phase.FLYING) {
					double[] seat = seatOffset(i);
					pax.setPos(
							heliPos.getX() + 0.5 + seat[0],
							heliPos.getY() + seat[1] + flyOffsetY,
							heliPos.getZ() + 0.5 + seat[2] + flyOffsetZ
					);
					pax.setDeltaMovement(Vec3.ZERO);
					pax.hurtMarked = true;
				} else {
					snapToSeat(pax, i);
				}
			}
		}

		// 4. Advance Helicopter state machine
		TickResult res = SM.tick(FLY_DURATION_TICKS);
		if (!res.ejectedPassengers().isEmpty()) {
			if (ejDocId != null) {
				ServerPlayer ejDoc = server.getPlayerList().getPlayer(ejDocId);
				if (ejDoc != null) {
					ServerPlayNetworking.send(ejDoc, new HospitalPayloads.SyncObjectiveProgressPayload(false, "", 0, 1));
				}
			}
			boolean injure = HospitalMod.getConfig().helicopterEjectInjuresSurvivors;
			for (int i = 0; i < res.ejectedPassengers().size(); i++) {
				ServerPlayer v = server.getPlayerList().getPlayer(res.ejectedPassengers().get(i));
				if (v == null) {
					continue;
				}
				ejectToPerimeter(v, i);
				if (injure) {
					PlayerMatchData vd = HospitalMod.getMatchManager().getRoleManager().getData(v.getUUID());
					if (vd.getHealthState() == SurvivorHealthState.HEALTHY) {
						CombatManager.applyDischargeHealthyHit(server, v, HospitalMod.getConfig());
					}
				}
			}
			broadcastState(server);
		}
		if (res.takeoffStarted()) {
			if (heliLevel != null) {
				heliLevel.playSound(null, heliPos.getX() + 0.5, heliPos.getY() + 1.5, heliPos.getZ() + 0.5,
						ModSounds.HELI_TAKEOFF, SoundSource.BLOCKS, 1.0f, 1.0f);
			}
			broadcastState(server);
		}
		if (!res.escapedPassengers().isEmpty()) {
			for (UUID pid : res.escapedPassengers()) {
				ServerPlayer p = server.getPlayerList().getPlayer(pid);
				PlayerMatchData d = HospitalMod.getMatchManager().getRoleManager().getData(pid);
				if (p != null) {
					// Softlock guard: drop reusable tools / keys on helipad edge outside enlarged hull before leaving
					SurvivorInventoryManager.dropAllAtEscapeThreshold(server, p.serverLevel(), pid, heliPos.east(3));
					p.setGameMode(GameType.SPECTATOR);
				}
				d.setEscapeRoute("HELICOPTER");
				d.setHealthState(SurvivorHealthState.ESCAPED);
			}
			ExitAuraRegistry.setStatusByType(server, ExitType.HELICOPTER, ExitStatus.DEPARTED);
			HospitalMod.getMatchManager().getRoleManager().syncRosterToAll(server);
			broadcastState(server);
			HospitalMod.getMatchManager().checkAutoEndMatch(server);
		}

		syncTicker++;
		if (syncTicker % 4 == 0 && (SM.getPhase() == Phase.COUNTDOWN || SM.getScreamBlockTicks() > 0 || SM.getPhase() == Phase.FLYING)) {
			broadcastState(server);
		}
	}

	/** Exact seat pivots from assets/hospital/geo/helicopter.geo.json (divided by 16 and scaled by HELI_SCALE). */
	public static double[] seatOffset(int seatIdx) {
		double s = HELI_SCALE;
		return switch (Math.floorMod(seatIdx, 4)) {
			case 0 -> new double[]{  0.47 * s, 0.45 * s, -0.45 * s }; // seat_pilot: [+7.5, 7.2, -7.2]
			case 1 -> new double[]{ -0.47 * s, 0.45 * s, -0.45 * s }; // seat_pax_1: [-7.5, 7.2, -7.2]
			case 2 -> new double[]{  0.47 * s, 0.45 * s,  0.39 * s }; // seat_pax_2: [+7.5, 7.2, +6.2]
			default -> new double[]{ -0.47 * s, 0.45 * s, 0.39 * s }; // seat_pax_3: [-7.5, 7.2, +6.2]
		};
	}

	private static void snapToSeat(ServerPlayer player, int seatIdx) {
		double[] off = seatOffset(seatIdx);
		double tx = heliPos.getX() + 0.5 + off[0];
		double ty = heliPos.getY() + off[1];
		double tz = heliPos.getZ() + 0.5 + off[2];
		if (player.distanceToSqr(tx, ty, tz) > 0.04) {
			player.setPos(tx, ty, tz);
			player.hurtMarked = true;
		}
		player.setDeltaMovement(Vec3.ZERO);
	}

	private static void ejectToPerimeter(ServerPlayer player, int idx) {
		// Eject safely outside the East/West cabin doors (well clear of the 1.8x nose and tail boom)
		double dx = (Math.floorMod(idx, 2) == 0) ? 3.1 : -3.1;
		double dz = (Math.floorMod(idx, 4) < 2) ? -1.2 : 1.4;
		double tx = heliPos.getX() + 0.5 + dx;
		double tz = heliPos.getZ() + 0.5 + dz;
		player.teleportTo(player.serverLevel(), tx, heliPos.getY() + 0.1, tz, player.getYRot(), player.getXRot());
		player.setDeltaMovement(Vec3.ZERO);
		player.hurtMarked = true;
	}

	public static void forceComplete(MinecraftServer server) {
		SM.forceComplete();
		ExitAuraRegistry.setStatusByType(server, ExitType.HELICOPTER, ExitStatus.READY);
		broadcastState(server);
	}

	public static void onPlayerDisconnect(ServerPlayer player) {
		if (player == null) {
			return;
		}
		UUID id = player.getUUID();
		INSTALL_HOLDS.remove(id);
		if (id.equals(SM.getEjectingDoctorId())) {
			SM.cancelEject();
		}
		SM.tryExit(id);
		if (player.getServer() != null) {
			broadcastState(player.getServer());
		}
	}

	public static void broadcastState(MinecraftServer server) {
		if (server == null) {
			return;
		}
		HospitalPayloads.HelicopterStatePayload payload = buildPayload();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, payload);
		}
	}

	public static void syncToPlayer(ServerPlayer p) {
		ServerPlayNetworking.send(p, buildPayload());
	}

	private static HospitalPayloads.HelicopterStatePayload buildPayload() {
		return new HospitalPayloads.HelicopterStatePayload(
				heliPos,
				placed,
				SM.getPhase().name(),
				SM.isBladeInstalled(),
				SM.isWindshieldInstalled(),
				SM.getFuelInstalled(),
				SM.getFuelRequired(),
				SM.getCountdownTicks(),
				SM.getCountdownTotalTicks(),
				SM.getScreamBlockTicks(),
				SM.getFlyTicks(),
				SM.isEjectShaking(),
				SM.getPassengers()
		);
	}

	public static void resetAll(MinecraftServer server) {
		INSTALL_HOLDS.clear();
		SM.reset(HospitalMod.getConfig().helicopterFuelRequired);
		broadcastState(server);
	}

	public static void clearServerState() {
		INSTALL_HOLDS.clear();
		SM.reset(5);
		placed = false;
		heliLevel = null;
	}
}
