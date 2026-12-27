package com.hospital.anim;

import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;

/**
 * Pure headless animation state and priority resolver for Doctor (3P/1P) and Survivor (3P).
 * Zero Minecraft client imports so JUnit 5 tests can exhaustively verify all rules.
 */
public final class PlayerAnimStateResolver {
	public static final double MOVE_SPEED_THRESHOLD = 0.03;

	private PlayerAnimStateResolver() {
	}

	public static int doctorPriority(String clipId) {
		if (clipId == null) {
			return 0;
		}
		return switch (clipId) {
			case HospitalAnimClips.DOCTOR_PALLET_STUN -> 120;
			case HospitalAnimClips.DOCTOR_ATTACK_HIT_LOCK -> 110;
			case HospitalAnimClips.DOCTOR_ATTACK_LUNGE -> 100;
			case HospitalAnimClips.DOCTOR_ATTACK_MISS_RECOVERY -> 90;
			case HospitalAnimClips.DOCTOR_PALLET_BREAK -> 80;
			case HospitalAnimClips.DOCTOR_VAULT_WINDOW -> 70;
			case HospitalAnimClips.DOCTOR_SCREAM_RELEASE -> 60;
			case HospitalAnimClips.DOCTOR_SCREAM_CHARGE -> 50;
			case HospitalAnimClips.DOCTOR_DISCHARGE_RELEASE -> 40;
			case HospitalAnimClips.DOCTOR_DISCHARGE_CHARGE -> 30;
			case HospitalAnimClips.DOCTOR_WALK -> 20;
			case HospitalAnimClips.DOCTOR_IDLE -> 10;
			default -> 0;
		};
	}

	public static int survivorPriority(String clipId) {
		if (clipId == null) {
			return 0;
		}
		return switch (clipId) {
			case HospitalAnimClips.SURVIVOR_CHAIR_DEATH -> 140;
			case HospitalAnimClips.SURVIVOR_CHAIR_SHOCK_FAIL -> 130;
			case HospitalAnimClips.SURVIVOR_CHAIR_RESCUE_RECEIVE -> 120;
			case HospitalAnimClips.SURVIVOR_CHAIR_SIT_STAGE2,
					HospitalAnimClips.SURVIVOR_CHAIR_SIT_STAGE1 -> 110;
			case HospitalAnimClips.SURVIVOR_VAULT_WINDOW_FAST,
					HospitalAnimClips.SURVIVOR_VAULT_WINDOW_MEDIUM,
					HospitalAnimClips.SURVIVOR_VAULT_WINDOW_SLOW,
					HospitalAnimClips.SURVIVOR_PALLET_VAULT_FAST,
					HospitalAnimClips.SURVIVOR_PALLET_VAULT_SLOW -> 100;
			case HospitalAnimClips.SURVIVOR_PALLET_DROP -> 90;
			case HospitalAnimClips.SURVIVOR_CHAIR_RESCUE_GIVE -> 80;
			case HospitalAnimClips.SURVIVOR_HIT_FLINCH -> 70;
			case HospitalAnimClips.SURVIVOR_HEAL_GIVE,
					HospitalAnimClips.SURVIVOR_HEAL_RECEIVE -> 60;
			case HospitalAnimClips.SURVIVOR_SPRINT_INJURED,
					HospitalAnimClips.SURVIVOR_WALK_INJURED,
					HospitalAnimClips.SURVIVOR_IDLE_INJURED -> 25;
			case HospitalAnimClips.SURVIVOR_SPRINT_HEALTHY,
					HospitalAnimClips.SURVIVOR_WALK_HEALTHY,
					HospitalAnimClips.SURVIVOR_IDLE_HEALTHY -> 10;
			default -> 0;
		};
	}

	public static String resolveDoctorClip(String activeOverrideClip, double horizontalSpeed) {
		if (HospitalAnimClips.isDoctorClip(activeOverrideClip)
				&& doctorPriority(activeOverrideClip) > doctorPriority(HospitalAnimClips.DOCTOR_WALK)) {
			return activeOverrideClip;
		}
		return horizontalSpeed >= MOVE_SPEED_THRESHOLD
				? HospitalAnimClips.DOCTOR_WALK
				: HospitalAnimClips.DOCTOR_IDLE;
	}

