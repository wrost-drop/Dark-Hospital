package com.hospital.client.render;

import com.hospital.network.HospitalPayloads;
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

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Renders Doctor's instant floor-hugging electric Discharge corridor (effectiveRange x width)
 * with glowing cyan ground strip and 3 jagged lightning arcs fading over ~12 ticks.
 */
public final class DischargeWaveRenderer {
	private static final List<Wave> ACTIVE = new ArrayList<>();

	private DischargeWaveRenderer() {
	}

	private static final class Wave {
		final double ox, oy, oz;
		final float fx, fz, rx, rz;
		final float range, halfW;
		final int maxTicks;
		int remaining;

		Wave(HospitalPayloads.DischargeWavePayload p) {
			this.ox = p.originX();
			this.oy = p.originY() + 0.08;
			this.oz = p.originZ();
			this.fx = p.dirX();
			this.fz = p.dirZ();
			this.rx = -this.fz;
			this.rz = this.fx;
			this.range = p.effectiveRange();
			this.halfW = p.width() * 0.5f;
			this.maxTicks = Math.max(1, p.durationTicks());
			this.remaining = this.maxTicks;
		}
	}

	public static void addWave(HospitalPayloads.DischargeWavePayload payload) {
		ACTIVE.add(new Wave(payload));
	}

	public static void clear() {
		ACTIVE.clear();
	}

	public static void tick() {
		if (ACTIVE.isEmpty()) {
			return;
		}
		Iterator<Wave> it = ACTIVE.iterator();
		while (it.hasNext()) {
			Wave w = it.next();
			w.remaining--;
			if (w.remaining <= 0) {
				it.remove();
			}
		}
	}

	public static void render(WorldRenderContext context) {
		if (ACTIVE.isEmpty()) {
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
		RenderSystem.setShader(GameRenderer::getPositionColorShader);

		Tesselator tess = Tesselator.getInstance();
		BufferBuilder quads = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

		for (Wave w : ACTIVE) {
			float fade = w.remaining / (float) w.maxTicks;
			float x0 = (float) (w.ox - camPos.x);
			float y0 = (float) (w.oy - camPos.y);
			float z0 = (float) (w.oz - camPos.z);

			float bx0 = x0 - w.rx * w.halfW;
			float bz0 = z0 - w.rz * w.halfW;
			float bx1 = x0 + w.rx * w.halfW;
			float bz1 = z0 + w.rz * w.halfW;
			float ex0 = bx0 + w.fx * w.range;
			float ez0 = bz0 + w.fz * w.range;
			float ex1 = bx1 + w.fx * w.range;
			float ez1 = bz1 + w.fz * w.range;

			quads.addVertex(mat, bx0, y0, bz0).setColor(0.25f, 0.85f, 1.0f, fade * 0.55f);
			quads.addVertex(mat, bx1, y0, bz1).setColor(0.25f, 0.85f, 1.0f, fade * 0.55f);
			quads.addVertex(mat, ex1, y0, ez1).setColor(0.75f, 0.96f, 1.0f, fade * 0.35f);
			quads.addVertex(mat, ex0, y0, ez0).setColor(0.75f, 0.96f, 1.0f, fade * 0.35f);
		}
		MeshData quadMesh = quads.build();
		if (quadMesh != null) {
			BufferUploader.drawWithShader(quadMesh);
		}

		// Jagged lightning arcs
		BufferBuilder lines = tess.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
		int segs = 10;
		for (Wave w : ACTIVE) {
			float fade = w.remaining / (float) w.maxTicks;
			for (int bolt = -1; bolt <= 1; bolt++) {
				float baseOff = bolt * (w.halfW * 0.55f);
				float prevX = (float) (w.ox - camPos.x + w.rx * baseOff);
				float prevY = (float) (w.oy + 0.14 - camPos.y);
				float prevZ = (float) (w.oz - camPos.z + w.rz * baseOff);
				for (int s = 1; s <= segs; s++) {
					float t = s / (float) segs;
					float jitter = (s == segs) ? 0.0f : (float) Math.sin((s * 3.7 + w.remaining * 1.9 + bolt * 2.1)) * 0.24f;
					float nx = (float) (w.ox - camPos.x + w.fx * (w.range * t) + w.rx * (baseOff + jitter));
					float ny = (float) (w.oy + 0.14 + Math.abs(jitter) * 0.35 - camPos.y);
					float nz = (float) (w.oz - camPos.z + w.fz * (w.range * t) + w.rz * (baseOff + jitter));
					lines.addVertex(mat, prevX, prevY, prevZ).setColor(0.85f, 0.98f, 1.0f, fade * 0.95f);
					lines.addVertex(mat, nx, ny, nz).setColor(0.30f, 0.85f, 1.0f, fade * 0.90f);
					prevX = nx;
					prevY = ny;
					prevZ = nz;
				}
			}
		}
		MeshData lineMesh = lines.build();
		if (lineMesh != null) {
			BufferUploader.drawWithShader(lineMesh);
		}

		RenderSystem.depthMask(true);
		RenderSystem.enableCull();
		RenderSystem.disableBlend();
	}
}
