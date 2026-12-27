package com.hospital.window;

import com.hospital.config.HospitalConfig;

public enum VaultType {
	FAST,
	MEDIUM,
	SLOW,
	DOCTOR,
	PALLET_FAST,
	PALLET_SLOW;

	public boolean isLoud() {
		return this == FAST || this == MEDIUM || this == PALLET_FAST;
	}

	public boolean isLoud(HospitalConfig cfg) {
		if (this == PALLET_FAST) {
			return cfg.palletLoudNoiseOnFastVault;
		}
		return isLoud();
	}

	public boolean isFastMomentum() {
		return this == FAST || this == PALLET_FAST;
	}

	public double durationSeconds(HospitalConfig cfg) {
		return switch (this) {
			case FAST -> cfg.survivorFastVaultSeconds;
			case MEDIUM -> cfg.survivorMediumVaultSeconds;
			case SLOW -> cfg.survivorSlowVaultSeconds;
			case DOCTOR -> cfg.doctorVaultSeconds;
			case PALLET_FAST -> cfg.palletFastVaultSeconds;
			case PALLET_SLOW -> cfg.palletSlowVaultSeconds;
		};
	}

	public int durationTicks(HospitalConfig cfg) {
		return HospitalConfig.secondsToTicks(durationSeconds(cfg));
	}

	public static VaultType fromName(String name) {
		if (name == null) {
			return SLOW;
		}
		try {
			return VaultType.valueOf(name);
		} catch (IllegalArgumentException e) {
			return SLOW;
		}
	}
}
