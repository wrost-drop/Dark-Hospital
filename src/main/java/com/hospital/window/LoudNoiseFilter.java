package com.hospital.window;

import com.hospital.core.PlayerRole;

public final class LoudNoiseFilter {
	private LoudNoiseFilter() {
	}

	public static boolean shouldNotify(VaultType type, PlayerRole recipientRole, double distSq, double radiusBlocks) {
		if (type == null || !type.isLoud()) {
			return false;
		}
		if (recipientRole != PlayerRole.DOCTOR) {
			return false;
		}
		if (radiusBlocks <= 0.0 || distSq < 0.0) {
			return false;
		}
		return distSq <= radiusBlocks * radiusBlocks;
	}
}
