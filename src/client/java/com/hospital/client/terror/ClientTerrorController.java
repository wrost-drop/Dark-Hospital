package com.hospital.client.terror;

import com.hospital.client.HospitalModClient;
import com.hospital.client.state.ClientGameState;
import com.hospital.core.PlayerRole;
import com.hospital.doctor.TerrorRadiusManager;
import com.hospital.network.HospitalPayloads;
import com.hospital.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/**
 * Drives the Survivor Terror Radius double-beat heartbeat audio (lub-dub)
 * and smooth visual pulse synced into ClientGameState.
 */
public final class ClientTerrorController {
	private static float serverIntensity = 0.0f;
	private static float serverDistance = -1.0f;
	private static float smoothedIntensity = 0.0f;
	private static float heartbeatPulse = 0.0f;
	private static int beatCooldownTicks = 0;
	private static int secondBeatDelayTicks = -1;

	private ClientTerrorController() {
	}

	public static void onServerSync(HospitalPayloads.TerrorRadiusSyncPayload payload) {
		serverIntensity = Math.max(0.0f, Math.min(1.0f, payload.intensity()));
		serverDistance = payload.distanceBlocks();
	}

	public static void tick(Minecraft mc) {
		LocalPlayer self = mc.player;
		if (self == null || mc.level == null || self.isSpectator()
				|| HospitalModClient.getMatchState() != com.hospital.core.MatchState.ACTIVE
				|| HospitalModClient.getPlayerRole() != PlayerRole.SURVIVOR) {
			serverIntensity = 0.0f;
			smoothedIntensity = 0.0f;
			heartbeatPulse = 0.0f;
			beatCooldownTicks = 0;
			secondBeatDelayTicks = -1;
			ClientGameState.updateTerrorRadius(0.0f, -1.0f, 0.0f);
			return;
		}

		// Refine using loaded Doctor entity position for smooth 20Hz response
		float targetIntensity = serverIntensity;
		float targetDistance = serverDistance;
		double radius = ClientGameState.getDoctorConfig().terrorRadiusBlocks;
		for (Player other : mc.level.players()) {
			if (other == self || !other.isAlive()) {
				continue;
			}
			ClientGameState.PlayerHudSnapshot snap = ClientGameState.getRosterEntry(other.getUUID());
			if (snap != null && snap.role() == PlayerRole.DOCTOR) {
				double d = Math.sqrt(self.distanceToSqr(other));
				targetDistance = (float) d;
				targetIntensity = TerrorRadiusManager.computeIntensity(d, radius);
				break;
			}
		}

		smoothedIntensity += (targetIntensity - smoothedIntensity) * 0.25f;
		if (smoothedIntensity < 0.01f && targetIntensity <= 0.0f) {
			smoothedIntensity = 0.0f;
		}
		heartbeatPulse = Math.max(0.0f, heartbeatPulse - 0.14f);

		if (smoothedIntensity > 0.02f) {
			if (secondBeatDelayTicks > 0) {
				secondBeatDelayTicks--;
				if (secondBeatDelayTicks == 0) {
					float vol = 0.14f + smoothedIntensity * 0.62f;
					self.playSound(ModSounds.HEARTBEAT, vol, 0.50f + smoothedIntensity * 0.08f);
					heartbeatPulse = Math.max(heartbeatPulse, 0.72f);
					secondBeatDelayTicks = -1;
				}
			}

			if (beatCooldownTicks > 0) {
				beatCooldownTicks--;
			} else {
				float vol = 0.18f + smoothedIntensity * 0.68f;
				self.playSound(ModSounds.HEARTBEAT, vol, 0.62f + smoothedIntensity * 0.10f);
				heartbeatPulse = 1.0f;
				beatCooldownTicks = TerrorRadiusManager.computeBeatIntervalTicks(smoothedIntensity);
				secondBeatDelayTicks = 3;
			}
		} else {
			beatCooldownTicks = 0;
			secondBeatDelayTicks = -1;
		}

		ClientGameState.updateTerrorRadius(smoothedIntensity, targetDistance, heartbeatPulse);
	}

	public static void resetOnDisconnect() {
		serverIntensity = 0.0f;
		serverDistance = -1.0f;
		smoothedIntensity = 0.0f;
		heartbeatPulse = 0.0f;
		beatCooldownTicks = 0;
		secondBeatDelayTicks = -1;
	}
}
