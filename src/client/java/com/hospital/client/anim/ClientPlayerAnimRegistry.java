package com.hospital.client.anim;

import com.hospital.client.HospitalModClient;
import com.hospital.client.combat.ClientHealthController;
import com.hospital.client.render.geo.DoctorFpGeoRenderer;
import com.hospital.client.render.geo.DoctorGeoRenderer;
import com.hospital.client.render.geo.SurvivorGeoRenderer;
import com.hospital.client.state.ClientGameState;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.network.HospitalPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Central client registry for GeckoLib player animatables and lazy singleton GeoObjectRenderers.
 * Cleared cleanly on disconnect and returning to LOBBY.
 */
public final class ClientPlayerAnimRegistry {
	private static final Map<UUID, HospitalPlayerAnimatable> PLAYERS = new HashMap<>();
	private static final Set<UUID> ONLINE_SCRATCH = new HashSet<>();

	private static DoctorFpAnimatable localDoctorFp = null;
	private static UUID localDoctorFpOwner = null;

	private static DoctorGeoRenderer doctorRenderer = null;
	private static DoctorFpGeoRenderer doctorFpRenderer = null;
	private static SurvivorGeoRenderer survivorRenderer = null;

	private ClientPlayerAnimRegistry() {
	}

	public record ResolvedPlayerState(PlayerRole role, SurvivorHealthState healthState, int chairStage) {
	}

	public static HospitalPlayerAnimatable getOrCreate(UUID playerId) {
		return PLAYERS.computeIfAbsent(playerId, HospitalPlayerAnimatable::new);
	}

	public static DoctorFpAnimatable getOrCreateDoctorFp(UUID playerId) {
		if (localDoctorFp == null || !playerId.equals(localDoctorFpOwner)) {
			localDoctorFpOwner = playerId;
			localDoctorFp = new DoctorFpAnimatable(getOrCreate(playerId));
		}
		return localDoctorFp;
	}

	public static DoctorGeoRenderer getDoctorRenderer() {
		if (doctorRenderer == null) {
			doctorRenderer = new DoctorGeoRenderer();
		}
		return doctorRenderer;
	}

	public static DoctorFpGeoRenderer getDoctorFpRenderer() {
		if (doctorFpRenderer == null) {
			doctorFpRenderer = new DoctorFpGeoRenderer();
		}
		return doctorFpRenderer;
	}

	public static SurvivorGeoRenderer getSurvivorRenderer() {
		if (survivorRenderer == null) {
			survivorRenderer = new SurvivorGeoRenderer();
		}
		return survivorRenderer;
	}

	public static ResolvedPlayerState resolvePlayerState(AbstractClientPlayer player) {
		UUID id = player.getUUID();
		ClientGameState.PlayerHudSnapshot snap = ClientGameState.getRosterEntry(id);
		if (snap != null) {
			return new ResolvedPlayerState(snap.role(), snap.healthState(), snap.chairStages());
		}
		Minecraft mc = Minecraft.getInstance();
		PlayerRole role = (mc.player != null && id.equals(mc.player.getUUID()))
				? HospitalModClient.getPlayerRole()
				: PlayerRole.SPECTATOR;
		ClientHealthController.HealthInfo hi = ClientHealthController.getInfo(id);
		return new ResolvedPlayerState(role, hi.state, hi.chairStages);
	}

	public static void onAnimEvent(HospitalPayloads.PlayerAnimEventPayload payload) {
		if (payload == null || payload.playerId() == null) {
			return;
		}
		getOrCreate(payload.playerId()).applyEvent(
				payload.clipId(),
				payload.durationTicks(),
				payload.holdLastFrame()
		);
	}

	public static void onVaultEnded(UUID playerId) {
		HospitalPlayerAnimatable anim = PLAYERS.get(playerId);
		if (anim != null) {
			anim.clearOverrideIfVault();
		}
	}

	public static void tick(Minecraft mc) {
		if (mc == null || mc.level == null || HospitalModClient.getMatchState() != MatchState.ACTIVE) {
			return;
		}
		ONLINE_SCRATCH.clear();
		for (AbstractClientPlayer p : mc.level.players()) {
			UUID id = p.getUUID();
			ONLINE_SCRATCH.add(id);
			ResolvedPlayerState state = resolvePlayerState(p);
			getOrCreate(id).tick(p, state.role(), state.healthState(), state.chairStage());
		}
		if (PLAYERS.size() > ONLINE_SCRATCH.size()) {
			PLAYERS.keySet().removeIf(id -> !ONLINE_SCRATCH.contains(id));
		}
	}

	public static void clearAll() {
		PLAYERS.clear();
		ONLINE_SCRATCH.clear();
		localDoctorFp = null;
		localDoctorFpOwner = null;
	}
}
