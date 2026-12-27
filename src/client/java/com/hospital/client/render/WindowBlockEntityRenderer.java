package com.hospital.client.render;

import com.hospital.HospitalMod;
import com.hospital.block.WindowBlock;
import com.hospital.block.WindowBlockEntity;
import com.hospital.client.window.ClientVaultController;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;

/**
 * Renders the 2-block-wide, 1-block-tall, 0.5-block-thick vault window sill
 * using the cached mimicked block sprite, draped tattered yellow cloth across the center seam,
 * and dark Entity lock spikes strictly for the locked local player.
 */
public class WindowBlockEntityRenderer implements BlockEntityRenderer<WindowBlockEntity> {
	private static final ResourceLocation DEFAULT_WALL_TEX = HospitalMod.id("block/window_default_wall");
	private static final ResourceLocation CLOTH_TEX = HospitalMod.id("block/window_cloth");

	// Slightly narrower sleek cloth drape across the center of the 2-block window
	private static final float CLOTH_X0 = 0.58f;
	private static final float CLOTH_X1 = 1.42f;
	private static final float CLOTH_Y_BOT = 0.30f;
	private static final float CLOTH_Y_TOP = 1.012f;
	private static final float CLOTH_Z_FRONT = 0.232f;
	private static final float[] SPIKE_XS = {0.20f, 0.55f, 0.90f, 1.15f, 1.50f, 1.82f};

	private TextureAtlasSprite cachedDefaultWall = null;
	private TextureAtlasSprite cachedCloth = null;

	public WindowBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public int getViewDistance() {
		return 40;
	}

	@Override
	public boolean shouldRenderOffScreen(WindowBlockEntity blockEntity) {
		return false;
	}

