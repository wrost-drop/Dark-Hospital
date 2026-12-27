package com.hospital.client.render;

import com.hospital.client.HospitalModClient;
import com.hospital.client.state.ClientGameState;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Optimized, bright DbD-style horizontal Red Stain triangle in front of the Doctor.
 * - Zero pitch tilt (yaw-only horizontal plane at feetY + 0.03)
 * - Apex offset 0.25 blocks forward from Doctor's center
 * - Default 2.0b length x 1.5b far-end width (uniform bright crimson)
 * - Depth-tested AND clipped via zero-alloc 9-ray 2D grid DDA against FULL solid opaque blocks ONLY
 *   (isSolidRender), passing cleanly through windows, bars, pallets, doors, and furniture.
 */
public final class RedStainRenderer {
	public static final int RAY_COUNT = 9;
	public static final double APEX_FORWARD_OFFSET = 0.25;
	private static final double MAX_RENDER_DIST_SQ = 36.0 * 36.0;

	private static final float[] ANGLES = new float[RAY_COUNT];
	private static final float[] MAX_LENS = new float[RAY_COUNT];
	private static final float[] HIT_X = new float[RAY_COUNT];
	private static final float[] HIT_Z = new float[RAY_COUNT];
	private static final BlockPos.MutableBlockPos MUT_POS = new BlockPos.MutableBlockPos();

	@FunctionalInterface
	public interface SolidBlockPredicate {
		boolean isFullSolid(int x, int y, int z);
	}

	private RedStainRenderer() {
	}

	/**
	 * Pure headless math: computes evenly spaced ray angles across [-halfAngle, +halfAngle]
	 * with max lengths projected onto a flat far edge at distance `length` and width `width`.
	 */
	public static void computeRayAngles(
			int rayCount,
			double length,
			double width,
			float[] outAngles,
			float[] outMaxLengths
	) {
		double safeLen = Math.max(0.1, length);
		double safeWidth = Math.max(0.1, width);
		double halfAngle = Math.atan((safeWidth * 0.5) / safeLen);
		if (rayCount <= 1) {
			outAngles[0] = 0.0f;
			outMaxLengths[0] = (float) safeLen;
			return;
		}
		for (int i = 0; i < rayCount; i++) {
			double t = i / (double) (rayCount - 1);
			double ang = -halfAngle + t * (2.0 * halfAngle);
			outAngles[i] = (float) ang;
			outMaxLengths[i] = (float) (safeLen / Math.cos(ang));
		}
	}

