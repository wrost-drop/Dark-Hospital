package com.hospital.client.aura;

import com.hospital.block.PalletBlock;
import com.hospital.block.WindowBlock;
import com.hospital.chair.ChairOccupancy;
import com.hospital.client.HospitalModClient;
import com.hospital.client.chair.ClientChairController;
import com.hospital.client.state.ClientGameState;
import com.hospital.client.window.ClientVaultController;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import com.hospital.network.HospitalPayloads;
import com.hospital.pallet.PalletState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Unified client-side aura manager:
 * - Entity silhouette auras (native MC glowing outline pass):
 *   - Free Survivors see seated Survivors in RED (0xE62828)
 *   - Doctor sees Wailing Scream victims in RED (0xE62828) for 2.0s
 * - Cached 4 Hz chase block auras (YELLOW 0xFFD43B) for Survivors:
 *   - Nearby non-locked WindowBlock masters and non-broken PalletBlock centers within 8.0 blocks
 */
public final class ClientAuraManager {
	public static final int COLOR_RED = 0xE62828;
	public static final int COLOR_YELLOW = 0xFFD43B;

	private static final Map<UUID, TimedReveal> TIMED_REVEALS = new HashMap<>();
	private static final List<ChaseBlockBox> CACHED_CHASE_BOXES = new ArrayList<>();
	private static final BlockPos.MutableBlockPos MUT_POS = new BlockPos.MutableBlockPos();
	private static final Set<BlockPos> SEEN_MASTERS = new HashSet<>();

	private static int scanCooldown = 0;
	private static int lastScanX = Integer.MIN_VALUE;
	private static int lastScanY = Integer.MIN_VALUE;
	private static int lastScanZ = Integer.MIN_VALUE;

	private ClientAuraManager() {
	}

	private static final class TimedReveal {
		int remainingTicks;
		final int rgbColor;

		TimedReveal(int remainingTicks, int rgbColor) {
			this.remainingTicks = Math.max(1, remainingTicks);
			this.rgbColor = rgbColor;
		}
	}

