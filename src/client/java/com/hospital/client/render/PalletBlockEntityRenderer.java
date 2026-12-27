package com.hospital.client.render;

import com.hospital.HospitalMod;
import com.hospital.block.PalletBlock;
import com.hospital.block.PalletBlockEntity;
import com.hospital.pallet.PalletState;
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
 * Renders the 1x3 rotted wooden DbD pallet:
 * - Three parallel rotted brown-with-green-mold planks
 * - One diagonal cross-brace plank + 2 underside cleats
 * - UPRIGHT: standing against RIGHT outer edge
 * - DROPPED: smoothly slams down into a bold ~20° diagonal wedge spanning 3 blocks
 * - BROKEN: scattered flat splintered floor debris
 */
public class PalletBlockEntityRenderer implements BlockEntityRenderer<PalletBlockEntity> {
	private static final ResourceLocation WOOD_TEX = HospitalMod.id("block/pallet_wood");
	private static final ResourceLocation BRACE_TEX = HospitalMod.id("block/pallet_brace");
	private static final ResourceLocation DEBRIS_TEX = HospitalMod.id("block/pallet_debris");

	private static final float UPRIGHT_ANGLE_DEG = 2.0f;
	private static final float DROPPED_ANGLE_DEG = 70.0f; // 20° wedge above floor (~1.0b high at raised end)
	private static final float PIVOT_X = 1.42f;
	private static final float[] PLANK_Z_CENTERS = {-0.32f, 0.0f, 0.32f};

	private TextureAtlasSprite cachedWood = null;
	private TextureAtlasSprite cachedBrace = null;
	private TextureAtlasSprite cachedDebris = null;

	public PalletBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public int getViewDistance() {
		return 40;
	}

	@Override
	public boolean shouldRenderOffScreen(PalletBlockEntity blockEntity) {
		return true;
	}

	@Override
	public boolean shouldRender(PalletBlockEntity be, net.minecraft.world.phys.Vec3 camPos) {
		double dx = (be.getBlockPos().getX() + 0.5) - camPos.x;
		double dy = (be.getBlockPos().getY() + 1.0) - camPos.y;
		double dz = (be.getBlockPos().getZ() + 0.5) - camPos.z;
		if (dx * dx + dy * dy + dz * dz > 40.0 * 40.0) {
			return false;
		}
		var fwd = Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector();
		return (dx * fwd.x + dy * fwd.y + dz * fwd.z) > -3.5;
	}

