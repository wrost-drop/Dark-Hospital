package com.hospital.client.render;

import com.hospital.HospitalMod;
import com.hospital.doctor.ScratchMarkManager;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Zero-allocation 256-slot primitive ring-buffer renderer for DbD scratch marks
 * on BOTH floors and adjacent vertical wall faces.
 */
public final class ScratchMarkRenderer {
	private static final ResourceLocation SCRATCH_TEX = HospitalMod.id("textures/misc/scratch_marks.png");
	private static final int MAX_MARKS = 256;

	private static final double[] X = new double[MAX_MARKS];
	private static final double[] Y = new double[MAX_MARKS];
	private static final double[] Z = new double[MAX_MARKS];
	private static final float[] COS = new float[MAX_MARKS];
	private static final float[] SIN = new float[MAX_MARKS];
	private static final int[] REMAINING = new int[MAX_MARKS];
	private static final int[] MAX_TICKS = new int[MAX_MARKS];
	private static final byte[] VARIANT = new byte[MAX_MARKS];
	private static final byte[] FACE = new byte[MAX_MARKS];

	private static int writeIndex = 0;
	private static int activeCount = 0;

	private ScratchMarkRenderer() {
	}

	public static void addMark(double x, double y, double z, float yawRad, int durationTicks, byte variant, byte face) {
		int idx = writeIndex;
		writeIndex = (writeIndex + 1) % MAX_MARKS;
		if (REMAINING[idx] <= 0) {
			activeCount++;
		}
		X[idx] = x;
		Y[idx] = face == ScratchMarkManager.FACE_FLOOR_UP ? y + 0.025 : y;
		Z[idx] = z;
		COS[idx] = (float) Math.cos(yawRad);
		SIN[idx] = (float) Math.sin(yawRad);
		MAX_TICKS[idx] = Math.max(1, durationTicks);
		REMAINING[idx] = MAX_TICKS[idx];
		VARIANT[idx] = (byte) (variant & 3);
		FACE[idx] = face;
	}

	public static void clear() {
		for (int i = 0; i < MAX_MARKS; i++) {
			REMAINING[i] = 0;
		}
		activeCount = 0;
	}

	public static void tick() {
		if (activeCount <= 0) {
			return;
		}
		int count = 0;
		for (int i = 0; i < MAX_MARKS; i++) {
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
		Matrix4f mat = poseStack.last().pose();

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableCull();
		RenderSystem.depthMask(false);
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, SCRATCH_TEX);

		BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		float half = 0.56f;

		for (int i = 0; i < MAX_MARKS; i++) {
			int rem = REMAINING[i];
			if (rem <= 0) {
				continue;
			}
			float frac = rem / (float) MAX_TICKS[i];
			float alpha = frac < 0.40f ? (frac / 0.40f) * 0.96f : 0.96f;
			float dx = (float) (X[i] - camPos.x);
			float dy = (float) (Y[i] - camPos.y);
			float dz = (float) (Z[i] - camPos.z);

			int v = VARIANT[i];
			float u0 = (v & 1) * 0.5f;
			float v0 = ((v >> 1) & 1) * 0.5f;
			float u1 = u0 + 0.5f;
			float v1 = v0 + 0.5f;

			byte face = FACE[i];
			if (face == ScratchMarkManager.FACE_WALL_NORTH || face == ScratchMarkManager.FACE_WALL_SOUTH) {
				buf.addVertex(mat, dx - half, dy - half, dz).setUv(u0, v1).setColor(1.0f, 1.0f, 1.0f, alpha);
				buf.addVertex(mat, dx + half, dy - half, dz).setUv(u1, v1).setColor(1.0f, 1.0f, 1.0f, alpha);
				buf.addVertex(mat, dx + half, dy + half, dz).setUv(u1, v0).setColor(1.0f, 1.0f, 1.0f, alpha);
				buf.addVertex(mat, dx - half, dy + half, dz).setUv(u0, v0).setColor(1.0f, 1.0f, 1.0f, alpha);
			} else if (face == ScratchMarkManager.FACE_WALL_WEST || face == ScratchMarkManager.FACE_WALL_EAST) {
				buf.addVertex(mat, dx, dy - half, dz - half).setUv(u0, v1).setColor(1.0f, 1.0f, 1.0f, alpha);
				buf.addVertex(mat, dx, dy - half, dz + half).setUv(u1, v1).setColor(1.0f, 1.0f, 1.0f, alpha);
				buf.addVertex(mat, dx, dy + half, dz + half).setUv(u1, v0).setColor(1.0f, 1.0f, 1.0f, alpha);
				buf.addVertex(mat, dx, dy + half, dz - half).setUv(u0, v0).setColor(1.0f, 1.0f, 1.0f, alpha);
			} else {
				float c = COS[i] * half;
				float s = SIN[i] * half;
				buf.addVertex(mat, dx - c + s, dy, dz - s - c).setUv(u0, v0).setColor(1.0f, 1.0f, 1.0f, alpha);
				buf.addVertex(mat, dx + c + s, dy, dz + s - c).setUv(u1, v0).setColor(1.0f, 1.0f, 1.0f, alpha);
				buf.addVertex(mat, dx + c - s, dy, dz + s + c).setUv(u1, v1).setColor(1.0f, 1.0f, 1.0f, alpha);
				buf.addVertex(mat, dx - c - s, dy, dz - s + c).setUv(u0, v1).setColor(1.0f, 1.0f, 1.0f, alpha);
			}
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