	public record ChaseBlockBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
	}

	public static void onAuraReveal(HospitalPayloads.AuraRevealPayload p) {
		TIMED_REVEALS.put(p.targetPlayerId(), new TimedReveal(p.durationTicks(), p.rgbColor()));
	}

	public static boolean hasEntityAura(UUID entityId) {
		if (entityId == null || HospitalModClient.getMatchState() != MatchState.ACTIVE) {
			return false;
		}
		if (TIMED_REVEALS.containsKey(entityId)) {
			return true;
		}
		if (HospitalModClient.getPlayerRole() == PlayerRole.SURVIVOR) {
			return ClientChairController.isOccupantAliveOnChair(entityId);
		}
		return false;
	}

	public static int getEntityAuraColor(UUID entityId, int fallback) {
		if (HospitalModClient.getMatchState() != MatchState.ACTIVE) {
			return fallback;
		}
		TimedReveal reveal = TIMED_REVEALS.get(entityId);
		if (reveal != null) {
			return reveal.rgbColor;
		}
		if (HospitalModClient.getPlayerRole() == PlayerRole.SURVIVOR && ClientChairController.isOccupantAliveOnChair(entityId)) {
			return COLOR_RED;
		}
		return fallback;
	}

	public static boolean shouldShowChairAuraToRole(PlayerRole role) {
		return role == PlayerRole.SURVIVOR || role == PlayerRole.DOCTOR;
	}

	public static boolean shouldShowExitAuraToRole(MatchState state, PlayerRole role) {
		return state == MatchState.ACTIVE && role == PlayerRole.DOCTOR;
	}

	public static List<ChaseBlockBox> getCachedChaseBoxes() {
		return CACHED_CHASE_BOXES;
	}

	public static void tick(Minecraft mc) {
		if (!TIMED_REVEALS.isEmpty()) {
			Iterator<Map.Entry<UUID, TimedReveal>> it = TIMED_REVEALS.entrySet().iterator();
			while (it.hasNext()) {
				TimedReveal r = it.next().getValue();
				r.remainingTicks--;
				if (r.remainingTicks <= 0) {
					it.remove();
				}
			}
		}

		if (mc.player == null || mc.level == null) {
			CACHED_CHASE_BOXES.clear();
			return;
		}

		if (HospitalModClient.getMatchState() != MatchState.ACTIVE
				|| HospitalModClient.getPlayerRole() != PlayerRole.SURVIVOR
				|| !ClientGameState.getDoctorConfig().enableSurvivorChaseAuras) {
			CACHED_CHASE_BOXES.clear();
			return;
		}

		int px = mc.player.blockPosition().getX();
		int py = mc.player.blockPosition().getY();
		int pz = mc.player.blockPosition().getZ();
		boolean moved = (px != lastScanX || py != lastScanY || pz != lastScanZ);

		if (scanCooldown > 0) {
			scanCooldown--;
			return;
		}
		scanCooldown = moved ? 5 : 12; // ~4 Hz while moving, ~1.7 Hz while standing still
		lastScanX = px;
		lastScanY = py;
		lastScanZ = pz;

		double radius = ClientGameState.getDoctorConfig().survivorChaseAuraRadiusBlocks;
		double radiusSq = radius * radius;
		int rInt = (int) Math.ceil(radius);

		CACHED_CHASE_BOXES.clear();
		SEEN_MASTERS.clear();

		for (int dy = -2; dy <= 2; dy++) {
			for (int dx = -rInt; dx <= rInt; dx++) {
				for (int dz = -rInt; dz <= rInt; dz++) {
					if (dx * dx + dz * dz > radiusSq + 1.5) {
						continue;
					}
					MUT_POS.set(px + dx, py + dy, pz + dz);
					BlockState st = mc.level.getBlockState(MUT_POS);
					if (st.isAir()) {
						continue;
					}
					if (st.getBlock() instanceof WindowBlock) {
						BlockPos master = WindowBlock.getMasterPos(MUT_POS, st).immutable();
						if (!SEEN_MASTERS.add(master)) {
							continue;
						}
						if (ClientVaultController.isLocked(master)) {
							continue;
						}
						Direction facing = st.getValue(WindowBlock.FACING);
						Direction along = facing.getClockWise();
						int x1 = Math.min(master.getX(), master.getX() + along.getStepX());
						int x2 = Math.max(master.getX(), master.getX() + along.getStepX()) + 1;
						int z1 = Math.min(master.getZ(), master.getZ() + along.getStepZ());
						int z2 = Math.max(master.getZ(), master.getZ() + along.getStepZ()) + 1;
						double cx = (x1 + x2) * 0.5;
						double cz = (z1 + z2) * 0.5;
						if (distSq(mc.player.getX(), mc.player.getZ(), cx, cz) <= radiusSq) {
							CACHED_CHASE_BOXES.add(new ChaseBlockBox(x1 + 0.04, master.getY() + 0.04, z1 + 0.04,
									x2 - 0.04, master.getY() + 1.05, z2 - 0.04));
						}
					} else if (st.getBlock() instanceof PalletBlock) {
						PalletState ps = st.getValue(PalletBlock.STATE);
						if (ps == PalletState.BROKEN) {
							continue;
						}
						BlockPos center = PalletBlock.getMasterPos(MUT_POS, st).immutable();
						if (!SEEN_MASTERS.add(center)) {
							continue;
						}
						if (distSq(mc.player.getX(), mc.player.getZ(), center.getX() + 0.5, center.getZ() + 0.5) > radiusSq) {
							continue;
						}
						Direction facing = st.getValue(PalletBlock.FACING);
						Direction along = facing.getClockWise();
						int minX = center.getX() - Math.abs(along.getStepX());
						int maxX = center.getX() + Math.abs(along.getStepX()) + 1;
						int minZ = center.getZ() - Math.abs(along.getStepZ());
						int maxZ = center.getZ() + Math.abs(along.getStepZ()) + 1;
						double topY = ps == PalletState.UPRIGHT ? 1.85 : 0.72;
						CACHED_CHASE_BOXES.add(new ChaseBlockBox(minX + 0.08, center.getY() + 0.04, minZ + 0.08,
								maxX - 0.08, center.getY() + topY, maxZ - 0.08));
					}
				}
			}
		}
	}

	private static double distSq(double x1, double z1, double x2, double z2) {
		double dx = x1 - x2;
		double dz = z1 - z2;
		return dx * dx + dz * dz;
	}

	public static void resetOnDisconnect() {
		TIMED_REVEALS.clear();
		CACHED_CHASE_BOXES.clear();
		SEEN_MASTERS.clear();
		scanCooldown = 0;
		lastScanX = Integer.MIN_VALUE;
	}
}
