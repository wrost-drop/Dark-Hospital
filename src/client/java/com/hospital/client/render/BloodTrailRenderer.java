package com.hospital.client.render;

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
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Zero-allocation ring-buffer renderer for flat floor blood decals (max 128, 5.0s fade).
 * Visible to ALL players (Survivors, Doctor, Spectators).
 */
public final class BloodTrailRenderer {
	private static final int MAX_DECALS = 128;

	private static final double[] X = new double[MAX_DECALS];
	private static final double[] Y = new double[MAX_DECALS];
	private static final double[] Z = new double[MAX_DECALS];
	private static final int[] REMAINING = new int[MAX_DECALS];
	private static final int[] MAX_TICKS = new int[MAX_DECALS];
	private static final float[] SIZE = new float[MAX_DECALS];
	private static int writeIndex = 0;
	private static int activeCount = 0;

	private BloodTrailRenderer() {
	}

	public static void addDecal(double x, double y, double z, int durationTicks, byte variant) {
		int idx = writeIndex;
		writeIndex = (writeIndex + 1) % MAX_DECALS;
		if (REMAINING[idx] <= 0) {
			activeCount++;
		}
		X[idx] = x;
		Y[idx] = y + 0.02;
		Z[idx] = z;
		MAX_TICKS[idx] = Math.max(1, durationTicks);
		REMAINING[idx] = MAX_TICKS[idx];
		SIZE[idx] = 0.16f + (variant & 3) * 0.055f;
	}

	public static void clear() {
		for (int i = 0; i < MAX_DECALS; i++) {
			REMAINING[i] = 0;
		}
		activeCount = 0;
	}

	public static void tick() {
		if (activeCount <= 0) {
			return;
		}
		int count = 0;
		for (int i = 0; i < MAX_DECALS; i++) {
			if (REMAINING[i] > 0) {
				REMAINING[i]--;
				if (REMAINING[i] > 0) {
					count++;
				}
			}
		}
		activeCount = count;
	}

	public static void render(WorldRenderContext context) {
		if (activeCount <= 0) {
			return;
		}
		PoseStack poseStack = context.matrixStack();
		Camera camera = context.camera();
		if (poseStack == null || camera == null) {
			return;
		}
		Vec3 camPos = camera.getPosition();

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableCull();
		RenderSystem.depthMask(false);
		RenderSystem.setShader(GameRenderer::getPositionColorShader);

		Matrix4f mat = poseStack.last().pose();
		Tesselator tess = Tesselator.getInstance();
		BufferBuilder buf = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

		for (int i = 0; i < MAX_DECALS; i++) {
			int rem = REMAINING[i];
			if (rem <= 0) {
				continue;
			}
			float frac = rem / (float) MAX_TICKS[i];
			float alpha = frac < 0.30f ? (frac / 0.30f) * 0.85f : 0.85f;
			float dx = (float) (X[i] - camPos.x);
			float dy = (float) (Y[i] - camPos.y);
			float dz = (float) (Z[i] - camPos.z);
			float r = SIZE[i];

			buf.addVertex(mat, dx - r, dy, dz - r).setColor(0.42f, 0.03f, 0.03f, alpha);
			buf.addVertex(mat, dx + r, dy, dz - r).setColor(0.32f, 0.02f, 0.02f, alpha);
			buf.addVertex(mat, dx + r, dy, dz + r).setColor(0.45f, 0.03f, 0.03f, alpha);
			buf.addVertex(mat, dx - r, dy, dz + r).setColor(0.30f, 0.02f, 0.02f, alpha);
		}

		MeshData mesh = buf.build();
		if (mesh != null) {
			BufferUploader.drawWithShader(mesh);
		}

		RenderSystem.depthMask(true);
		RenderSystem.enableCull();
		RenderSystem.disableBlend();
	}
}
