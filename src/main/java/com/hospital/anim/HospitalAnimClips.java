package com.hospital.anim;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Verbatim GeckoLib animation clip IDs (NO "animation." prefix!) matching all 47 unique clips
 * across doctor.animation.json (12), doctor_fp.animation.json (12),
 * survivor.animation.json (21), electric_chair.animation.json (8), and helicopter.animation.json (6).
 */
public final class HospitalAnimClips {
	public enum PlayMode {
		LOOP,
		ONCE,
		HOLD
	}

	// ---- Doctor (12 clips, shared by doctor and doctor_fp) ----
	public static final String DOCTOR_IDLE = "doctor.idle";
	public static final String DOCTOR_WALK = "doctor.walk";
	public static final String DOCTOR_ATTACK_LUNGE = "doctor.attack_lunge";
	public static final String DOCTOR_ATTACK_HIT_LOCK = "doctor.attack_hit_lock";
	public static final String DOCTOR_ATTACK_MISS_RECOVERY = "doctor.attack_miss_recovery";
	public static final String DOCTOR_VAULT_WINDOW = "doctor.vault_window";
	public static final String DOCTOR_PALLET_STUN = "doctor.pallet_stun";
	public static final String DOCTOR_PALLET_BREAK = "doctor.pallet_break";
	public static final String DOCTOR_DISCHARGE_CHARGE = "doctor.discharge_charge";
	public static final String DOCTOR_DISCHARGE_RELEASE = "doctor.discharge_release";
	public static final String DOCTOR_SCREAM_CHARGE = "doctor.scream_charge";
	public static final String DOCTOR_SCREAM_RELEASE = "doctor.scream_release";

	// ---- Survivor (21 clips) ----
	public static final String SURVIVOR_IDLE_HEALTHY = "survivor.idle_healthy";
	public static final String SURVIVOR_WALK_HEALTHY = "survivor.walk_healthy";
	public static final String SURVIVOR_SPRINT_HEALTHY = "survivor.sprint_healthy";
	public static final String SURVIVOR_IDLE_INJURED = "survivor.idle_injured";
	public static final String SURVIVOR_WALK_INJURED = "survivor.walk_injured";
	public static final String SURVIVOR_SPRINT_INJURED = "survivor.sprint_injured";
	public static final String SURVIVOR_HIT_FLINCH = "survivor.hit_flinch";
	public static final String SURVIVOR_HEAL_GIVE = "survivor.heal_give";
	public static final String SURVIVOR_HEAL_RECEIVE = "survivor.heal_receive";
	public static final String SURVIVOR_CHAIR_SIT_STAGE1 = "survivor.chair_sit_stage1";
	public static final String SURVIVOR_CHAIR_SIT_STAGE2 = "survivor.chair_sit_stage2";
	public static final String SURVIVOR_CHAIR_SHOCK_FAIL = "survivor.chair_shock_fail";
	public static final String SURVIVOR_CHAIR_DEATH = "survivor.chair_death";
	public static final String SURVIVOR_CHAIR_RESCUE_GIVE = "survivor.chair_rescue_give";
	public static final String SURVIVOR_CHAIR_RESCUE_RECEIVE = "survivor.chair_rescue_receive";
	public static final String SURVIVOR_VAULT_WINDOW_FAST = "survivor.vault_window_fast";
	public static final String SURVIVOR_VAULT_WINDOW_MEDIUM = "survivor.vault_window_medium";
	public static final String SURVIVOR_VAULT_WINDOW_SLOW = "survivor.vault_window_slow";
	public static final String SURVIVOR_PALLET_DROP = "survivor.pallet_drop";
	public static final String SURVIVOR_PALLET_VAULT_FAST = "survivor.pallet_vault_fast";
	public static final String SURVIVOR_PALLET_VAULT_SLOW = "survivor.pallet_vault_slow";

	// ---- Electric Chair (8 clips) ----
	public static final String CHAIR_IDLE_EMPTY = "chair.idle_empty";
	public static final String CHAIR_LOCKS_SNAP = "chair.locks_snap";
	public static final String CHAIR_STAGE1_ACTIVE = "chair.stage1_active";
	public static final String CHAIR_STAGE2_ACTIVE = "chair.stage2_active";
	public static final String CHAIR_SKILLCHECK_FAIL_SPARK = "chair.skillcheck_fail_spark";
	public static final String CHAIR_STAGE3_EXECUTE = "chair.stage3_execute";
	public static final String CHAIR_CORPSE_IDLE = "chair.corpse_idle";
	public static final String CHAIR_CORPSE_DISSOLVE = "chair.corpse_dissolve";

