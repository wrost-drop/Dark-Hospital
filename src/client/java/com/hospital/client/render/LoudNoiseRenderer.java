package com.hospital.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Renders DbD-style expanding crimson-red noise circles visible through walls for the Doctor.
 * Zero GPU overhead when no alerts are active; precomputed trig table for zero allocations.
 */
public final class LoudNoiseRenderer {
	private static final int SEGMENTS = 24;
	private static final float[] COS = new float[SEGMENTS + 1];
	private static final float[] SIN = new float[SEGMENTS + 1];

	static {
		for (int i = 0; i <= SEGMENTS; i++) {
			double angle = (Math.PI * 2.0 * i) / SEGMENTS;
			COS[i] = (float) Math.cos(angle);
			SIN[i] = (float) Math.sin(angle);
		}
	}

	private static final List<NoiseAlert> ACTIVE_ALERTS = new ArrayList<>();

	private LoudNoiseRenderer() {
	}

	private static final class NoiseAlert {
		final double x;
		final double y;
		final double z;
		final int maxTicks;
		int remainingTicks;

		NoiseAlert(double x, double y, double z, int durationTicks) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.maxTicks = Math.max(1, durationTicks);
			this.remainingTicks = this.maxTicks;
		}
	}

	public static void addAlert(double x, double y, double z, int durationTicks) {
		ACTIVE_ALERTS.add(new NoiseAlert(x, y, z, durationTicks));
	}

	public static void clear() {
		ACTIVE_ALERTS.clear();
	}

	public static void tick() {
		if (ACTIVE_ALERTS.isEmpty()) {
			return;
		}
		Iterator<NoiseAlert> it = ACTIVE_ALERTS.iterator();
		while (it.hasNext()) {
			NoiseAlert alert = it.next();
			alert.remainingTicks--;
			if (alert.remainingTicks <= 0) {
				it.remove();
			}
		}
	}

	public static void render(WorldRenderContext context) {
		if (ACTIVE_ALERTS.isEmpty()) {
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
		RenderSystem.disableDepthTest();
		RenderSystem.depthMask(false);
		RenderSystem.setShader(GameRenderer::getPositionColorShader);

		for (NoiseAlert alert : ACTIVE_ALERTS) {
			float progress = 1.0f - (alert.remainingTicks / (float) alert.maxTicks);
			float fade = alert.remainingTicks < 12 ? (alert.remainingTicks / 12.0f) : 1.0f;

			poseStack.pushPose();
			poseStack.translate(alert.x - camPos.x, alert.y + 0.35 - camPos.y, alert.z - camPos.z);
			poseStack.mulPose(camera.rotation());
			Matrix4f mat = poseStack.last().pose();

			// Core pulsing red ring
			float coreRadius = 0.55f + 0.12f * (float) Math.sin(progress * Math.PI * 10.0);
			drawRing(mat, coreRadius, coreRadius + 0.13f, 1.0f, 0.16f, 0.12f, 0.92f * fade);

			// Two expanding shockwave rings
			float wave1 = (progress * 2.2f) % 1.0f;
			float r1 = 0.5f + wave1 * 1.45f;
			drawRing(mat, r1, r1 + 0.08f, 1.0f, 0.12f, 0.10f, (1.0f - wave1) * 0.85f * fade);

			float wave2 = ((progress * 2.2f) + 0.5f) % 1.0f;
			float r2 = 0.5f + wave2 * 1.45f;
			drawRing(mat, r2, r2 + 0.06f, 1.0f, 0.25f, 0.18f, (1.0f - wave2) * 0.65f * fade);

			poseStack.popPose();
		}

		RenderSystem.depthMask(true);
		RenderSystem.enableDepthTest();
		RenderSystem.disableBlend();
	}

	private static void drawRing(
			Matrix4f mat,
			float innerR,
			float outerR,
			float r, float g, float b, float a
	) {
		if (a <= 0.01f) {
			return;
		}
		Tesselator tess = Tesselator.getInstance();
		BufferBuilder buf = tess.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
		for (int i = 0; i <= SEGMENTS; i++) {
			float cx = COS[i];
			float cy = SIN[i];
			buf.addVertex(mat, cx * innerR, cy * innerR, 0.0f).setColor(r, g, b, a);
			buf.addVertex(mat, cx * outerR, cy * outerR, 0.0f).setColor(r, g, b, a);
		}
		com.mojang.blaze3d.vertex.MeshData mesh = buf.build();
		if (mesh != null) {
			BufferUploader.drawWithShader(mesh);
		}
	}
}
