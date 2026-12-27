package com.hospital.aura;

public enum ExitStatus {
	INACTIVE,
	READY,
	DEPARTED;

	public static ExitStatus fromName(String raw) {
		if (raw == null) {
			return INACTIVE;
		}
		for (ExitStatus s : values()) {
			if (s.name().equalsIgnoreCase(raw)) {
				return s;
			}
		}
		return INACTIVE;
	}
}