	// ---- Helicopter (6 clips) ----
	public static final String HELI_IDLE_INCOMPLETE = "helicopter.idle_incomplete";
	public static final String HELI_READY = "helicopter.ready";
	public static final String HELI_SHAKE_EJECT = "helicopter.shake_eject";
	public static final String HELI_ENGINE_START = "helicopter.engine_start";
	public static final String HELI_TAKEOFF = "helicopter.takeoff";
	public static final String HELI_SCREAM_DISABLED = "helicopter.scream_disabled";

	public static final List<String> DOCTOR_CLIPS = List.of(
			DOCTOR_IDLE,
			DOCTOR_WALK,
			DOCTOR_ATTACK_LUNGE,
			DOCTOR_ATTACK_HIT_LOCK,
			DOCTOR_ATTACK_MISS_RECOVERY,
			DOCTOR_VAULT_WINDOW,
			DOCTOR_PALLET_STUN,
			DOCTOR_PALLET_BREAK,
			DOCTOR_DISCHARGE_CHARGE,
			DOCTOR_DISCHARGE_RELEASE,
			DOCTOR_SCREAM_CHARGE,
			DOCTOR_SCREAM_RELEASE
	);

	public static final List<String> SURVIVOR_CLIPS = List.of(
			SURVIVOR_IDLE_HEALTHY,
			SURVIVOR_WALK_HEALTHY,
			SURVIVOR_SPRINT_HEALTHY,
			SURVIVOR_IDLE_INJURED,
			SURVIVOR_WALK_INJURED,
			SURVIVOR_SPRINT_INJURED,
			SURVIVOR_HIT_FLINCH,
			SURVIVOR_HEAL_GIVE,
			SURVIVOR_HEAL_RECEIVE,
			SURVIVOR_CHAIR_SIT_STAGE1,
			SURVIVOR_CHAIR_SIT_STAGE2,
			SURVIVOR_CHAIR_SHOCK_FAIL,
			SURVIVOR_CHAIR_DEATH,
			SURVIVOR_CHAIR_RESCUE_GIVE,
			SURVIVOR_CHAIR_RESCUE_RECEIVE,
			SURVIVOR_VAULT_WINDOW_FAST,
			SURVIVOR_VAULT_WINDOW_MEDIUM,
			SURVIVOR_VAULT_WINDOW_SLOW,
			SURVIVOR_PALLET_DROP,
			SURVIVOR_PALLET_VAULT_FAST,
			SURVIVOR_PALLET_VAULT_SLOW
	);

	public static final List<String> CHAIR_CLIPS = List.of(
			CHAIR_IDLE_EMPTY,
			CHAIR_LOCKS_SNAP,
			CHAIR_STAGE1_ACTIVE,
			CHAIR_STAGE2_ACTIVE,
			CHAIR_SKILLCHECK_FAIL_SPARK,
			CHAIR_STAGE3_EXECUTE,
			CHAIR_CORPSE_IDLE,
			CHAIR_CORPSE_DISSOLVE
	);

	public static final List<String> HELI_CLIPS = List.of(
			HELI_IDLE_INCOMPLETE,
			HELI_READY,
			HELI_SHAKE_EJECT,
			HELI_ENGINE_START,
			HELI_TAKEOFF,
			HELI_SCREAM_DISABLED
	);

	public static final Map<String, PlayMode> PLAY_MODES;