	private void ensureSprites() {
		if (this.cachedWood != null && this.cachedBrace != null && this.cachedDebris != null) {
			return;
		}
		var atlas = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS);
		this.cachedWood = atlas.apply(WOOD_TEX);
		this.cachedBrace = atlas.apply(BRACE_TEX);
		this.cachedDebris = atlas.apply(DEBRIS_TEX);
	}

	@Override
	public void render(
			PalletBlockEntity be,
			float partialTick,
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int packedLight,
			int packedOverlay
	) {
		ensureSprites();
		BlockState state = be.getBlockState();
		Direction facing = state.getValue(PalletBlock.FACING);
		PalletState palletState = state.getValue(PalletBlock.STATE);

		poseStack.pushPose();
		poseStack.translate(0.5, 0.0, 0.5);
		switch (facing) {
			case NORTH -> poseStack.mulPose(Axis.YP.rotationDegrees(0.0f));
			case EAST -> poseStack.mulPose(Axis.YP.rotationDegrees(270.0f));
			case SOUTH -> poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
			case WEST -> poseStack.mulPose(Axis.YP.rotationDegrees(90.0f));
			default -> {}
		}

		VertexConsumer vc = bufferSource.getBuffer(RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS));

		if (palletState == PalletState.BROKEN) {
			renderBrokenDebris(vc, poseStack, packedLight, packedOverlay);
		} else {
			float angleDeg = UPRIGHT_ANGLE_DEG;
			if (palletState == PalletState.DROPPED) {
				angleDeg = DROPPED_ANGLE_DEG;
				if (be.dropAnimStartTick >= 0 && be.getLevel() != null) {
					float elapsed = (be.getLevel().getGameTime() - be.dropAnimStartTick) + partialTick;
					float t = Math.max(0.0f, Math.min(1.0f, elapsed / (float) Math.max(1, be.dropAnimTotalTicks)));
					// Snappy gravity slam curve
					float eased = t * t;
					angleDeg = UPRIGHT_ANGLE_DEG + (DROPPED_ANGLE_DEG - UPRIGHT_ANGLE_DEG) * eased;
					if (t >= 1.0f) {
						be.dropAnimStartTick = -1L;
					}
				}
			}

			poseStack.translate(PIVOT_X, 0.0, 0.0);
			poseStack.mulPose(Axis.ZP.rotationDegrees(angleDeg));
			renderPalletAssembly(vc, poseStack, packedLight, packedOverlay);
		}

		poseStack.popPose();
	}

	private void renderPalletAssembly(VertexConsumer vc, PoseStack poseStack, int light, int overlay) {
		Matrix4f mat = poseStack.last().pose();

		// Three parallel rotted wooden planks spanning PLANK_LEN along local +Y
		float plankHalfZ = 0.115f;
		float plankX0 = -0.06f;
		float plankX1 = 0.055f;
		for (float zc : PLANK_Z_CENTERS) {
			drawBox(vc, mat, plankX0, 0.02f, zc - plankHalfZ, plankX1, 2.86f, zc + plankHalfZ,
					this.cachedWood, light, overlay);
		}

		// Two cleats holding the 3 planks together on the back side
		drawBox(vc, mat, plankX1, 0.30f, -0.44f, plankX1 + 0.09f, 0.48f, 0.44f,
				this.cachedBrace, light, overlay);
		drawBox(vc, mat, plankX1, 2.86f - 0.50f, -0.44f, plankX1 + 0.09f, 2.86f - 0.32f, 0.44f,
				this.cachedBrace, light, overlay);

		// One bold diagonal cross-brace fastening all 3 planks across the front face
		poseStack.pushPose();
		poseStack.translate(plankX0 - 0.04f, 2.86f * 0.50f, 0.0f);
		poseStack.mulPose(Axis.XP.rotationDegrees(22.0f));
		drawBox(vc, poseStack.last().pose(), -0.045f, -1.02f, -0.10f, 0.045f, 1.02f, 0.10f,
				this.cachedBrace, light, overlay);
		poseStack.popPose();
	}

	private void renderBrokenDebris(VertexConsumer vc, PoseStack poseStack, int light, int overlay) {
		// Scattered flat splintered planks lying across the 1x3 footprint
		drawRotatedFlat(vc, poseStack, -0.95f, -0.22f, 0.50f, 0.09f, 0.07f, 14.0f, this.cachedDebris, light, overlay);
		drawRotatedFlat(vc, poseStack, -0.40f, 0.24f, 0.42f, 0.08f, 0.06f, -19.0f, this.cachedWood, light, overlay);
		drawRotatedFlat(vc, poseStack, 0.12f, -0.05f, 0.56f, 0.10f, 0.08f, 26.0f, this.cachedBrace, light, overlay);
		drawRotatedFlat(vc, poseStack, 0.72f, 0.20f, 0.48f, 0.09f, 0.07f, -28.0f, this.cachedDebris, light, overlay);
		drawRotatedFlat(vc, poseStack, 1.08f, -0.18f, 0.38f, 0.08f, 0.06f, 11.0f, this.cachedWood, light, overlay);
	}

	private static void drawRotatedFlat(
			VertexConsumer vc, PoseStack poseStack,
			float cx, float cz, float halfLen, float halfW, float h,
			float yawDeg, TextureAtlasSprite s, int light, int overlay
	) {
		poseStack.pushPose();
		poseStack.translate(cx, 0.0f, cz);
		poseStack.mulPose(Axis.YP.rotationDegrees(yawDeg));
		drawBox(vc, poseStack.last().pose(), -halfLen, 0.0f, -halfW, halfLen, h, halfW, s, light, overlay);
		poseStack.popPose();
	}

	private static void drawBox(
			VertexConsumer vc,
			Matrix4f m,
			float x0, float y0, float z0,
			float x1, float y1, float z1,
			TextureAtlasSprite s,
			int light,
			int overlay
	) {
		float u0 = s.getU0();
		float u1 = s.getU1();
		float v0 = s.getV0();
		float v1 = s.getV1();
		// North (-Z)
		quad(vc, m, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u0, v1, u1, v0, 0, 0, -1, 0.88f, light, overlay);
		// South (+Z)
		quad(vc, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u0, v1, u1, v0, 0, 0, 1, 0.88f, light, overlay);
		// Top (+Y)
		quad(vc, m, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, u0, v1, u1, v0, 0, 1, 0, 1.0f, light, overlay);
		// Bottom (-Y)
		quad(vc, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, u0, v0, u1, v1, 0, -1, 0, 0.65f, light, overlay);
		// West (-X)
		quad(vc, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, u0, v1, u1, v0, -1, 0, 0, 0.78f, light, overlay);
		// East (+X)
		quad(vc, m, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, u0, v1, u1, v0, 1, 0, 0, 0.78f, light, overlay);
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
