package com.hospital.client.render.geo;

import com.hospital.HospitalMod;
import com.hospital.anim.PlayerAnimStateResolver;
import com.hospital.client.anim.HospitalPlayerAnimatable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;

/**
 * 3rd-person Doctor GeckoLib model (18 bones, 71 cubes, 2.72 blocks tall, faces NORTH / -Z).
 */
public class DoctorGeoModel extends GeoModel<HospitalPlayerAnimatable> {
	private static final ResourceLocation MODEL = HospitalMod.id("geo/doctor.geo.json");
	private static final ResourceLocation TEXTURE = HospitalMod.id("textures/entity/doctor.png");
	private static final ResourceLocation ANIMATION = HospitalMod.id("animations/doctor.animation.json");

	@Override
	public ResourceLocation getModelResource(HospitalPlayerAnimatable animatable) {
		return MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(HospitalPlayerAnimatable animatable) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(HospitalPlayerAnimatable animatable) {
		return ANIMATION;
	}

	@Override
	public void setCustomAnimations(
			HospitalPlayerAnimatable animatable,
			long instanceId,
			AnimationState<HospitalPlayerAnimatable> animationState
	) {
		super.setCustomAnimations(animatable, instanceId, animationState);
		if (!PlayerAnimStateResolver.shouldApplyDoctorHeadTracking(animatable.getActiveResolvedClip())) {
			return;
		}
		GeoBone head = getAnimationProcessor().getBone("head");
		if (head != null) {
			float yawRad = Mth.clamp(animatable.getHeadYawOffsetDeg(), -55.0f, 55.0f) * Mth.DEG_TO_RAD;
			float pitchRad = Mth.clamp(animatable.getHeadPitchDeg(), -45.0f, 45.0f) * Mth.DEG_TO_RAD;
			head.setRotY(head.getRotY() - yawRad * 0.65f);
			head.setRotX(head.getRotX() - pitchRad * 0.65f);
		}
	}
}