	static {
		Map<String, PlayMode> modes = new LinkedHashMap<>();
		// Doctor
		modes.put(DOCTOR_IDLE, PlayMode.LOOP);
		modes.put(DOCTOR_WALK, PlayMode.LOOP);
		modes.put(DOCTOR_ATTACK_LUNGE, PlayMode.ONCE);
		modes.put(DOCTOR_ATTACK_HIT_LOCK, PlayMode.ONCE);
		modes.put(DOCTOR_ATTACK_MISS_RECOVERY, PlayMode.ONCE);
		modes.put(DOCTOR_VAULT_WINDOW, PlayMode.ONCE);
		modes.put(DOCTOR_PALLET_STUN, PlayMode.ONCE);
		modes.put(DOCTOR_PALLET_BREAK, PlayMode.ONCE);
		modes.put(DOCTOR_DISCHARGE_CHARGE, PlayMode.HOLD);
		modes.put(DOCTOR_DISCHARGE_RELEASE, PlayMode.ONCE);
		modes.put(DOCTOR_SCREAM_CHARGE, PlayMode.HOLD);
		modes.put(DOCTOR_SCREAM_RELEASE, PlayMode.ONCE);
		// Survivor
		modes.put(SURVIVOR_IDLE_HEALTHY, PlayMode.LOOP);
		modes.put(SURVIVOR_WALK_HEALTHY, PlayMode.LOOP);
		modes.put(SURVIVOR_SPRINT_HEALTHY, PlayMode.LOOP);
		modes.put(SURVIVOR_IDLE_INJURED, PlayMode.LOOP);
		modes.put(SURVIVOR_WALK_INJURED, PlayMode.LOOP);
		modes.put(SURVIVOR_SPRINT_INJURED, PlayMode.LOOP);
		modes.put(SURVIVOR_HIT_FLINCH, PlayMode.ONCE);
		modes.put(SURVIVOR_HEAL_GIVE, PlayMode.LOOP);
		modes.put(SURVIVOR_HEAL_RECEIVE, PlayMode.LOOP);
		modes.put(SURVIVOR_CHAIR_SIT_STAGE1, PlayMode.LOOP);
		modes.put(SURVIVOR_CHAIR_SIT_STAGE2, PlayMode.LOOP);
		modes.put(SURVIVOR_CHAIR_SHOCK_FAIL, PlayMode.ONCE);
		modes.put(SURVIVOR_CHAIR_DEATH, PlayMode.ONCE);
		modes.put(SURVIVOR_CHAIR_RESCUE_GIVE, PlayMode.ONCE);
		modes.put(SURVIVOR_CHAIR_RESCUE_RECEIVE, PlayMode.ONCE);
		modes.put(SURVIVOR_VAULT_WINDOW_FAST, PlayMode.ONCE);
		modes.put(SURVIVOR_VAULT_WINDOW_MEDIUM, PlayMode.ONCE);
		modes.put(SURVIVOR_VAULT_WINDOW_SLOW, PlayMode.ONCE);
		modes.put(SURVIVOR_PALLET_DROP, PlayMode.ONCE);
		modes.put(SURVIVOR_PALLET_VAULT_FAST, PlayMode.ONCE);
		modes.put(SURVIVOR_PALLET_VAULT_SLOW, PlayMode.ONCE);
		// Electric Chair
		modes.put(CHAIR_IDLE_EMPTY, PlayMode.LOOP);
		modes.put(CHAIR_LOCKS_SNAP, PlayMode.ONCE);
		modes.put(CHAIR_STAGE1_ACTIVE, PlayMode.LOOP);
		modes.put(CHAIR_STAGE2_ACTIVE, PlayMode.LOOP);
		modes.put(CHAIR_SKILLCHECK_FAIL_SPARK, PlayMode.ONCE);
		modes.put(CHAIR_STAGE3_EXECUTE, PlayMode.ONCE);
		modes.put(CHAIR_CORPSE_IDLE, PlayMode.LOOP);
		modes.put(CHAIR_CORPSE_DISSOLVE, PlayMode.ONCE);
		// Helicopter
		modes.put(HELI_IDLE_INCOMPLETE, PlayMode.LOOP);
		modes.put(HELI_READY, PlayMode.LOOP);
		modes.put(HELI_SHAKE_EJECT, PlayMode.LOOP);
		modes.put(HELI_ENGINE_START, PlayMode.ONCE);
		modes.put(HELI_TAKEOFF, PlayMode.ONCE);
		modes.put(HELI_SCREAM_DISABLED, PlayMode.LOOP);

		PLAY_MODES = Collections.unmodifiableMap(modes);
	}

	private HospitalAnimClips() {
	}

	public static PlayMode playMode(String clipId) {
		return PLAY_MODES.getOrDefault(clipId, PlayMode.ONCE);
	}

	public static boolean isDoctorClip(String clipId) {
		return clipId != null && clipId.startsWith("doctor.") && PLAY_MODES.containsKey(clipId);
	}

	public static boolean isSurvivorClip(String clipId) {
		return clipId != null && clipId.startsWith("survivor.") && PLAY_MODES.containsKey(clipId);
	}

	public static boolean isChairClip(String clipId) {
		return clipId != null && clipId.startsWith("chair.") && PLAY_MODES.containsKey(clipId);
	}

	public static boolean isHelicopterClip(String clipId) {
		return clipId != null && clipId.startsWith("helicopter.") && PLAY_MODES.containsKey(clipId);
	}
}
