package com.hospital.doctor;

/**
 * State machine for Doctor's role-bound abilities (Discharge & Wailing Scream).
 * Whenever state != IDLE, Doctor cannot swing Scalpel, vault windows, break pallets, or jump.
 */
public enum DoctorAbilityState {
	IDLE,
	CHARGING_DISCHARGE,
	DISCHARGE_CANCEL_SLOW,
	DISCHARGE_POST_SLOW,
	CHARGING_SCREAM;

	public boolean isActionBlocked() {
		return this != IDLE;
	}

	public static DoctorAbilityState fromName(String raw) {
		if (raw == null) {
			return IDLE;
		}
		for (DoctorAbilityState s : values()) {
			if (s.name().equalsIgnoreCase(raw)) {
				return s;
			}
		}
		return IDLE;
	}
}
