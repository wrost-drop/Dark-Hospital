package com.hospital.client.render.geo;

import com.hospital.HospitalMod;
import com.hospital.client.anim.DoctorFpAnimatable;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * 1st-person Doctor view-model (6 bones, 15 cubes, camera space -Z forward).
 * Shares doctor.png (single VRAM texture) with DoctorGeoModel.
 */
public class DoctorFpGeoModel extends GeoModel<DoctorFpAnimatable> {
	private static final ResourceLocation MODEL = HospitalMod.id("geo/doctor_fp.geo.json");
	private static final ResourceLocation TEXTURE = HospitalMod.id("textures/entity/doctor.png");
	private static final ResourceLocation ANIMATION = HospitalMod.id("animations/doctor_fp.animation.json");

	@Override
	public ResourceLocation getModelResource(DoctorFpAnimatable animatable) {
		return MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(DoctorFpAnimatable animatable) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(DoctorFpAnimatable animatable) {
		return ANIMATION;
	}
}
