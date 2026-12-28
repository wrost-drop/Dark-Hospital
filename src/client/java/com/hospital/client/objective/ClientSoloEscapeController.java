package com.hospital.client.objective;

import com.hospital.client.HospitalModClient;
import com.hospital.client.state.ClientGameState;
import com.hospital.core.MatchState;
import com.hospital.escape.solo.SoloEscapeStateMachine;
import com.hospital.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * Client-side positional ambient sound & subtle close-range particles for the active 1v1 solo escape.
 * Strictly silent beyond ambientRadius (default 10.0 blocks). Zero allocations when dormant.
 */
public final class ClientSoloEscapeController {
	private static final int SOUND_INTERVAL_TICKS = 24;
	private static final double PARTICLE_RADIUS_SQ = 12.0 * 12.0;

	private static int soundCooldown = 0;
	private static int particleCooldown = 0;

	private ClientSoloEscapeController() {
	}

	public static void tick(Minecraft mc) {
		if (mc == null || mc.player == null || mc.level == null
				|| HospitalModClient.getMatchState() != MatchState.ACTIVE) {
			soundCooldown = 0;
			particleCooldown = 0;
			return;
		}
		ClientGameState.SoloEscapeSnapshot snap = ClientGameState.getSoloEscapeState();
		if (!"OPEN".equals(snap.phase()) || !snap.hasPos()) {
			soundCooldown = 0;
			particleCooldown = 0;
			return;
		}

		boolean isHatch = "HATCH".equals(snap.type());
		BlockPos anchor = snap.pos();
		double cx = anchor.getX() + 0.5;
		double cy = anchor.getY() + (isHatch ? 0.35 : 1.0);
		double cz = anchor.getZ() + 0.5;
		if (!isHatch) {
			switch (snap.facing()) {
				case "south" -> cx += 0.5;
				case "north" -> cx -= 0.5;
				case "east" -> cz -= 0.5;
				case "west" -> cz += 0.5;
				default -> {}
			}
		}

		double dx = mc.player.getX() - cx;
		double dy = (mc.player.getY() + 1.0) - cy;
		double dz = mc.player.getZ() - cz;
		double distSq = dx * dx + dy * dy + dz * dz;
		double radius = Math.max(0.0, snap.ambientRadius());

		if (soundCooldown > 0) {
			soundCooldown--;
		}
		if (distSq <= radius * radius && radius > 0.0) {
			if (soundCooldown <= 0) {
				double dist = Math.sqrt(distSq);
				float vol = SoloEscapeStateMachine.computeAmbientVolume(dist, radius);
				if (vol > 0.01f) {
					SoundEvent ev = isHatch ? ModSounds.HATCH_AMBIENT : ModSounds.BROKEN_WINDOW_AMBIENT;
					float pitch = isHatch ? 0.72f : 0.55f;
					mc.level.playLocalSound(cx, cy, cz, ev, SoundSource.AMBIENT, vol * 0.85f, pitch, false);
				}
				soundCooldown = SOUND_INTERVAL_TICKS;
			}
		} else {
			soundCooldown = 0;
		}

		if (particleCooldown > 0) {
			particleCooldown--;
		} else if (distSq <= PARTICLE_RADIUS_SQ) {
			particleCooldown = 6;
			double ox = (mc.level.random.nextDouble() - 0.5) * 0.8;
			double oz = (mc.level.random.nextDouble() - 0.5) * 0.8;
			if (isHatch) {
				mc.level.addParticle(ParticleTypes.CLOUD, cx + ox, cy + 0.05, cz + oz, 0.0, 0.035, 0.0);
			} else {
				mc.level.addParticle(ParticleTypes.WHITE_ASH, cx + ox, cy + (mc.level.random.nextDouble() - 0.5) * 1.2, cz + oz, 0.0, -0.02, 0.0);
			}
		}
	}

	public static void resetOnDisconnect() {
		soundCooldown = 0;
		particleCooldown = 0;
	}
}
