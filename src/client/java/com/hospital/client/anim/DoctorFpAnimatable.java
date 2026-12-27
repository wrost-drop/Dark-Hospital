package com.hospital.client.anim;

import com.hospital.anim.HospitalAnimClips;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtil;

/**
 * First-person Doctor hands + scalpel GeoAnimatable (6 bones).
 * Uses its OWN AnimatableInstanceCache (separate from 18-bone 3P Doctor) while reading
 * the exact same HospitalPlayerAnimatable state so 1P and 3P stay 100% synchronized.
 */
public class DoctorFpAnimatable implements GeoAnimatable {
	private static final RawAnimation DEFAULT_IDLE = RawAnimation.begin().thenLoop(HospitalAnimClips.DOCTOR_IDLE);

	private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
	private final HospitalPlayerAnimatable source;
	private int lastPlayedSequence = -1;

	public DoctorFpAnimatable(HospitalPlayerAnimatable source) {
		this.source = source;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "doctor_fp_controller", 1, this::predicate));
	}

	private PlayState predicate(AnimationState<DoctorFpAnimatable> state) {
		String clip = this.source.resolveDoctorClipNow();
		int seq = this.source.getOverrideSequence();
		if (seq != this.lastPlayedSequence && clip.equals(this.source.getOverrideClip())) {
			this.lastPlayedSequence = seq;
			state.resetCurrentAnimation();
		}
		return state.setAndContinue(HospitalPlayerAnimatable.getRawAnimation(clip, DEFAULT_IDLE));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.geoCache;
	}

	@Override
	public double getTick(Object object) {
		return RenderUtil.getCurrentTick();
	}
}
