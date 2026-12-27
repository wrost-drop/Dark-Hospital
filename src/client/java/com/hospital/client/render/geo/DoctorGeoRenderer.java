package com.hospital.client.render.geo;

import com.hospital.client.anim.HospitalPlayerAnimatable;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * 3rd-person Doctor GeckoLib renderer with AutoGlowingGeoLayer (doctor_glowmask.png).
 * Overrides preRender to omit GeoObjectRenderer's default (0.5, 0.51, 0.5) block-center shift.
 */
public class DoctorGeoRenderer extends GeoObjectRenderer<HospitalPlayerAnimatable> {
	public DoctorGeoRenderer() {
		super(new DoctorGeoModel());
		addRenderLayer(new AutoGlowingGeoLayer<>(this));
	}

	@Override
	public RenderType getRenderType(
			HospitalPlayerAnimatable animatable,
			ResourceLocation texture,
			@Nullable MultiBufferSource bufferSource,
			float partialTick
	) {
		return RenderType.entityCutoutNoCull(texture);
	}

	@Override
	public void preRender(
			PoseStack poseStack,
			HospitalPlayerAnimatable animatable,
			BakedGeoModel model,
			@Nullable MultiBufferSource bufferSource,
			@Nullable VertexConsumer buffer,
			boolean isReRender,
			float partialTick,
			int packedLight,
			int packedOverlay,
			int colour
	) {
		this.objectRenderTranslations = new Matrix4f(poseStack.last().pose());
		scaleModelForRender(this.scaleWidth, this.scaleHeight, poseStack, animatable, model, isReRender, partialTick, packedLight, packedOverlay);
	}
}
