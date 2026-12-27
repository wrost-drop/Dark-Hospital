package com.hospital.client.combat;

import com.hospital.core.SurvivorHealthState;
import com.hospital.network.HospitalPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Tracks synced Survivor health states, co-op heal progress (shown to BOTH healer & patient),
 * and subtle injured blood drip particle cues on injured players.
 */
public final class ClientHealthController {
	private static final DustParticleOptions BLOOD_DRIP = new DustParticleOptions(new Vector3f(0.55f, 0.04f, 0.04f), 0.85f);

	private static final Map<UUID, HealthInfo> HEALTH_MAP = new HashMap<>();
	private static boolean healingActive = false;
	private static boolean localIsHealer = false;
	private static boolean localSelfHealing = false;
	private static int healProgressTicks = 0;
	private static int healTotalTicks = 320;
	private static int dripCounter = 0;

	private ClientHealthController() {
	}

	public static final class HealthInfo {
		public SurvivorHealthState state = SurvivorHealthState.HEALTHY;
		public int chairStages = 0;
		public int stageTimerTicks = 0;
		public int invulnTicks = 0;
	}

	public static HealthInfo getInfo(UUID playerId) {
		return HEALTH_MAP.computeIfAbsent(playerId, id -> new HealthInfo());
	}

	public static SurvivorHealthState getLocalHealthState() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return SurvivorHealthState.HEALTHY;
		}
		return getInfo(mc.player.getUUID()).state;
	}

	public static boolean isLocalHealingActive() {
		return healingActive;
	}

	public static boolean isLocalHealer() {
		return localIsHealer;
	}

	public static boolean isLocalSelfHealing() {
		return healingActive && localSelfHealing;
	}

	public static float getHealProgress() {
		return healTotalTicks <= 0 ? 0.0f : Math.max(0.0f, Math.min(1.0f, healProgressTicks / (float) healTotalTicks));
	}

	public static void onHealthSync(HospitalPayloads.SyncHealthStatePayload p) {
		HealthInfo info = getInfo(p.playerId());
		try {
			info.state = SurvivorHealthState.valueOf(p.healthState());
		} catch (IllegalArgumentException e) {
			info.state = SurvivorHealthState.HEALTHY;
		}
		info.chairStages = p.chairStages();
		info.stageTimerTicks = p.stageTimerTicks();
		info.invulnTicks = p.invulnTicks();
	}

	public static void onHealProgress(HospitalPayloads.HealProgressPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return;
		}
		UUID self = mc.player.getUUID();
		if (!self.equals(p.healerId()) && !self.equals(p.patientId())) {
			return;
		}
		healingActive = p.active();
		localIsHealer = self.equals(p.healerId());
		localSelfHealing = self.equals(p.healerId()) && self.equals(p.patientId());
		healProgressTicks = p.progressTicks();
		healTotalTicks = Math.max(1, p.totalTicks());
	}

	public static void tick(Minecraft mc) {
		if (mc.level == null || com.hospital.client.HospitalModClient.getMatchState() != com.hospital.core.MatchState.ACTIVE) {
			return;
		}
		dripCounter++;
		if (dripCounter % 12 != 0) {
			return;
		}
		var heli = com.hospital.client.state.ClientGameState.getHelicopterState();
		for (Player p : mc.level.players()) {
			if (com.hospital.client.state.ClientGameState.isPlayerInVent(p.getUUID())
					|| (heli != null && heli.passengers().contains(p.getUUID()))) {
				continue;
			}
			HealthInfo info = HEALTH_MAP.get(p.getUUID());
			if (info != null && info.state == SurvivorHealthState.INJURED) {
				mc.level.addParticle(
						BLOOD_DRIP,
						p.getX() + (mc.level.random.nextDouble() - 0.5) * 0.4,
						p.getY() + 0.75,
						p.getZ() + (mc.level.random.nextDouble() - 0.5) * 0.4,
						0.0, -0.04, 0.0
				);
			}
		}
	}

	public static void resetOnDisconnect() {
		HEALTH_MAP.clear();
		healingActive = false;
		localIsHealer = false;
		localSelfHealing = false;
		healProgressTicks = 0;
	}
}