	private void ensureStaticSprites() {
		if (this.cachedDefaultWall != null && this.cachedCloth != null) {
			return;
		}
		var atlas = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS);
		this.cachedDefaultWall = atlas.apply(DEFAULT_WALL_TEX);
		this.cachedCloth = atlas.apply(CLOTH_TEX);
	}

	private TextureAtlasSprite getSillSprite(WindowBlockEntity be) {
		BlockState mimic = be.getMimicState();
		if (be.mimicCacheInitialized && be.cachedForMimicState == mimic && be.cachedSillSprite instanceof TextureAtlasSprite s) {
			return s;
		}
		ensureStaticSprites();
		TextureAtlasSprite resolved = this.cachedDefaultWall;
		if (mimic != null) {
			try {
				TextureAtlasSprite mimicSprite = Minecraft.getInstance().getBlockRenderer().getBlockModel(mimic).getParticleIcon();
				if (mimicSprite != null) {
					resolved = mimicSprite;
				}
			} catch (Exception ignored) {
				resolved = this.cachedDefaultWall;
			}
		}
		be.cachedSillSprite = resolved;
		be.cachedForMimicState = mimic;
		be.mimicCacheInitialized = true;
		return resolved;
	}

	@Override
	public void render(
			WindowBlockEntity be,
			float partialTick,
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int packedLight,
			int packedOverlay
	) {
		ensureStaticSprites();
		Direction facing = be.getBlockState().getValue(WindowBlock.FACING);
		TextureAtlasSprite sillSprite = getSillSprite(be);

		poseStack.pushPose();
		// Align local frame so X runs [0..2] from LEFT to RIGHT, Y is [0..1] sill height,
		// and Z is [0.25..0.75] (exact 0.5-block thin wall!)
		poseStack.translate(0.5, 0.0, 0.5);
		switch (facing) {
			case NORTH -> {
				poseStack.mulPose(Axis.YP.rotationDegrees(0.0f));
			}
			case EAST -> {
				poseStack.mulPose(Axis.YP.rotationDegrees(270.0f));
			}
			case SOUTH -> {
				poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
			}
			case WEST -> {
				poseStack.mulPose(Axis.YP.rotationDegrees(90.0f));
			}
			default -> {}
		}
		poseStack.translate(-0.5, 0.0, -0.5);

		Matrix4f mat = poseStack.last().pose();
		VertexConsumer solid = bufferSource.getBuffer(RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS));

		// Draw LEFT half sill [0..1] and RIGHT half sill [1..2] with exact 0.5-block depth [0.25..0.75]
		drawBox(solid, mat, 0.0f, 0.0f, 0.25f, 1.0f, 1.0f, 0.75f, sillSprite, packedLight, packedOverlay, true, false);
		drawBox(solid, mat, 1.0f, 0.0f, 0.25f, 2.0f, 1.0f, 0.75f, sillSprite, packedLight, packedOverlay, false, true);

		// Draw draped tattered yellow DbD cloth across the seam
		VertexConsumer cloth = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
		drawClothDrape(cloth, mat, this.cachedCloth, packedLight, packedOverlay);

		// Per-player Entity lock bars rendered ONLY for this player if locked
		if (ClientVaultController.isLocked(be.getBlockPos())) {
			VertexConsumer lines = bufferSource.getBuffer(RenderType.lines());
			drawEntityLockBars(lines, poseStack, be.getLevel() != null ? be.getLevel().getGameTime() + partialTick : 0.0f);
		}

		poseStack.popPose();
	}

	private static void drawBox(
			VertexConsumer vc,
			Matrix4f m,
			float x0, float y0, float z0,
			float x1, float y1, float z1,
			TextureAtlasSprite s,
			int light,
			int overlay,
			boolean drawWest,
			boolean drawEast
	) {
		float u0 = s.getU0();
		float u1 = s.getU1();
		float v0 = s.getV0();
		float v1 = s.getV1();
		float uHalf0 = s.getU(0.25f);
		float uHalf1 = s.getU(0.75f);
		float vHalf0 = s.getV(0.25f);
		float vHalf1 = s.getV(0.75f);

		// North (-Z)
		quad(vc, m, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u0, v1, u1, v0, 0, 0, -1, 0.90f, light, overlay);
		// South (+Z)
		quad(vc, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u0, v1, u1, v0, 0, 0, 1, 0.90f, light, overlay);
		// Top (+Y)
		quad(vc, m, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, u0, vHalf1, u1, vHalf0, 0, 1, 0, 1.0f, light, overlay);
		// Bottom (-Y)
		quad(vc, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, u0, vHalf0, u1, vHalf1, 0, -1, 0, 0.65f, light, overlay);
		if (drawWest) {
			quad(vc, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, uHalf0, v1, uHalf1, v0, -1, 0, 0, 0.80f, light, overlay);
		}
		if (drawEast) {
			quad(vc, m, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, uHalf0, v1, uHalf1, v0, 1, 0, 0, 0.80f, light, overlay);
		}
	}

	private static void drawClothDrape(
			VertexConsumer vc,
			Matrix4f m,
			TextureAtlasSprite s,
			int light,
			int overlay
	) {
		float u0 = s.getU0();
		float u1 = s.getU1();
		float v0 = s.getV0();
		float vTop1 = s.getV(0.45f);
		float v1 = s.getV1();

		// Top flat bridge across the 0.5-block sill
		quad(vc, m, CLOTH_X0, CLOTH_Y_TOP, 0.768f, CLOTH_X1, CLOTH_Y_TOP, 0.768f,
				CLOTH_X1, CLOTH_Y_TOP, CLOTH_Z_FRONT, CLOTH_X0, CLOTH_Y_TOP, CLOTH_Z_FRONT,
				u0, vTop1, u1, v0, 0, 1, 0, 1.0f, light, overlay);
		// Front hanging flap (-Z)
		quad(vc, m, CLOTH_X1, CLOTH_Y_BOT, CLOTH_Z_FRONT, CLOTH_X0, CLOTH_Y_BOT, CLOTH_Z_FRONT,
				CLOTH_X0, CLOTH_Y_TOP, CLOTH_Z_FRONT, CLOTH_X1, CLOTH_Y_TOP, CLOTH_Z_FRONT,
				u0, v1, u1, v0, 0, 0, -1, 0.92f, light, overlay);
		// Back hanging flap (+Z)
		quad(vc, m, CLOTH_X0, CLOTH_Y_BOT, 0.768f, CLOTH_X1, CLOTH_Y_BOT, 0.768f,
				CLOTH_X1, CLOTH_Y_TOP, 0.768f, CLOTH_X0, CLOTH_Y_TOP, 0.768f,
				u0, v1, u1, v0, 0, 0, 1, 0.92f, light, overlay);
	}

	private static void drawEntityLockBars(VertexConsumer vc, PoseStack poseStack, float time) {
		PoseStack.Pose pose = poseStack.last();
		float pulse = 0.72f + 0.25f * (float) Math.sin(time * 0.25f);
		float r = 0.08f + 0.55f * pulse;
		float g = 0.02f;
		float b = 0.04f;
		float z = 0.50f;

		// Vertical dark-crimson Entity spikes spanning the 2-block opening above the sill
		for (int i = 0; i < SPIKE_XS.length; i++) {
			float x = SPIKE_XS[i];
			float skew = (i % 2 == 0 ? 0.08f : -0.08f);
			line(vc, pose, x, 1.0f, z, x + skew, 2.0f, z, r, g, b, 0.95f);
			line(vc, pose, x + skew, 2.0f, z, x - skew * 0.6f, 2.95f, z, r * 0.4f, 0.0f, 0.02f, 0.95f);
		}
		// Diagonal crossed Entity claws
		line(vc, pose, 0.05f, 1.15f, z - 0.05f, 1.95f, 2.75f, z + 0.05f, r, g, b, 0.90f);
		line(vc, pose, 1.95f, 1.15f, z + 0.05f, 0.05f, 2.75f, z - 0.05f, r, g, b, 0.90f);
		line(vc, pose, 0.05f, 1.95f, z, 1.95f, 1.95f, z, 0.12f, 0.01f, 0.02f, 0.95f);
	}

	private static void line(
			VertexConsumer vc,
			PoseStack.Pose pose,
			float x0, float y0, float z0,
			float x1, float y1, float z1,
			float r, float g, float b, float a
	) {
		float nx = x1 - x0;
		float ny = y1 - y0;
		float nz = z1 - z0;
		float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (len > 1e-5f) {
			nx /= len;
			ny /= len;
			nz /= len;
		}
		vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setNormal(pose, nx, ny, nz);
		vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setNormal(pose, nx, ny, nz);
	}

	private static void quad(
			VertexConsumer vc,
			Matrix4f m,
			float x0, float y0, float z0,
			float x1, float y1, float z1,
			float x2, float y2, float z2,
			float x3, float y3, float z3,
			float u0, float v0, float u1, float v1,
			float nx, float ny, float nz,
			float shade,
			int light,
			int overlay
	) {
		vc.addVertex(m, x0, y0, z0).setColor(shade, shade, shade, 1.0f).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(nx, ny, nz);
		vc.addVertex(m, x1, y1, z1).setColor(shade, shade, shade, 1.0f).setUv(u1, v0).setOverlay(overlay).setLight(light).setNormal(nx, ny, nz);
		vc.addVertex(m, x2, y2, z2).setColor(shade, shade, shade, 1.0f).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(nx, ny, nz);
		vc.addVertex(m, x3, y3, z3).setColor(shade, shade, shade, 1.0f).setUv(u0, v1).setOverlay(overlay).setLight(light).setNormal(nx, ny, nz);
	}
}