	/**
	 * Zero-allocation 2D Amanatides-Woo grid DDA.
	 * Returns clipped ray length in [0, maxLen], stopping ONLY at cells where isFullSolid is true.
	 */
	public static float clipRay2D(
			double originX,
			double originZ,
			double dirX,
			double dirZ,
			double maxLen,
			int footBlockY,
			SolidBlockPredicate isFullSolid
	) {
		if (maxLen <= 0.0) {
			return 0.0f;
		}
		int bx = (int) Math.floor(originX);
		int bz = (int) Math.floor(originZ);
		if (isFullSolid.isFullSolid(bx, footBlockY, bz)) {
			return 0.0f;
		}

		int stepX = dirX > 1e-9 ? 1 : (dirX < -1e-9 ? -1 : 0);
		int stepZ = dirZ > 1e-9 ? 1 : (dirZ < -1e-9 ? -1 : 0);

		double tDeltaX = stepX == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dirX);
		double tDeltaZ = stepZ == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dirZ);

		double tMaxX = stepX > 0 ? ((bx + 1.0 - originX) / dirX)
				: (stepX < 0 ? ((bx - originX) / dirX) : Double.POSITIVE_INFINITY);
		double tMaxZ = stepZ > 0 ? ((bz + 1.0 - originZ) / dirZ)
				: (stepZ < 0 ? ((bz - originZ) / dirZ) : Double.POSITIVE_INFINITY);

		double t = 0.0;
		for (int guard = 0; guard < 16; guard++) {
			if (tMaxX < tMaxZ) {
				t = tMaxX;
				tMaxX += tDeltaX;
				bx += stepX;
			} else {
				t = tMaxZ;
				tMaxZ += tDeltaZ;
				bz += stepZ;
			}
			if (t >= maxLen) {
				return (float) maxLen;
			}
			if (isFullSolid.isFullSolid(bx, footBlockY, bz)) {
				return (float) Math.max(0.0, t - 0.01);
			}
		}
		return (float) maxLen;
	}

	public static void render(WorldRenderContext context) {
		if (HospitalModClient.getMatchState() != MatchState.ACTIVE) {
			return;
		}
		HospitalConfig cfg = ClientGameState.getDoctorConfig();
		if (!cfg.redStainEnabled) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		PoseStack poseStack = context.matrixStack();
		Camera camera = context.camera();
		if (mc.level == null || poseStack == null || camera == null) {
			return;
		}

		Vec3 camPos = camera.getPosition();
		float pt = context.tickCounter().getGameTimeDeltaPartialTick(false);
		computeRayAngles(RAY_COUNT, cfg.redStainLengthBlocks, cfg.redStainWidthBlocks, ANGLES, MAX_LENS);

		BufferBuilder buf = null;
		Matrix4f mat = poseStack.last().pose();
		float alpha = (float) Math.max(0.10, Math.min(1.0, cfg.redStainOpacity));
		var level = mc.level;
		SolidBlockPredicate solidCheck = (x, y, z) -> {
			MUT_POS.set(x, y, z);
			return level.getBlockState(MUT_POS).isSolidRender(level, MUT_POS);
		};

		for (AbstractClientPlayer p : level.players()) {
			ClientGameState.PlayerHudSnapshot snap = ClientGameState.getRosterEntry(p.getUUID());
			boolean isDoctor = (snap != null && snap.role() == PlayerRole.DOCTOR)
					|| (p == mc.player && HospitalModClient.getPlayerRole() == PlayerRole.DOCTOR);
			if (!isDoctor) {
				continue;
			}
			if (p == mc.player && !cfg.redStainVisibleToDoctor) {
				continue;
			}
			if (p.isSpectator() || p.isInvisible() || ClientGameState.isPlayerInVent(p.getUUID())) {
				continue;
			}

			double px = Mth.lerp(pt, p.xOld, p.getX());
			double py = Mth.lerp(pt, p.yOld, p.getY());
			double pz = Mth.lerp(pt, p.zOld, p.getZ());

			double cdx = px - camPos.x;
			double cdy = py - camPos.y;
			double cdz = pz - camPos.z;
			if (cdx * cdx + cdy * cdy + cdz * cdz > MAX_RENDER_DIST_SQ) {
				continue;
			}

			// Strictly horizontal yaw-only forward direction (zero pitch tilt!)
			double yawRad = Math.toRadians(Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot));
			double fwdX = -Math.sin(yawRad);
			double fwdZ = Math.cos(yawRad);

			double apexX = px + fwdX * APEX_FORWARD_OFFSET;
			double apexZ = pz + fwdZ * APEX_FORWARD_OFFSET;
			int footBlockY = Mth.floor(py + 0.35);

			for (int i = 0; i < RAY_COUNT; i++) {
				double ang = yawRad + ANGLES[i];
				double dx = -Math.sin(ang);
				double dz = Math.cos(ang);
				float hitDist = clipRay2D(apexX, apexZ, dx, dz, MAX_LENS[i], footBlockY, solidCheck);
				HIT_X[i] = (float) (apexX + dx * hitDist - camPos.x);
				HIT_Z[i] = (float) (apexZ + dz * hitDist - camPos.z);
			}

			if (buf == null) {
				RenderSystem.enableDepthTest();
				RenderSystem.enableBlend();
				RenderSystem.defaultBlendFunc();
				RenderSystem.disableCull();
				RenderSystem.depthMask(false);
				RenderSystem.setShader(GameRenderer::getPositionColorShader);
				buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
			}

			float ax = (float) (apexX - camPos.x);
			float ay = (float) (py + 0.035 - camPos.y);
			float az = (float) (apexZ - camPos.z);

			// Always bright uniform crimson across the entire clipped triangle fan
			for (int i = 0; i < RAY_COUNT - 1; i++) {
				buf.addVertex(mat, ax, ay, az).setColor(1.0f, 0.05f, 0.05f, alpha);
				buf.addVertex(mat, HIT_X[i], ay, HIT_Z[i]).setColor(1.0f, 0.05f, 0.05f, alpha);
				buf.addVertex(mat, HIT_X[i + 1], ay, HIT_Z[i + 1]).setColor(1.0f, 0.05f, 0.05f, alpha);
			}
		}

		if (buf != null) {
			MeshData mesh = buf.build();
			if (mesh != null) {
				BufferUploader.drawWithShader(mesh);
			}
			RenderSystem.depthMask(true);
			RenderSystem.enableCull();
			RenderSystem.disableBlend();
		}
	}
}
