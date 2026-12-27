package com.hospital.client.render;

import com.hospital.network.HospitalPayloads;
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
 * Expanding horizontal electric shockwave ring when Doctor auto-fires Wailing Scream.
 */
public final class ScreamWaveRenderer {
	private static final int SEGMENTS = 36;
	private static final float[] COS = new float[SEGMENTS + 1];
	private static final float[] SIN = new float[SEGMENTS + 1];
	private static final List<Pulse> ACTIVE = new ArrayList<>();

	static {
		for (int i = 0; i <= SEGMENTS; i++) {
			double a = (Math.PI * 2.0 * i) / SEGMENTS;
			COS[i] = (float) Math.cos(a);
			SIN[i] = (float) Math.sin(a);
		}
	}

	private ScreamWaveRenderer() {
	}

	private static final class Pulse {
		final double x, y, z;
		final float maxRadius;
		final int maxTicks;
		int remaining;

		Pulse(HospitalPayloads.ScreamWavePayload p) {
			this.x = p.originX();
			this.y = p.originY();
			this.z = p.originZ();
			this.maxRadius = p.maxRadius();
			this.maxTicks = Math.max(1, p.durationTicks());
			this.remaining = this.maxTicks;
		}
	}

	public static void addPulse(HospitalPayloads.ScreamWavePayload payload) {
		ACTIVE.add(new Pulse(payload));
	}

	public static void clear() {
		ACTIVE.clear();
	}

	public static void tick() {
		if (ACTIVE.isEmpty()) {
			return;
		}
		Iterator<Pulse> it = ACTIVE.iterator();
		while (it.hasNext()) {
			Pulse p = it.next();
			p.remaining--;
			if (p.remaining <= 0) {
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
		RenderSystem.disableDepthTest();
		RenderSystem.disableCull();
		RenderSystem.depthMask(false);
		RenderSystem.setShader(GameRenderer::getPositionColorShader);

		Tesselator tess = Tesselator.getInstance();
		for (Pulse p : ACTIVE) {
			float progress = 1.0f - (p.remaining / (float) p.maxTicks);
			float rOuter = Math.max(0.5f, progress * p.maxRadius);
			float rInner = Math.max(0.0f, rOuter - 0.85f);
			float alpha = (1.0f - progress) * 0.72f;
			float cx = (float) (p.x - camPos.x);
			float cy = (float) (p.y - camPos.y);
			float cz = (float) (p.z - camPos.z);

			BufferBuilder buf = tess.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
			for (int i = 0; i <= SEGMENTS; i++) {
				float c = COS[i];
				float s = SIN[i];
				buf.addVertex(mat, cx + c * rInner, cy, cz + s * rInner).setColor(0.85f, 0.22f, 0.35f, 0.0f);
				buf.addVertex(mat, cx + c * rOuter, cy, cz + s * rOuter).setColor(0.95f, 0.35f, 0.85f, alpha);
			}
			com.mojang.blaze3d.vertex.MeshData mesh = buf.build();
			if (mesh != null) {
				BufferUploader.drawWithShader(mesh);
			}
		}

		RenderSystem.depthMask(true);
		RenderSystem.enableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.disableBlend();
	}
}
