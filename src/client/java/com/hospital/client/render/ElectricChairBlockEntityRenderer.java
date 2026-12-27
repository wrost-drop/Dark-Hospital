package com.hospital.client.render;

import com.hospital.block.ElectricChairBlockEntity;
import com.hospital.client.chair.ClientChairController;
import com.hospital.client.render.geo.ElectricChairGeoModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.9.6 renderer for the 1x1x2 Electric Chair.
 * Replaces the old placeholder box renderer and includes the built-in 5-minute charred
 * 3D skeleton corpse + AutoGlowingGeoLayer (electric_chair_glowmask.png).
 */
public class ElectricChairBlockEntityRenderer extends GeoBlockRenderer<ElectricChairBlockEntity> {
	public ElectricChairBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
		super(new ElectricChairGeoModel());
		addRenderLayer(new AutoGlowingGeoLayer<>(this));
	}

	@Override
	public RenderType getRenderType(
			ElectricChairBlockEntity animatable,
			ResourceLocation texture,
			@Nullable MultiBufferSource bufferSource,
			float partialTick
	) {
		return RenderType.entityCutoutNoCull(texture);
	}

	@Override
	public void render(
			ElectricChairBlockEntity be,
			float partialTick,
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int packedLight,
			int packedOverlay
	) {
		ClientChairController.syncBlockEntityFromCache(be);
		super.render(be, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
	}

	@Override
	public int getViewDistance() {
		return 42;
	}

	@Override
	public boolean shouldRenderOffScreen(ElectricChairBlockEntity blockEntity) {
		return true;
	}

	@Override
	public boolean shouldRender(ElectricChairBlockEntity be, net.minecraft.world.phys.Vec3 camPos) {
		double dx = (be.getBlockPos().getX() + 0.5) - camPos.x;
		double dy = (be.getBlockPos().getY() + 1.0) - camPos.y;
		double dz = (be.getBlockPos().getZ() + 0.5) - camPos.z;
		if (dx * dx + dy * dy + dz * dz > 42.0 * 42.0) {
			return false;
		}
		var cam = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera();
		var fwd = cam.getLookVector();
		// Reject blocks strictly behind the near plane (>2.5b behind camera)
		return (dx * fwd.x + dy * fwd.y + dz * fwd.z) > -2.5;
	}
}
