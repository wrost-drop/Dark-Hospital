package com.hospital.core;

import com.hospital.HospitalMod;
import com.hospital.anim.PlayerAnimBroadcaster;
import com.hospital.aura.ExitAuraRegistry;
import com.hospital.chair.ElectricChairManager;
import com.hospital.combat.BloodTrailManager;
import com.hospital.combat.CombatManager;
import com.hospital.combat.HealingManager;
import com.hospital.combat.MovementSpeedManager;
import com.hospital.doctor.DoctorAbilityManager;
import com.hospital.doctor.ScratchMarkManager;
import com.hospital.doctor.TerrorRadiusManager;
import com.hospital.door.LockedDoorManager;
import com.hospital.escape.elevator.ElevatorManager;
import com.hospital.escape.helicopter.HelicopterManager;
import com.hospital.escape.sewer.SewerManager;
import com.hospital.network.HospitalPayloads;
import com.hospital.objective.SurvivorInventoryManager;
import com.hospital.pallet.PalletManager;
import com.hospital.spawn.PlayerSpawnSelector;
import com.hospital.spawn.RoomCatalog;
import com.hospital.spawn.SpawnGraphGenerator;
import com.hospital.spawn.SpawnPlan;
import com.hospital.vent.VentManager;
import com.hospital.window.VaultManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class MatchManager {
	private static final int LOBBY_COUNTDOWN_TOTAL_TICKS = 60; // 3.0 seconds
	private MatchState state = MatchState.LOBBY;
	private final PlayerRoleManager roleManager = new PlayerRoleManager();
	private final ResetRegistry resetRegistry = new ResetRegistry();
	private int envTickCounter = 0;
	private int endingCountdownTicks = 0;
	private int lobbyCountdownTicks = 0;
	private int matchElapsedTicks = 0;
	private long currentSeed = 0L;
	private SpawnPlan currentSpawnPlan = null;
	private final RoomCatalog roomCatalog = RoomCatalog.createDefaultHospitalCatalog();

	private UUID selectedDoctorId = null;
	private UUID lastDoctorId = null;
	private final Random rng = new Random();
	private final Map<net.minecraft.core.BlockPos, PlayerSpawnSelector.SpawnPoint> lobbySpawnMap = new LinkedHashMap<>();
	private final Map<net.minecraft.core.BlockPos, PlayerSpawnSelector.SpawnPoint> f1GameSpawnMap = new LinkedHashMap<>();
	private final Map<net.minecraft.core.BlockPos, PlayerSpawnSelector.SpawnPoint> f2GameSpawnMap = new LinkedHashMap<>();
	private HospitalPayloads.MatchEndPayload lastMatchEndPayload = null;
	private boolean startedFromCountdown = false;

	public long getCurrentSeed() {
		return this.currentSeed;
	}

	public SpawnPlan getCurrentSpawnPlan() {
		return this.currentSpawnPlan;
	}

	public RoomCatalog getRoomCatalog() {
		return this.roomCatalog;
	}

	public MatchState getState() {
		return this.state;
	}

	public PlayerRoleManager getRoleManager() {
		return this.roleManager;
	}

	public ResetRegistry getResetRegistry() {
		return this.resetRegistry;
	}

	public void startMatch(MinecraftServer server) {
		this.state = MatchState.RESETTING;
		this.lobbyCountdownTicks = 0;
		this.matchElapsedTicks = 0;
		this.lastMatchEndPayload = null;
		hydrateFunctionalBlocks(server.overworld());
		VaultManager.resetAll(server);
		PalletManager.resetAll(server);
		HealingManager.resetAll(server);
		ElectricChairManager.resetAll(server);
		DoctorAbilityManager.resetAll(server);
		ScratchMarkManager.resetAll();
		BloodTrailManager.resetAll();
		TerrorRadiusManager.resetAll(server);
		ExitAuraRegistry.resetAll(server);
		MovementSpeedManager.resetAll(server);
		PlayerAnimBroadcaster.clearAll(server);
		SurvivorInventoryManager.resetAll(server);
		com.hospital.objective.SpecialItemManager.resetAll(server);
		LockedDoorManager.resetAll(server);
		HelicopterManager.resetAll(server);
		ElevatorManager.resetAll(server);
		SewerManager.resetAll(server);
		VentManager.resetAll(server);
		com.hospital.escape.solo.SoloEscapeManager.resetAll(server);
		this.endingCountdownTicks = 0;
		int resetCount = this.resetRegistry.resetAll(server);
		this.roleManager.resetAllForNewMatch();
		PlayerSnapshotManager.captureAndLockForMatch(server, this.roleManager);
		rerollObjectivesInternal(server);
		this.state = MatchState.ACTIVE;
		ExitAuraRegistry.setMatchActive(server, true);
		setItemMarkersHidden(server, true);
		HospitalWorldEnvironment.enforce(server, true);
		teleportPlayersToMatchSpawns(server);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			p.getFoodData().setFoodLevel(20);
			p.getFoodData().setSaturation(20.0f);
			p.getFoodData().setExhaustion(0.0f);
		}
		this.roleManager.syncAll(server, this.state);
		this.roleManager.syncRosterToAll(server);
		syncLobbyStateToAll(server);
		CombatManager.resetAll(server);
		broadcastGlobalSound(server, "match_start_go", 0.85f, 0.9f);
		boolean fromCountdown = this.startedFromCountdown;
		this.startedFromCountdown = false;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!fromCountdown) {
				// Instant blackout hides /hospital start teleport immediately
				ServerPlayNetworking.send(p, new HospitalPayloads.EyeTransitionPayload(1, 24, 18, "MATCH_START"));
			}
			PlayerRole role = this.roleManager.getRole(p.getUUID());
			String bannerKey = switch (role) {
				case DOCTOR -> "hospital.notify.role_doctor";
				case SURVIVOR -> "hospital.notify.role_survivor";
				default -> "hospital.notify.role_spectator";
			};
			ServerPlayNetworking.send(p, new HospitalPayloads.GlobalNotificationPayload(bannerKey, List.of(), 90));
		}
		HospitalMod.LOGGER.info("Match started (reset {} registered objects)", resetCount);
		int assignedCount = this.roleManager.getPlayersByRole(server, PlayerRole.SURVIVOR).size()
				+ this.roleManager.getPlayersByRole(server, PlayerRole.DOCTOR).size();
		if (assignedCount == 0) {
			HospitalMod.LOGGER.warn("Match started with 0 assigned SURVIVOR/DOCTOR players! Use /hospital role <player> survivor|doctor.");
			NotificationService.broadcastGlobal(server, "hospital.notify.no_roles_assigned");
		}
	}

	private void startMatchFromLobby(MinecraftServer server) {
		List<ServerPlayer> online = server.getPlayerList().getPlayers();
		if (online.size() < 2) {
			this.lobbyCountdownTicks = 0;
			syncLobbyStateToAll(server);
			NotificationService.broadcastGlobal(server, "hospital.lobby.need_players");
			return;
		}
		List<UUID> onlineIds = new ArrayList<>(online.size());
		for (ServerPlayer p : online) {
			onlineIds.add(p.getUUID());
		}
		int maxSurv = PlayerSpawnSelector.clampMaxSurvivors(HospitalMod.getConfig().lobbyMaxSurvivors);
		PlayerSpawnSelector.MatchAssignment assignment = PlayerSpawnSelector.assignRoles(
				onlineIds, this.selectedDoctorId, this.lastDoctorId, maxSurv, this.rng);
		this.lastDoctorId = assignment.doctorId();

		for (ServerPlayer p : online) {
			UUID id = p.getUUID();
			if (id.equals(assignment.doctorId())) {
				this.roleManager.setRole(p, PlayerRole.DOCTOR, MatchState.LOBBY);
			} else if (assignment.survivorIds().contains(id)) {
				this.roleManager.setRole(p, PlayerRole.SURVIVOR, MatchState.LOBBY);
			} else {
				this.roleManager.setRole(p, PlayerRole.SPECTATOR, MatchState.LOBBY);
			}
		}
		this.startedFromCountdown = true;
		startMatch(server);
	}

	private void teleportPlayersToMatchSpawns(MinecraftServer server) {
		List<ServerPlayer> doctors = this.roleManager.getPlayersByRole(server, PlayerRole.DOCTOR);
		List<ServerPlayer> survivors = this.roleManager.getPlayersByRole(server, PlayerRole.SURVIVOR);
		List<ServerPlayer> spectators = this.roleManager.getPlayersByRole(server, PlayerRole.SPECTATOR);
		if (doctors.isEmpty() && survivors.isEmpty()) {
			return;
		}
		ServerLevel overworld = server.overworld();
		PlayerSpawnSelector.MatchSpawnAllocation alloc = PlayerSpawnSelector.chooseOppositeFloorSpawns(
				new ArrayList<>(this.f1GameSpawnMap.values()),
				new ArrayList<>(this.f2GameSpawnMap.values()),
				survivors.size(),
				this.rng);

		for (ServerPlayer doc : doctors) {
			PlayerSpawnSelector.SpawnPoint sp = findSafeSpawnPoint(overworld, alloc.doctorSpawn());
			doc.teleportTo(overworld, sp.x(), sp.y(), sp.z(), sp.yaw(), 0.0f);
			doc.resetFallDistance();
		}
		List<PlayerSpawnSelector.SpawnPoint> survSpawns = alloc.survivorSpawns();
		for (int i = 0; i < survivors.size(); i++) {
			ServerPlayer surv = survivors.get(i);
			PlayerSpawnSelector.SpawnPoint sp = findSafeSpawnPoint(overworld, survSpawns.get(i % survSpawns.size()));
			surv.teleportTo(overworld, sp.x(), sp.y(), sp.z(), sp.yaw(), 0.0f);
			surv.resetFallDistance();
		}
		PlayerSpawnSelector.SpawnPoint specPoint = findSafeSpawnPoint(overworld, alloc.doctorSpawn());
		for (ServerPlayer spec : spectators) {
			spec.setGameMode(GameType.SPECTATOR);
			spec.teleportTo(overworld, specPoint.x(), specPoint.y() + 1.5, specPoint.z(), specPoint.yaw(), 0.0f);
		}
	}

	private void teleportPlayersToLobby(MinecraftServer server, boolean withBlackout) {
		ServerLevel overworld = server.overworld();
		List<ServerPlayer> players = server.getPlayerList().getPlayers();
		for (int i = 0; i < players.size(); i++) {
			ServerPlayer p = players.get(i);
			PlayerSpawnSelector.SpawnPoint sp = findSafeSpawnPoint(overworld, pickLobbySpawn(i));
			p.teleportTo(overworld, sp.x(), sp.y(), sp.z(), sp.yaw(), 0.0f);
			p.resetFallDistance();
			if (withBlackout) {
				// Instant blackout hides return-to-lobby teleport immediately
				ServerPlayNetworking.send(p, new HospitalPayloads.EyeTransitionPayload(1, 14, 14, "LOBBY_RETURN"));
			}
		}
	}

	private PlayerSpawnSelector.SpawnPoint pickLobbySpawn(int index) {
		com.hospital.config.HospitalConfig cfg = HospitalMod.getConfig();
		if (cfg.hasCustomLobbySpawn) {
			FloorLevel floor = FloorDetector.resolveFloor(cfg.customLobbySpawnY, cfg);
			return new PlayerSpawnSelector.SpawnPoint(
					cfg.customLobbySpawnX, cfg.customLobbySpawnY, cfg.customLobbySpawnZ,
					cfg.customLobbySpawnYaw, floor);
		}
		if (this.lobbySpawnMap.isEmpty()) {
			return PlayerSpawnSelector.DEFAULT_LOBBY_SPAWN;
		}
		List<PlayerSpawnSelector.SpawnPoint> list = new ArrayList<>(this.lobbySpawnMap.values());
		return list.get(Math.floorMod(index, list.size()));
	}

	public void registerSpawnMarker(ServerLevel level, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
		if (level == null || pos == null || !(state.getBlock() instanceof com.hospital.block.PlayerSpawnMarkerBlock marker)) {
			return;
		}
		net.minecraft.core.BlockPos imm = pos.immutable();
		float yaw = state.getValue(com.hospital.block.PlayerSpawnMarkerBlock.FACING).toYRot();
		FloorLevel floor = FloorDetector.resolveFloor(imm.getY(), HospitalMod.getConfig());
		PlayerSpawnSelector.SpawnPoint sp = new PlayerSpawnSelector.SpawnPoint(
				imm.getX() + 0.5, imm.getY() + 0.05, imm.getZ() + 0.5, yaw, floor);
		if (marker.getKind() == com.hospital.block.PlayerSpawnMarkerBlock.MarkerKind.LOBBY) {
			this.lobbySpawnMap.put(imm, sp);
			com.hospital.config.HospitalConfig cfg = HospitalMod.getConfig();
			if (cfg.hasCustomLobbySpawn) {
				cfg.hasCustomLobbySpawn = false;
				cfg.save(cfg.getSourcePath());
			}
		} else if (floor == FloorLevel.FLOOR_2 || floor == FloorLevel.ROOF) {
			this.f2GameSpawnMap.put(imm, sp);
		} else {
			this.f1GameSpawnMap.put(imm, sp);
		}
	}

	public void unregisterSpawnMarker(net.minecraft.core.BlockPos pos) {
		if (pos == null) {
			return;
		}
		this.lobbySpawnMap.remove(pos);
		this.f1GameSpawnMap.remove(pos);
		this.f2GameSpawnMap.remove(pos);
	}

	public void setCustomLobbySpawn(ServerPlayer admin) {
		if (admin == null) {
			return;
		}
		com.hospital.config.HospitalConfig cfg = HospitalMod.getConfig();
		cfg.hasCustomLobbySpawn = true;
		cfg.customLobbySpawnX = admin.getX();
		cfg.customLobbySpawnY = admin.getY();
		cfg.customLobbySpawnZ = admin.getZ();
		cfg.customLobbySpawnYaw = admin.getYRot();
		cfg.save(cfg.getSourcePath());
	}

	/**
	 * Guarantees a player never teleports inside solid blocks or walls.
	 * Checks candidate first, then searches an expanding ring r=1..6 across dy = 0, +1, -1.
	 */
	public static PlayerSpawnSelector.SpawnPoint findSafeSpawnPoint(ServerLevel level, PlayerSpawnSelector.SpawnPoint candidate) {
		if (level == null || candidate == null) {
			return candidate;
		}
		int bx = (int) Math.floor(candidate.x());
		int by = (int) Math.floor(candidate.y());
		int bz = (int) Math.floor(candidate.z());
		net.minecraft.core.BlockPos.MutableBlockPos m = new net.minecraft.core.BlockPos.MutableBlockPos();
		if (isStandable(level, m, bx, by, bz)) {
			return new PlayerSpawnSelector.SpawnPoint(bx + 0.5, by + 0.05, bz + 0.5, candidate.yaw(), candidate.floor());
		}
		int[] dys = {0, 1, -1};
		for (int r = 1; r <= 6; r++) {
			for (int dy : dys) {
				int ty = by + dy;
				for (int dx = -r; dx <= r; dx++) {
					for (int dz = -r; dz <= r; dz++) {
						if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
							continue;
						}
						int tx = bx + dx;
						int tz = bz + dz;
						if (isStandable(level, m, tx, ty, tz)) {
							return new PlayerSpawnSelector.SpawnPoint(tx + 0.5, ty + 0.05, tz + 0.5, candidate.yaw(), candidate.floor());
						}
					}
				}
			}
		}
		HospitalMod.LOGGER.warn("No safe standable block found near ({}, {}, {}), using raw spawn.", candidate.x(), candidate.y(), candidate.z());
		return candidate;
	}

	private static boolean isStandable(ServerLevel level, net.minecraft.core.BlockPos.MutableBlockPos m, int x, int y, int z) {
		if (!level.isLoaded(m.set(x, y, z))) {
			return false;
		}
		if (level.getBlockState(m.set(x, y - 1, z)).getCollisionShape(level, m).isEmpty()) {
			return false;
		}
		if (!level.getBlockState(m.set(x, y, z)).getCollisionShape(level, m).isEmpty()) {
			return false;
		}
		if (!level.getBlockState(m.set(x, y + 1, z)).getCollisionShape(level, m).isEmpty()) {
			return false;
		}
		net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(
				x + 0.2, y + 0.01, z + 0.2, x + 0.8, y + 1.85, z + 0.8);
		return level.noCollision(box);
	}

	public void stopMatch(MinecraftServer server) {
		boolean wasActiveOrEnding = (this.state == MatchState.ACTIVE || this.state == MatchState.ENDING);
		this.state = MatchState.ENDING;
		this.lobbyCountdownTicks = 0;
		this.lastMatchEndPayload = null;
		VaultManager.resetAll(server);
		PalletManager.resetAll(server);
		HealingManager.resetAll(server);
		ElectricChairManager.resetAll(server);
		CombatManager.resetAll(server);
		DoctorAbilityManager.resetAll(server);
		ScratchMarkManager.resetAll();
		BloodTrailManager.resetAll();
		TerrorRadiusManager.resetAll(server);
		ExitAuraRegistry.setMatchActive(server, false);
		setItemMarkersHidden(server, false);
		MovementSpeedManager.resetAll(server);
		PlayerAnimBroadcaster.clearAll(server);
		SurvivorInventoryManager.resetAll(server);
		com.hospital.objective.SpecialItemManager.resetAll(server);
		LockedDoorManager.resetAll(server);
		HelicopterManager.resetAll(server);
		ElevatorManager.resetAll(server);
		SewerManager.resetAll(server);
		VentManager.resetAll(server);
		com.hospital.escape.solo.SoloEscapeManager.resetAll(server);
		this.endingCountdownTicks = 0;
		this.matchElapsedTicks = 0;
		this.roleManager.resetAllForNewMatch();
		PlayerSnapshotManager.restoreAll(server);
		restoreSpectatorsToAdventure(server);
		this.roleManager.syncAll(server, this.state);
		this.state = MatchState.LOBBY;
		this.roleManager.syncAll(server, this.state);
		this.roleManager.syncRosterToAll(server);
		syncLobbyStateToAll(server);
		teleportPlayersToLobby(server, wasActiveOrEnding);
		HospitalMod.LOGGER.info("Match stopped and returned to LOBBY.");
		NotificationService.broadcastGlobal(server, "hospital.notify.match_stopped");
	}

	public void resetMatch(MinecraftServer server) {
		boolean wasActiveOrEnding = (this.state == MatchState.ACTIVE || this.state == MatchState.ENDING);
		this.state = MatchState.RESETTING;
		this.lobbyCountdownTicks = 0;
		this.lastMatchEndPayload = null;
		this.matchElapsedTicks = 0;
		hydrateFunctionalBlocks(server.overworld());
		VaultManager.resetAll(server);
		PalletManager.resetAll(server);
		HealingManager.resetAll(server);
		ElectricChairManager.resetAll(server);
		DoctorAbilityManager.resetAll(server);
		ScratchMarkManager.resetAll();
		BloodTrailManager.resetAll();
		TerrorRadiusManager.resetAll(server);
		ExitAuraRegistry.resetAll(server);
		setItemMarkersHidden(server, false);
		MovementSpeedManager.resetAll(server);
		PlayerAnimBroadcaster.clearAll(server);
		SurvivorInventoryManager.resetAll(server);
		com.hospital.objective.SpecialItemManager.resetAll(server);
		LockedDoorManager.resetAll(server);
		HelicopterManager.resetAll(server);
		ElevatorManager.resetAll(server);
		SewerManager.resetAll(server);
		VentManager.resetAll(server);
		com.hospital.escape.solo.SoloEscapeManager.resetAll(server);
		this.endingCountdownTicks = 0;
		this.currentSpawnPlan = null;
		int resetCount = this.resetRegistry.resetAll(server);
		this.roleManager.resetAllForNewMatch();
		PlayerSnapshotManager.restoreAll(server);
		restoreSpectatorsToAdventure(server);
		this.state = MatchState.LOBBY;
		this.roleManager.syncAll(server, this.state);
		this.roleManager.syncRosterToAll(server);
		syncLobbyStateToAll(server);
		CombatManager.resetAll(server);
		if (wasActiveOrEnding) {
			teleportPlayersToLobby(server, true);
		}
		HospitalMod.LOGGER.info("Match reset complete ({} registered objects).", resetCount);
		NotificationService.broadcastGlobal(server, "hospital.notify.match_reset", resetCount);
	}

	public void tick(MinecraftServer server) {
		this.envTickCounter++;
		if (this.envTickCounter % 40 == 0) {
			HospitalWorldEnvironment.enforce(server, false);
		}
		VaultManager.tick(server);
		PalletManager.tick(server);
		CombatManager.tick(server);
		DoctorAbilityManager.tick(server);
		MovementSpeedManager.tick(server);
		HealingManager.tick(server);
		ElectricChairManager.tick(server);
		TerrorRadiusManager.tick(server);
		if (this.state == MatchState.LOBBY && this.lobbyCountdownTicks > 0) {
			this.lobbyCountdownTicks--;
			if (this.lobbyCountdownTicks == 40) {
				syncLobbyStateToAll(server);
				broadcastGlobalSound(server, "lobby_countdown_tick", 0.9f, 1.1f);
			} else if (this.lobbyCountdownTicks == 20) {
				syncLobbyStateToAll(server);
				broadcastGlobalSound(server, "lobby_countdown_tick", 0.95f, 1.25f);
			} else if (this.lobbyCountdownTicks == 12) {
				// Start fade-to-black 12 ticks before teleport so screen is solid black at t=0
				for (ServerPlayer p : server.getPlayerList().getPlayers()) {
					ServerPlayNetworking.send(p, new HospitalPayloads.EyeTransitionPayload(12, 32, 20, "MATCH_START"));
				}
			} else if (this.lobbyCountdownTicks <= 0) {
				startMatchFromLobby(server);
			}
		}
		if (this.state == MatchState.ACTIVE) {
			this.matchElapsedTicks++;
			// Continuous hunger lock: players never lose hunger or sprint ability in ACTIVE
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if (p.getFoodData().getFoodLevel() < 20) {
					p.getFoodData().setFoodLevel(20);
				}
				if (p.getFoodData().getSaturationLevel() < 20.0f) {
					p.getFoodData().setSaturation(20.0f);
				}
				p.getFoodData().setExhaustion(0.0f);
			}
			this.roleManager.tickAll();
			BloodTrailManager.tick(server);
			ScratchMarkManager.tick(server);
			HelicopterManager.tick(server);
			ElevatorManager.tick(server);
			SewerManager.tick(server);
			VentManager.tick(server);
			com.hospital.escape.solo.SoloEscapeManager.tick(server);
			com.hospital.objective.SpecialItemManager.tick(server);
		} else if (this.state == MatchState.ENDING && this.endingCountdownTicks > 0) {
			this.endingCountdownTicks--;
			if (this.endingCountdownTicks <= 0) {
				resetMatch(server);
			}
		}
	}

	public void rerollObjectives(MinecraftServer server) {
		rerollObjectivesInternal(server);
	}

	private void rerollObjectivesInternal(MinecraftServer server) {
		com.hospital.config.HospitalConfig cfg = HospitalMod.getConfig();
		long override = cfg.escapeSeedOverride;
		this.currentSeed = override != 0L ? override : new java.util.Random().nextLong();
		this.currentSpawnPlan = SpawnGraphGenerator.generate(
				this.currentSeed,
				this.roomCatalog,
				cfg.helicopterFuelRequired,
				cfg.rareTier1DirectDropChance,
				cfg.medkitSpawnCount,
				cfg.medkitMaxCharges,
				cfg.pebbleSpawnCount
		);
		LockedDoorManager.applyLockedGroups(this.currentSpawnPlan.lockedGroups());
		ServerLevel overworld = server.overworld();
		SurvivorInventoryManager.spawnFromPlan(server, overworld, this.currentSpawnPlan);
		HospitalMod.LOGGER.info("Generated Phase 5 SpawnPlan (seed={}, items={}, lockedGroups={}, rareDirect={})",
				this.currentSeed, this.currentSpawnPlan.items().size(),
				this.currentSpawnPlan.lockedGroups().size(), this.currentSpawnPlan.rareDirectDropCount());
	}

	public void checkAutoEndMatch(MinecraftServer server) {
		checkAutoEndMatch(server, null);
	}

	public void checkAutoEndMatch(MinecraftServer server, UUID excludedPlayerId) {
		if (server == null || this.state != MatchState.ACTIVE) {
			return;
		}
		if (!HospitalMod.getConfig().autoEndMatchWhenAllResolved && !HospitalMod.getConfig().soloEscapeEnabled) {
			return;
		}
		int totalSurvivors = 0;
		int activeSurvivors = 0;
		int onChairSurvivors = 0;
		int escaped = 0;
		int dead = 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (this.roleManager.getRole(p.getUUID()) != PlayerRole.SURVIVOR) {
				continue;
			}
			totalSurvivors++;
			if (excludedPlayerId != null && p.getUUID().equals(excludedPlayerId)) {
				dead++;
				continue;
			}
			SurvivorHealthState hs = this.roleManager.getData(p.getUUID()).getHealthState();
			if (hs == SurvivorHealthState.ESCAPED) {
				escaped++;
			} else if (hs == SurvivorHealthState.DEAD) {
				dead++;
			} else if (hs == SurvivorHealthState.ON_CHAIR) {
				onChairSurvivors++;
			} else {
				activeSurvivors++;
			}
		}
		// Solo Doctor guard: never auto-end when 0 Survivors are assigned!
		if (HospitalMod.getConfig().autoEndMatchWhenAllResolved
				&& shouldAutoEndMatch(totalSurvivors, activeSurvivors + onChairSurvivors)) {
			this.state = MatchState.ENDING;
			this.endingCountdownTicks = com.hospital.config.HospitalConfig.secondsToTicks(
					HospitalMod.getConfig().matchEndingDurationSeconds);
			String outcome = PlayerSpawnSelector.computeMatchOutcome(escaped, totalSurvivors);
			List<HospitalPayloads.MatchEndPlayerEntry> entries = new ArrayList<>();
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				PlayerRole r = this.roleManager.getRole(p.getUUID());
				if (r != PlayerRole.DOCTOR && r != PlayerRole.SURVIVOR) {
					continue;
				}
				PlayerMatchData d = this.roleManager.getData(p.getUUID());
				entries.add(new HospitalPayloads.MatchEndPlayerEntry(
						p.getUUID(),
						p.getScoreboardName(),
						r.getId(),
						d.getHealthState().name(),
						d.getChairStages(),
						d.getEscapeRoute()
				));
			}
			this.lastMatchEndPayload = new HospitalPayloads.MatchEndPayload(
					outcome,
					this.matchElapsedTicks,
					escaped,
					dead,
					totalSurvivors,
					this.endingCountdownTicks,
					entries
			);
			this.roleManager.syncAll(server, this.state);
			this.roleManager.syncRosterToAll(server);
			broadcastGlobalSound(server, "match_end_fanfare", 0.9f, 1.0f);
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				ServerPlayNetworking.send(p, this.lastMatchEndPayload);
			}
		} else {
			com.hospital.escape.solo.SoloEscapeManager.checkTrigger(server, totalSurvivors, activeSurvivors, onChairSurvivors);
		}
	}

	// ---- Phase 6 Lobby Admin Controls ----

	public void cycleSelectedDoctor(ServerPlayer caller, int delta) {
		if (!requireLobbyAdmin(caller)) {
			return;
		}
		MinecraftServer server = caller.getServer();
		if (server == null || this.state != MatchState.LOBBY) {
			return;
		}
		List<ServerPlayer> sorted = new ArrayList<>(server.getPlayerList().getPlayers());
		sorted.sort(Comparator.comparing(ServerPlayer::getScoreboardName, String.CASE_INSENSITIVE_ORDER)
				.thenComparing(ServerPlayer::getUUID));
		int total = sorted.size() + 1; // index 0 = Random
		int currentIdx = 0;
		if (this.selectedDoctorId != null) {
			for (int i = 0; i < sorted.size(); i++) {
				if (sorted.get(i).getUUID().equals(this.selectedDoctorId)) {
					currentIdx = i + 1;
					break;
				}
			}
		}
		int nextIdx = Math.floorMod(currentIdx + delta, total);
		this.selectedDoctorId = (nextIdx == 0) ? null : sorted.get(nextIdx - 1).getUUID();
		broadcastGlobalSound(server, "lobby_button_click", 0.7f, nextIdx == 0 ? 0.95f : 1.15f);
		syncLobbyStateToAll(server);
	}

	public void cycleMaxSurvivors(ServerPlayer caller, int delta) {
		if (!requireLobbyAdmin(caller)) {
			return;
		}
		MinecraftServer server = caller.getServer();
		if (server == null || this.state != MatchState.LOBBY) {
			return;
		}
		int range = PlayerSpawnSelector.MAX_SURVIVORS - PlayerSpawnSelector.MIN_SURVIVORS + 1;
		int curOffset = PlayerSpawnSelector.clampMaxSurvivors(HospitalMod.getConfig().lobbyMaxSurvivors)
				- PlayerSpawnSelector.MIN_SURVIVORS;
		int next = PlayerSpawnSelector.MIN_SURVIVORS + Math.floorMod(curOffset + delta, range);
		HospitalMod.getConfig().lobbyMaxSurvivors = next;
		HospitalMod.getConfig().save(HospitalMod.getConfig().getSourcePath());
		broadcastGlobalSound(server, "lobby_button_click", 0.7f, 1.0f + (next - 2) * 0.06f);
		syncLobbyStateToAll(server);
	}

	public void requestStartCountdown(ServerPlayer caller) {
		if (!requireLobbyAdmin(caller)) {
			return;
		}
		MinecraftServer server = caller.getServer();
		if (server == null || this.state != MatchState.LOBBY || this.lobbyCountdownTicks > 0) {
			return;
		}
		if (server.getPlayerList().getPlayers().size() < 2) {
			caller.sendSystemMessage(Component.translatable("hospital.lobby.need_players"));
			return;
		}
		if (this.selectedDoctorId != null && server.getPlayerList().getPlayer(this.selectedDoctorId) == null) {
			this.selectedDoctorId = null;
		}
		this.lobbyCountdownTicks = LOBBY_COUNTDOWN_TOTAL_TICKS;
		syncLobbyStateToAll(server);
		broadcastGlobalSound(server, "lobby_countdown_tick", 0.9f, 1.0f);
	}

	public void requestOpenConfigHub(ServerPlayer caller) {
		if (!requireLobbyAdmin(caller)) {
			return;
		}
		MinecraftServer server = caller.getServer();
		if (server != null) {
			caller.playNotifySound(com.hospital.sound.ModSounds.LOBBY_BUTTON_CLICK, net.minecraft.sounds.SoundSource.MASTER, 0.7f, 1.05f);
		}
		ServerPlayNetworking.send(caller, new HospitalPayloads.OpenConfigHubPayload());
	}

	public void requestOpenConfigScreen(ServerPlayer caller, String configId) {
		if (!requireLobbyAdmin(caller)) {
			return;
		}
		com.hospital.config.HospitalConfig cfg = HospitalMod.getConfig();
		switch (configId == null ? "" : configId) {
			case "doctor" -> {
				ServerPlayNetworking.send(caller, new HospitalPayloads.SyncDoctorConfigPayload(cfg.snapshotDoctorSettings()));
				ServerPlayNetworking.send(caller, new HospitalPayloads.OpenDoctorConfigScreenPayload());
			}
			case "combat" -> {
				ServerPlayNetworking.send(caller, new HospitalPayloads.SyncCombatConfigPayload(cfg.snapshotCombatSettings()));
				ServerPlayNetworking.send(caller, new HospitalPayloads.OpenCombatConfigScreenPayload());
			}
			case "pallet" -> {
				ServerPlayNetworking.send(caller, new HospitalPayloads.SyncPalletConfigPayload(cfg.snapshotPalletSettings()));
				ServerPlayNetworking.send(caller, new HospitalPayloads.OpenPalletConfigScreenPayload());
			}
			case "window" -> {
				ServerPlayNetworking.send(caller, new HospitalPayloads.SyncWindowConfigPayload(cfg.snapshotWindowSettings()));
				ServerPlayNetworking.send(caller, new HospitalPayloads.OpenWindowConfigScreenPayload());
			}
			case "escape" -> {
				ServerPlayNetworking.send(caller, new HospitalPayloads.SyncEscapeConfigPayload(cfg.snapshotEscapeSettings()));
				ServerPlayNetworking.send(caller, new HospitalPayloads.OpenEscapeConfigScreenPayload());
			}
			default -> {}
		}
	}

	private boolean requireLobbyAdmin(ServerPlayer caller) {
		if (caller == null) {
			return false;
		}
		if (!caller.hasPermissions(2)) {
			caller.sendSystemMessage(Component.translatable("hospital.lobby.admin_only"));
			return false;
		}
		return true;
	}

	private HospitalPayloads.SyncLobbyStatePayload buildLobbyStatePayload(MinecraftServer server, int onlineCount) {
		UUID selId = HospitalPayloads.SyncLobbyStatePayload.RANDOM_DOCTOR_UUID;
		String selName = "";
		if (this.selectedDoctorId != null && server != null) {
			ServerPlayer sp = server.getPlayerList().getPlayer(this.selectedDoctorId);
			if (sp != null) {
				selId = sp.getUUID();
				selName = sp.getScoreboardName();
			}
		}
		return new HospitalPayloads.SyncLobbyStatePayload(
				selId,
				selName,
				PlayerSpawnSelector.clampMaxSurvivors(HospitalMod.getConfig().lobbyMaxSurvivors),
				this.lobbyCountdownTicks,
				onlineCount
		);
	}

	public void syncLobbyStateToAll(MinecraftServer server) {
		syncLobbyStateToAllExcept(server, null);
	}

	private void syncLobbyStateToAllExcept(MinecraftServer server, UUID excludedId) {
		if (server == null) {
			return;
		}
		int onlineCount = 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (excludedId == null || !p.getUUID().equals(excludedId)) {
				onlineCount++;
			}
		}
		HospitalPayloads.SyncLobbyStatePayload payload = buildLobbyStatePayload(server, onlineCount);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (excludedId == null || !p.getUUID().equals(excludedId)) {
				ServerPlayNetworking.send(p, payload);
			}
		}
	}

	private void syncLobbyStateToPlayer(ServerPlayer player) {
		MinecraftServer server = player.getServer();
		if (server != null) {
			ServerPlayNetworking.send(player, buildLobbyStatePayload(server, server.getPlayerList().getPlayers().size()));
		}
	}

	private static void broadcastGlobalSound(MinecraftServer server, String soundId, float volume, float pitch) {
		HospitalPayloads.GlobalSoundEventPayload payload = new HospitalPayloads.GlobalSoundEventPayload(soundId, volume, pitch);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, payload);
		}
	}

	public static boolean shouldAutoEndMatch(int totalSurvivors, int activeSurvivors) {
		return totalSurvivors >= 1 && activeSurvivors == 0;
	}

	public void onPlayerJoin(ServerPlayer player) {
		MinecraftServer server = player.getServer();
		this.roleManager.getData(player.getUUID());
		if (this.state == MatchState.ACTIVE || this.state == MatchState.ENDING) {
			// Late joiners during ACTIVE / ENDING enter SPECTATOR cleanly
			this.roleManager.setRole(player, PlayerRole.SPECTATOR, this.state);
			player.setGameMode(GameType.SPECTATOR);
			if (server != null) {
				List<ServerPlayer> active = this.roleManager.getPlayersByRole(server, PlayerRole.SURVIVOR);
				if (!active.isEmpty()) {
					ServerPlayer target = active.get(0);
					player.teleportTo(target.serverLevel(), target.getX(), target.getY() + 2.0, target.getZ(), target.getYRot(), 0.0f);
				} else {
					PlayerSpawnSelector.SpawnPoint sp = PlayerSpawnSelector.FALLBACK_F1_SPAWNS.get(0);
					player.teleportTo(server.overworld(), sp.x(), sp.y() + 1.5, sp.z(), sp.yaw(), 0.0f);
				}
			}
		} else if (this.state == MatchState.LOBBY && server != null && !player.isCreative()) {
			PlayerSpawnSelector.SpawnPoint sp = findSafeSpawnPoint(
					server.overworld(), pickLobbySpawn(server.getPlayerList().getPlayers().size() - 1));
			player.teleportTo(server.overworld(), sp.x(), sp.y(), sp.z(), sp.yaw(), 0.0f);
		}
		this.roleManager.syncToClient(player, this.state);
		ServerPlayNetworking.send(player,
				new HospitalPayloads.SyncWindowConfigPayload(HospitalMod.getConfig().snapshotWindowSettings()));
		ServerPlayNetworking.send(player,
				new HospitalPayloads.SyncPalletConfigPayload(HospitalMod.getConfig().snapshotPalletSettings()));
		ServerPlayNetworking.send(player,
				new HospitalPayloads.SyncCombatConfigPayload(HospitalMod.getConfig().snapshotCombatSettings()));
		ServerPlayNetworking.send(player,
				new HospitalPayloads.SyncDoctorConfigPayload(HospitalMod.getConfig().snapshotDoctorSettings()));
		ServerPlayNetworking.send(player,
				new HospitalPayloads.SyncEscapeConfigPayload(HospitalMod.getConfig().snapshotEscapeSettings()));
		ElectricChairManager.syncAllChairsToPlayer(player);
		ExitAuraRegistry.syncAllToPlayer(player);
		DoctorAbilityManager.syncToPlayer(player);
		SurvivorInventoryManager.syncGroundItemsToPlayer(player);
		SurvivorInventoryManager.syncInventoryToPlayer(player);
		HelicopterManager.syncToPlayer(player);
		ElevatorManager.syncToPlayer(player);
		SewerManager.syncToPlayer(player);
		VentManager.syncAllToPlayer(player);
		com.hospital.escape.solo.SoloEscapeManager.syncToPlayer(player);
		if (this.state == MatchState.ENDING && this.lastMatchEndPayload != null) {
			ServerPlayNetworking.send(player, this.lastMatchEndPayload);
		}
		if (server != null) {
			CombatManager.syncHealthState(server, player);
			this.roleManager.syncRosterToAll(server);
			syncLobbyStateToAll(server);
		} else {
			syncLobbyStateToPlayer(player);
		}
	}

	public void onPlayerDisconnect(ServerPlayer player) {
		MinecraftServer server = player.getServer();
		VaultManager.onPlayerDisconnect(player);
		PalletManager.onPlayerDisconnect(player);
		CombatManager.onPlayerDisconnect(player);
		DoctorAbilityManager.onPlayerDisconnect(player);
		ScratchMarkManager.onPlayerDisconnect(player.getUUID());
		BloodTrailManager.onPlayerDisconnect(player.getUUID());
		TerrorRadiusManager.onPlayerDisconnect(player.getUUID());
		MovementSpeedManager.clearAll(player);
		if (player.getUUID().equals(this.selectedDoctorId)) {
			this.selectedDoctorId = null;
		}
		if (this.state == MatchState.LOBBY && this.lobbyCountdownTicks > 0) {
			this.lobbyCountdownTicks = 0;
			if (server != null) {
				NotificationService.broadcastGlobal(server, "hospital.lobby.countdown_aborted_disconnect");
				for (ServerPlayer p : server.getPlayerList().getPlayers()) {
					if (!p.getUUID().equals(player.getUUID())) {
						ServerPlayNetworking.send(p, new HospitalPayloads.EyeTransitionPayload(1, 0, 6, "ABORT"));
					}
				}
			}
		}
		if (server != null) {
			HealingManager.interruptForPlayer(server, player.getUUID());
			ElectricChairManager.cancelRescueForPlayer(server, player.getUUID());
			this.roleManager.syncRosterToAllExcept(server, player.getUUID());
			syncLobbyStateToAllExcept(server, player.getUUID());
		}
		// Phase 5: drop carried objective items safely on ground (if inside flying helicopter, drop on helipad edge!)
		if (server != null && this.state == MatchState.ACTIVE) {
			if (HelicopterManager.isPlayerInHelicopter(player.getUUID())) {
				SurvivorInventoryManager.dropAllAtEscapeThreshold(
						server, player.serverLevel(), player.getUUID(), HelicopterManager.getHeliPos().east(3));
			} else {
				SurvivorInventoryManager.dropAllAtPlayer(server, player);
			}
		}
		HelicopterManager.onPlayerDisconnect(player);
		SewerManager.onPlayerDisconnect(player);
		VentManager.onPlayerDisconnect(player);
		com.hospital.escape.solo.SoloEscapeManager.onPlayerDisconnect(player);
		PlayerSnapshotManager.restorePlayer(player);
		if (server != null) {
			checkAutoEndMatch(server, player.getUUID());
		}
		HospitalMod.LOGGER.debug("Player {} disconnected in state {}", player.getScoreboardName(), this.state);
	}

	/**
	 * Scans the Hospital + closed Lobby footprint chunk-by-chunk using a single mutable BlockPos (zero-alloc)
	 * to hydrate stateless Phase 5 functional blocks and Phase 6 spawn markers after a world reload.
	 */
	public void hydrateFunctionalBlocks(ServerLevel level) {
		if (level == null) {
			return;
		}
		this.lobbySpawnMap.clear();
		this.f1GameSpawnMap.clear();
		this.f2GameSpawnMap.clear();
		com.hospital.config.HospitalConfig cfg = HospitalMod.getConfig();
		net.minecraft.core.BlockPos.MutableBlockPos m = new net.minecraft.core.BlockPos.MutableBlockPos();
		int minX = -220, maxX = -80;
		int minZ = -80, maxZ = 120;
		for (int cx = minX >> 4; cx <= (maxX >> 4); cx++) {
			for (int cz = minZ >> 4; cz <= (maxZ >> 4); cz++) {
				if (!level.hasChunk(cx, cz)) {
					continue;
				}
				int bx0 = Math.max(minX, cx << 4);
				int bx1 = Math.min(maxX, (cx << 4) + 15);
				int bz0 = Math.max(minZ, cz << 4);
				int bz1 = Math.min(maxZ, (cz << 4) + 15);
				for (int x = bx0; x <= bx1; x++) {
					for (int z = bz0; z <= bz1; z++) {
						for (int y = -10; y <= 42; y++) {
							m.set(x, y, z);
							net.minecraft.world.level.block.state.BlockState st = level.getBlockState(m);
							if (st.isAir()) {
								continue;
							}
							net.minecraft.world.level.block.Block blk = st.getBlock();
							if (blk instanceof com.hospital.block.LockedDoorBlock) {
								if (st.getValue(com.hospital.block.LockedDoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER
										&& level.getBlockEntity(m) instanceof com.hospital.block.LockedDoorBlockEntity doorBe) {
									com.hospital.door.LockedDoorManager.registerDoor(level, m, doorBe.getGroupId());
								}
							} else if (blk instanceof com.hospital.block.ElevatorDoorBlock) {
								ElevatorManager.registerDoor(
										level, m,
										st.getValue(com.hospital.block.ElevatorDoorBlock.SIDE).toSide(),
										st.getValue(com.hospital.block.ElevatorDoorBlock.IS_F2));
							} else if (blk instanceof com.hospital.block.ElectricalPanelBlock) {
								ElevatorManager.registerPanel(level, m);
							} else if (blk instanceof com.hospital.block.ElevatorReaderBlock) {
								ElevatorManager.registerReader(level, m);
							} else if (blk instanceof com.hospital.block.SewerBarrierBlock) {
								SewerManager.registerBarrier(
										level, m,
										st.getValue(com.hospital.block.SewerBarrierBlock.STAGE).toStage(),
										st.getValue(com.hospital.block.SewerBarrierBlock.CENTER));
							} else if (blk instanceof com.hospital.block.HelicopterBlock) {
								HelicopterManager.registerHelicopter(level, m);
							} else if (blk instanceof com.hospital.block.PlayerSpawnMarkerBlock marker) {
								net.minecraft.core.BlockPos imm = m.immutable();
								float yaw = st.getValue(com.hospital.block.PlayerSpawnMarkerBlock.FACING).toYRot();
								FloorLevel floor = FloorDetector.resolveFloor(y, cfg);
								PlayerSpawnSelector.SpawnPoint sp = new PlayerSpawnSelector.SpawnPoint(x + 0.5, y + 0.05, z + 0.5, yaw, floor);
								if (marker.getKind() == com.hospital.block.PlayerSpawnMarkerBlock.MarkerKind.LOBBY) {
									this.lobbySpawnMap.put(imm, sp);
								} else if (floor == FloorLevel.FLOOR_2 || floor == FloorLevel.ROOF) {
									this.f2GameSpawnMap.put(imm, sp);
								} else {
									this.f1GameSpawnMap.put(imm, sp);
								}
							}
						}
					}
				}
			}
		}
	}

	public String verifyMap(MinecraftServer server) {
		ServerLevel level = server.overworld();
		hydrateFunctionalBlocks(level);
		int lockedDoors = 0, panels = 0, readers = 0, elevDoors = 0, gates = 0;
		int helis = 0, sewer = 0, vents = 0, exitMarkers = 0, spawnMarkers = 0;
		net.minecraft.core.BlockPos.MutableBlockPos m = new net.minecraft.core.BlockPos.MutableBlockPos();
		for (int x = -173; x <= -120; x++) {
			for (int z = -47; z <= 51; z++) {
				if (!level.isLoaded(m.set(x, 10, z))) {
					continue;
				}
				for (int y = -6; y <= 33; y++) {
					m.set(x, y, z);
					net.minecraft.world.level.block.Block blk = level.getBlockState(m).getBlock();
					if (blk instanceof com.hospital.block.LockedDoorBlock) {
						if (level.getBlockState(m).getValue(com.hospital.block.LockedDoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) {
							lockedDoors++;
						}
					} else if (blk instanceof com.hospital.block.ElectricalPanelBlock) {
						panels++;
					} else if (blk instanceof com.hospital.block.ElevatorReaderBlock) {
						readers++;
					} else if (blk instanceof com.hospital.block.ElevatorDoorBlock) {
						elevDoors++;
					} else if (blk instanceof com.hospital.block.GarageGateBlock) {
						gates++;
					} else if (blk instanceof com.hospital.block.HelicopterBlock) {
						helis++;
					} else if (blk instanceof com.hospital.block.SewerBarrierBlock) {
						sewer++;
					} else if (blk instanceof com.hospital.block.VentHatchBlock) {
						vents++;
					} else if (blk instanceof com.hospital.block.ExitAuraMarkerBlock) {
						exitMarkers++;
					} else if (blk instanceof com.hospital.block.ItemSpawnMarkerBlock) {
						spawnMarkers++;
					}
				}
			}
		}
		String ok = (panels >= 2 && readers >= 2 && gates >= 6 && helis >= 1 && sewer >= 3 && vents >= 4 && exitMarkers >= 4)
				? "OK" : "MISSING_BLOCKS";
		return String.format(java.util.Locale.ROOT,
				"[verify_map %s] lockedDoors=%d panels=%d readers=%d elevDoors=%d garageGates=%d heli=%d sewer=%d vents=%d exitMarkers=%d spawnMarkers=%d",
				ok, lockedDoors, panels, readers, elevDoors, gates, helis, sewer, vents, exitMarkers, spawnMarkers);
	}

	private void setItemMarkersHidden(MinecraftServer server, boolean hidden) {
		if (server == null) {
			return;
		}
		ServerLevel level = server.overworld();
		net.minecraft.core.BlockPos.MutableBlockPos m = new net.minecraft.core.BlockPos.MutableBlockPos();
		int minX = -220, maxX = -80;
		int minZ = -80, maxZ = 120;
		for (int cx = minX >> 4; cx <= (maxX >> 4); cx++) {
			for (int cz = minZ >> 4; cz <= (maxZ >> 4); cz++) {
				if (!level.hasChunk(cx, cz)) {
					continue;
				}
				int bx0 = Math.max(minX, cx << 4);
				int bx1 = Math.min(maxX, (cx << 4) + 15);
				int bz0 = Math.max(minZ, cz << 4);
				int bz1 = Math.min(maxZ, (cz << 4) + 15);
				for (int x = bx0; x <= bx1; x++) {
					for (int z = bz0; z <= bz1; z++) {
						for (int y = -10; y <= 42; y++) {
							m.set(x, y, z);
							net.minecraft.world.level.block.state.BlockState st = level.getBlockState(m);
							if (st.getBlock() instanceof com.hospital.block.ItemSpawnMarkerBlock
									&& st.getValue(com.hospital.block.ItemSpawnMarkerBlock.MATCH_HIDDEN) != hidden) {
								level.setBlock(
										m.immutable(),
										st.setValue(com.hospital.block.ItemSpawnMarkerBlock.MATCH_HIDDEN, hidden),
										net.minecraft.world.level.block.Block.UPDATE_CLIENTS
								);
							} else if (st.getBlock() instanceof com.hospital.block.PlayerSpawnMarkerBlock
									&& st.getValue(com.hospital.block.PlayerSpawnMarkerBlock.MATCH_HIDDEN) != hidden) {
								level.setBlock(
										m.immutable(),
										st.setValue(com.hospital.block.PlayerSpawnMarkerBlock.MATCH_HIDDEN, hidden),
										net.minecraft.world.level.block.Block.UPDATE_CLIENTS
								);
							}
						}
					}
				}
			}
		}
	}

	private void restoreSpectatorsToAdventure(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p.gameMode.getGameModeForPlayer() == GameType.SPECTATOR) {
				p.setGameMode(GameType.ADVENTURE);
			}
		}
	}

	public void onServerStopping() {
		this.state = MatchState.LOBBY;
		this.envTickCounter = 0;
		VaultManager.clearServerState();
		PalletManager.clearServerState();
		HealingManager.clearServerState();
		ElectricChairManager.clearServerState();
		CombatManager.clearServerState();
		DoctorAbilityManager.clearServerState();
		ScratchMarkManager.resetAll();
		BloodTrailManager.resetAll();
		TerrorRadiusManager.clearServerState();
		ExitAuraRegistry.clearServerState();
		SurvivorInventoryManager.clearServerState();
		com.hospital.objective.SpecialItemManager.clearServerState();
		LockedDoorManager.clearServerState();
		HelicopterManager.clearServerState();
		ElevatorManager.clearServerState();
		SewerManager.clearServerState();
		VentManager.clearServerState();
		com.hospital.escape.solo.SoloEscapeManager.clearServerState();
		PlayerSnapshotManager.clearServerState();
		this.currentSpawnPlan = null;
		this.endingCountdownTicks = 0;
		this.lobbyCountdownTicks = 0;
		this.matchElapsedTicks = 0;
		this.startedFromCountdown = false;
		this.selectedDoctorId = null;
		this.lastDoctorId = null;
		this.lastMatchEndPayload = null;
		this.lobbySpawnMap.clear();
		this.f1GameSpawnMap.clear();
		this.f2GameSpawnMap.clear();
		this.resetRegistry.clear();
		this.roleManager.clear();
	}
}
