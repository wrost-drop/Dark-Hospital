package com.hospital.client.camera;

import com.hospital.client.HospitalModClient;
import com.hospital.client.combat.ClientHealthController;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/**
 * Enforces role-locked camera perspectives and F5 disabling during ACTIVE matches:
 * - SURVIVOR: forced THIRD_PERSON_BACK at 30% closer zoom (2.8f default vs vanilla 4.0f)
 * - DOCTOR: forced FIRST_PERSON
 * - LOBBY / SPECTATOR: completely unlocked F5 & camera distance
 */
public final class ClientCameraController {
	public static final float VANILLA_THIRD_PERSON_DISTANCE = 4.0f;

	private static final HospitalConfig CLIENT_CONFIG = new HospitalConfig();
	private static boolean bypassingLock = false;

	private ClientCameraController() {
	}

	public static HospitalConfig getClientConfig() {
		return CLIENT_CONFIG;
	}

	public static void applySyncedConfig(HospitalConfig.CombatSettings settings) {
		CLIENT_CONFIG.applyCombatSettings(settings);
	}

	public static boolean isPerspectiveLocked(MatchState state, PlayerRole role, boolean enforce) {
		if (!enforce || state != MatchState.ACTIVE) {
			return false;
		}
		return role == PlayerRole.SURVIVOR || role == PlayerRole.DOCTOR;
	}

	private static boolean isLocalSpectatorOrDead(Minecraft mc) {
		return mc != null && mc.player != null
				&& (mc.player.isSpectator() || ClientHealthController.getLocalHealthState() == SurvivorHealthState.DEAD);
	}

	public static boolean isPerspectiveLocked() {
		if (bypassingLock || isLocalSpectatorOrDead(Minecraft.getInstance())) {
			return false;
		}
		return isPerspectiveLocked(
				HospitalModClient.getMatchState(),
				HospitalModClient.getPlayerRole(),
				CLIENT_CONFIG.enforceRoleCameraInMatch
		);
	}

	public static CameraType getRequiredCameraType(MatchState state, PlayerRole role, boolean enforce) {
		if (!isPerspectiveLocked(state, role, enforce)) {
			return null;
		}
		return role == PlayerRole.SURVIVOR ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON;
	}

	public static CameraType filterRequestedCameraType(CameraType requested) {
		CameraType required = getRequiredCameraType(
				HospitalModClient.getMatchState(),
				HospitalModClient.getPlayerRole(),
				CLIENT_CONFIG.enforceRoleCameraInMatch
		);
		return required != null ? required : requested;
	}

	public static float getSurvivorCameraDistance(MatchState state, PlayerRole role, double configuredDistance) {
		if (state == MatchState.ACTIVE && role == PlayerRole.SURVIVOR) {
			return (float) Math.max(1.5, Math.min(5.0, configuredDistance));
		}
		return VANILLA_THIRD_PERSON_DISTANCE;
	}

	public static float filterMaxZoom(float original) {
		if (isLocalSpectatorOrDead(Minecraft.getInstance())) {
			return original;
		}
		if (HospitalModClient.getMatchState() == MatchState.ACTIVE
				&& HospitalModClient.getPlayerRole() == PlayerRole.SURVIVOR
				&& CLIENT_CONFIG.enforceRoleCameraInMatch) {
			return (float) Math.max(1.5, Math.min(5.0, CLIENT_CONFIG.survivorCameraDistanceBlocks));
		}
		return original;
	}

	public static void enforceCurrentCamera(Minecraft mc) {
		if (mc == null || mc.options == null || isLocalSpectatorOrDead(mc)) {
			return;
		}
		CameraType required = getRequiredCameraType(
				HospitalModClient.getMatchState(),
				HospitalModClient.getPlayerRole(),
				CLIENT_CONFIG.enforceRoleCameraInMatch
		);
		if (required != null && mc.options.getCameraType() != required) {
			bypassingLock = true;
			try {
				mc.options.setCameraType(required);
			} finally {
				bypassingLock = false;
			}
		}
	}
}