	public static String resolveSurvivorClip(
			String activeOverrideClip,
			SurvivorHealthState healthState,
			int chairStage,
			double horizontalSpeed,
			boolean sprinting
	) {
		SurvivorHealthState effectiveHealth = healthState == null ? SurvivorHealthState.HEALTHY : healthState;
		if (effectiveHealth == SurvivorHealthState.ON_CHAIR) {
			if (chairStage >= 3 || HospitalAnimClips.SURVIVOR_CHAIR_DEATH.equals(activeOverrideClip)) {
				return HospitalAnimClips.SURVIVOR_CHAIR_DEATH;
			}
			if (HospitalAnimClips.SURVIVOR_CHAIR_SHOCK_FAIL.equals(activeOverrideClip)) {
				return HospitalAnimClips.SURVIVOR_CHAIR_SHOCK_FAIL;
			}
			return chairStage == 2
					? HospitalAnimClips.SURVIVOR_CHAIR_SIT_STAGE2
					: HospitalAnimClips.SURVIVOR_CHAIR_SIT_STAGE1;
		}

		if (HospitalAnimClips.isSurvivorClip(activeOverrideClip)
				&& survivorPriority(activeOverrideClip) > survivorPriority(HospitalAnimClips.SURVIVOR_IDLE_INJURED)) {
			return activeOverrideClip;
		}

		boolean injured = effectiveHealth == SurvivorHealthState.INJURED;
		if (horizontalSpeed < MOVE_SPEED_THRESHOLD) {
			return injured ? HospitalAnimClips.SURVIVOR_IDLE_INJURED : HospitalAnimClips.SURVIVOR_IDLE_HEALTHY;
		}
		if (sprinting) {
			return injured ? HospitalAnimClips.SURVIVOR_SPRINT_INJURED : HospitalAnimClips.SURVIVOR_SPRINT_HEALTHY;
		}
		return injured ? HospitalAnimClips.SURVIVOR_WALK_INJURED : HospitalAnimClips.SURVIVOR_WALK_HEALTHY;
	}

	public static boolean shouldReplacePlayerModel(
			MatchState matchState,
			PlayerRole role,
			SurvivorHealthState healthState,
			boolean spectator
	) {
		if (matchState != MatchState.ACTIVE || spectator || role == null) {
			return false;
		}
		if (role == PlayerRole.DOCTOR) {
			return true;
		}
		return role == PlayerRole.SURVIVOR && healthState != SurvivorHealthState.DEAD;
	}

	public static boolean shouldApplyDoctorHeadTracking(String activeClip) {
		if (activeClip == null) {
			return true;
		}
		return switch (activeClip) {
			case HospitalAnimClips.DOCTOR_PALLET_STUN,
					HospitalAnimClips.DOCTOR_SCREAM_RELEASE,
					HospitalAnimClips.DOCTOR_ATTACK_LUNGE,
					HospitalAnimClips.DOCTOR_ATTACK_HIT_LOCK,
					HospitalAnimClips.DOCTOR_ATTACK_MISS_RECOVERY,
					HospitalAnimClips.DOCTOR_VAULT_WINDOW,
					HospitalAnimClips.DOCTOR_PALLET_BREAK -> false;
			default -> true;
		};
	}

	public static boolean shouldApplySurvivorHeadTracking(String activeClip) {
		if (activeClip == null) {
			return false;
		}
		return switch (activeClip) {
			case HospitalAnimClips.SURVIVOR_IDLE_HEALTHY,
					HospitalAnimClips.SURVIVOR_WALK_HEALTHY,
					HospitalAnimClips.SURVIVOR_SPRINT_HEALTHY,
					HospitalAnimClips.SURVIVOR_IDLE_INJURED,
					HospitalAnimClips.SURVIVOR_WALK_INJURED,
					HospitalAnimClips.SURVIVOR_SPRINT_INJURED -> true;
			default -> false;
		};
	}
}
