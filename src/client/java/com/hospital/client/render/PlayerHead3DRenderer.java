package com.hospital.client.render;

import com.hospital.HospitalMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.UUID;

/**
 * Lightweight static isometric 3D Minecraft voxel head renderer for GuiGraphics.
 * Zero entity spawning, zero EntityRenderDispatcher overhead!
 * Renders real player skin (fallback survivor_default.png) with base cube + hat overlay
 * and classic directional shading at fixed angle (yaw=-28 deg, pitch=+16 deg).
 */
public final class PlayerHead3DRenderer {
	private static final ResourceLocation FALLBACK_SKIN = HospitalMod.id("textures/entity/survivor_default.png");

	// Precomputed isometric 2D projections for a unit cube [-1..1]^3 at yaw=-28°, pitch=+16°
	private static final float[] VX = new float[8];
	private static final float[] VY = new float[8];
	// Outer hat layer inflated by 1.12x
	private static final float[] HX = new float[8];
	private static final float[] HY = new float[8];

	static {
		double yaw = Math.toRadians(-28.0);
		double pitch = Math.toRadians(16.0);
		double cy = Math.cos(yaw), sy = Math.sin(yaw);
		double cp = Math.cos(pitch), sp = Math.sin(pitch);

		// Corners:
		// 0: (-1,+1,+1) front-top-left    1: (+1,+1,+1) front-top-right
		// 2: (+1,-1,+1) front-bot-right   3: (-1,-1,+1) front-bot-left
		// 4: (-1,+1,-1) back-top-left     5: (+1,+1,-1) back-top-right
		// 6: (+1,-1,-1) back-bot-right    7: (-1,-1,-1) back-bot-left
		int[][] corners = {
				{-1, 1, 1}, {1, 1, 1}, {1, -1, 1}, {-1, -1, 1},
				{-1, 1, -1}, {1, 1, -1}, {1, -1, -1}, {-1, -1, -1}
		};
		for (int i = 0; i < 8; i++) {
			double x = corners[i][0];
			double y = corners[i][1];
			double z = corners[i][2];
			// Rotate around Y (yaw)
			double rx = x * cy + z * sy;
			double rz = -x * sy + z * cy;
			// Rotate around X (pitch)
			double ry = y * cp - rz * sp;
			VX[i] = (float) rx;
			VY[i] = (float) -ry; // screen Y down
			HX[i] = VX[i] * 1.12f;
			HY[i] = VY[i] * 1.12f;
		}
	}

	private PlayerHead3DRenderer() {
	}

	public static ResourceLocation resolveSkin(Minecraft mc, UUID playerId) {
		if (mc != null && playerId != null && mc.getConnection() != null) {
			PlayerInfo info = mc.getConnection().getPlayerInfo(playerId);
			if (info != null && info.getSkin() != null && info.getSkin().texture() != null) {
				return info.getSkin().texture();
			}
		}
		return FALLBACK_SKIN;
	}

	/**
	 * Renders a static isometric 3D head centered in [x, y, x+size, y+size].
	 */
	public static void render(
			GuiGraphics graphics,
			UUID playerId,
			int x,
			int y,
			int size,
			float tintR,
			float tintG,
			float tintB,
			float alpha
	) {
		Minecraft mc = Minecraft.getInstance();
		ResourceLocation skin = resolveSkin(mc, playerId);

		// Flush queued GuiGraphics fills (card background, borders) BEFORE direct BufferUploader draw
		// so the 3D voxel head renders on top instead of being painted over!
		graphics.flush();

		float cx = x + size * 0.5f;
		float cy = y + size * 0.52f;
		float half = size * 0.34f;
		Matrix4f mat = graphics.pose().last().pose();

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableDepthTest();
		RenderSystem.disableCull();
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, skin);

		BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

		// Base head cube (64x64 UV space: front [8,8..16,16], right-side [16,8..24,16], top [8,0..16,8])
		// Top face: 4, 5, 1, 0 (brightest)
		emitFace(buf, mat, cx, cy, half, VX, VY, 4, 5, 1, 0,
				8 / 64f, 0 / 64f, 16 / 64f, 8 / 64f, tintR * 1.10f, tintG * 1.10f, tintB * 1.10f, alpha);
		// Right side face (+X): 1, 5, 6, 2 (shaded)
		emitFace(buf, mat, cx, cy, half, VX, VY, 1, 5, 6, 2,
				16 / 64f, 8 / 64f, 24 / 64f, 16 / 64f, tintR * 0.78f, tintG * 0.78f, tintB * 0.78f, alpha);
		// Front face (+Z): 0, 1, 2, 3 (base lighting)
		emitFace(buf, mat, cx, cy, half, VX, VY, 0, 1, 2, 3,
				8 / 64f, 8 / 64f, 16 / 64f, 16 / 64f, tintR, tintG, tintB, alpha);

		// Inflated Hat / Overlay layer (UV: front [40,8..48,16], right [48,8..56,16], top [40,0..48,8])
		emitFace(buf, mat, cx, cy, half, HX, HY, 4, 5, 1, 0,
				40 / 64f, 0 / 64f, 48 / 64f, 8 / 64f, tintR * 1.10f, tintG * 1.10f, tintB * 1.10f, alpha);
		emitFace(buf, mat, cx, cy, half, HX, HY, 1, 5, 6, 2,
				48 / 64f, 8 / 64f, 56 / 64f, 16 / 64f, tintR * 0.78f, tintG * 0.78f, tintB * 0.78f, alpha);
		emitFace(buf, mat, cx, cy, half, HX, HY, 0, 1, 2, 3,
				40 / 64f, 8 / 64f, 48 / 64f, 16 / 64f, tintR, tintG, tintB, alpha);

		MeshData mesh = buf.build();
		if (mesh != null) {
			BufferUploader.drawWithShader(mesh);
		}

		RenderSystem.enableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.disableBlend();
	}

	private static void emitFace(
			BufferBuilder buf, Matrix4f mat,
			float cx, float cy, float half,
			float[] px, float[] py,
			int i0, int i1, int i2, int i3,
			float u0, float v0, float u1, float v1,
			float r, float g, float b, float a
	) {
		float cr = Math.min(1.0f, Math.max(0.0f, r));
		float cg = Math.min(1.0f, Math.max(0.0f, g));
		float cb = Math.min(1.0f, Math.max(0.0f, b));
		buf.addVertex(mat, cx + px[i0] * half, cy + py[i0] * half, 0.0f).setUv(u0, v0).setColor(cr, cg, cb, a);
		buf.addVertex(mat, cx + px[i1] * half, cy + py[i1] * half, 0.0f).setUv(u1, v0).setColor(cr, cg, cb, a);
		buf.addVertex(mat, cx + px[i2] * half, cy + py[i2] * half, 0.0f).setUv(u1, v1).setColor(cr, cg, cb, a);
		buf.addVertex(mat, cx + px[i3] * half, cy + py[i3] * half, 0.0f).setUv(u0, v1).setColor(cr, cg, cb, a);
	}
}
