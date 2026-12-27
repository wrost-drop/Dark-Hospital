package com.hospital.client.render.geo;

import com.hospital.HospitalMod;
import com.hospital.block.ElectricChairBlockEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * GeckoLib model for the 1x1x2 Electric Chair with built-in charred 3D skeleton corpse
 * and emissive rear LED / helmet glowmask (electric_chair_glowmask.png).
 */
public class ElectricChairGeoModel extends GeoModel<ElectricChairBlockEntity> {
	private static final ResourceLocation MODEL = HospitalMod.id("geo/electric_chair.geo.json");
	private static final ResourceLocation TEXTURE = HospitalMod.id("textures/entity/electric_chair.png");
	private static final ResourceLocation ANIMATION = HospitalMod.id("animations/electric_chair.animation.json");

	@Override
	public ResourceLocation getModelResource(ElectricChairBlockEntity animatable) {
		return MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(ElectricChairBlockEntity animatable) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(ElectricChairBlockEntity animatable) {
		return ANIMATION;
	}
}
