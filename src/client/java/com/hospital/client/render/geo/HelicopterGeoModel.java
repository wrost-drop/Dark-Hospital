package com.hospital.client.render.geo;

import com.hospital.HospitalMod;
import com.hospital.block.HelicopterBlockEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;

/**
 * GeckoLib model for the Roof Medevac Helicopter (256x256, 19 bones, 119 cubes, 6 clips).
 * Toggles main_rotor_blades, windshield_mesh, and fuel_led_1..5 visibility from synced state.
 */
public class HelicopterGeoModel extends GeoModel<HelicopterBlockEntity> {
	private static final ResourceLocation MODEL = HospitalMod.id("geo/helicopter.geo.json");
	private static final ResourceLocation TEXTURE = HospitalMod.id("textures/entity/helicopter.png");
	private static final ResourceLocation ANIMATION = HospitalMod.id("animations/helicopter.animation.json");
	private static final String[] FUEL_LED_BONES = {
			"fuel_led_1", "fuel_led_2", "fuel_led_3", "fuel_led_4", "fuel_led_5"
	};

	@Override
	public ResourceLocation getModelResource(HelicopterBlockEntity animatable) {
		return MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(HelicopterBlockEntity animatable) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(HelicopterBlockEntity animatable) {
		return ANIMATION;
	}

	@Override
	public void setCustomAnimations(
			HelicopterBlockEntity animatable,
			long instanceId,
			AnimationState<HelicopterBlockEntity> animationState
	) {
		super.setCustomAnimations(animatable, instanceId, animationState);
		GeoBone blades = getAnimationProcessor().getBone("main_rotor_blades");
		if (blades != null) {
			blades.setHidden(!animatable.clientBladeInstalled);
		}
		GeoBone windshield = getAnimationProcessor().getBone("windshield_mesh");
		if (windshield != null) {
			windshield.setHidden(!animatable.clientWindshieldInstalled);
		}
		for (int i = 0; i < FUEL_LED_BONES.length; i++) {
			GeoBone led = getAnimationProcessor().getBone(FUEL_LED_BONES[i]);
			if (led != null) {
				led.setHidden((i + 1) > animatable.clientFuelInstalled);
			}
		}
	}
}
