package com.hospital.client.render.geo;

import com.hospital.HospitalMod;
import com.hospital.anim.PlayerAnimStateResolver;
import com.hospital.client.anim.HospitalPlayerAnimatable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;

/**
 * Articulated Survivor GeckoLib model (12 bones, 20 cubes, standard 64x64 Steve UV layout).
 * Dynamically renders each player's own Minecraft skin texture (falling back to survivor_default.png).
 */
public class SurvivorGeoModel extends GeoModel<HospitalPlayerAnimatable> {
	private static final ResourceLocation MODEL = HospitalMod.id("geo/survivor.geo.json");
	private static final ResourceLocation FALLBACK_TEXTURE = HospitalMod.id("textures/entity/survivor_default.png");
	private static final ResourceLocation ANIMATION = HospitalMod.id("animations/survivor.animation.json");

	@Override
	public ResourceLocation getModelResource(HospitalPlayerAnimatable animatable) {
		return MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(HospitalPlayerAnimatable animatable) {
		ResourceLocation cached = animatable.getCachedSkinTexture();
		if (cached != null) {
			return cached;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null) {
			Player p = mc.level.getPlayerByUUID(animatable.getPlayerId());
			if (p instanceof AbstractClientPlayer cp && cp.getSkin() != null && cp.getSkin().texture() != null) {
				return cp.getSkin().texture();
			}
		}
		return FALLBACK_TEXTURE;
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
		if (!PlayerAnimStateResolver.shouldApplySurvivorHeadTracking(animatable.getActiveResolvedClip())) {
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
