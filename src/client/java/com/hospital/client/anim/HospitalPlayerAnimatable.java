package com.hospital.client.anim;

import com.hospital.anim.HospitalAnimClips;
import com.hospital.anim.PlayerAnimStateResolver;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Per-player client GeoAnimatable driving Doctor (3P) and Survivor (3P) models.
 * All 33 player RawAnimation constants (12 Doctor + 21 Survivor) are cached statically once.
 */
public class HospitalPlayerAnimatable implements GeoAnimatable {
	private static final Map<String, RawAnimation> RAW_ANIMATIONS = new HashMap<>();
	private static final RawAnimation DEFAULT_DOCTOR_IDLE = RawAnimation.begin().thenLoop(HospitalAnimClips.DOCTOR_IDLE);
	private static final RawAnimation DEFAULT_SURVIVOR_IDLE = RawAnimation.begin().thenLoop(HospitalAnimClips.SURVIVOR_IDLE_HEALTHY);

	static {
		for (String clip : HospitalAnimClips.DOCTOR_CLIPS) {
			RAW_ANIMATIONS.put(clip, buildRaw(clip));
		}
		for (String clip : HospitalAnimClips.SURVIVOR_CLIPS) {
			RAW_ANIMATIONS.put(clip, buildRaw(clip));
		}
	}

	private static RawAnimation buildRaw(String clip) {
		return switch (HospitalAnimClips.playMode(clip)) {
			case LOOP -> RawAnimation.begin().thenLoop(clip);
			case HOLD -> RawAnimation.begin().thenPlayAndHold(clip);
			case ONCE -> RawAnimation.begin().thenPlay(clip);
		};
	}

	public static RawAnimation getRawAnimation(String clip, RawAnimation fallback) {
		return RAW_ANIMATIONS.getOrDefault(clip, fallback);
	}

	private final UUID playerId;
	private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

	private PlayerRole role = PlayerRole.SPECTATOR;
	private SurvivorHealthState healthState = SurvivorHealthState.HEALTHY;
	private int chairStage = 0;

	private double lastX = Double.NaN;
	private double lastZ = Double.NaN;
	private double horizontalSpeed = 0.0;
	private boolean sprinting = false;

	private float headYawOffsetDeg = 0.0f;
	private float headPitchDeg = 0.0f;
	private ResourceLocation cachedSkinTexture = null;

	private String overrideClip = "";
	private int overrideTicksRemaining = 0;
	private boolean holdOverride = false;
	private int overrideSequence = 0;
	private int lastPlayedSequence = -1;
	private String activeResolvedClip = HospitalAnimClips.DOCTOR_IDLE;

	public HospitalPlayerAnimatable(UUID playerId) {
		this.playerId = playerId;
	}

	public UUID getPlayerId() {
		return this.playerId;
	}

	public PlayerRole getRole() {
		return this.role;
	}

	public float getHeadYawOffsetDeg() {
		return this.headYawOffsetDeg;
	}

	public float getHeadPitchDeg() {
		return this.headPitchDeg;
	}

	public ResourceLocation getCachedSkinTexture() {
		return this.cachedSkinTexture;
	}

	public int getOverrideSequence() {
		return this.overrideSequence;
	}

	public String getOverrideClip() {
		return this.overrideClip;
	}

	public String getActiveResolvedClip() {
		return this.activeResolvedClip;
	}

	public void applyEvent(String clipId, int durationTicks, boolean holdLastFrame) {
		if (clipId == null || clipId.isEmpty()) {
			this.overrideClip = "";
			this.overrideTicksRemaining = 0;
			this.holdOverride = false;
			return;
		}
		this.overrideClip = clipId;
		this.overrideTicksRemaining = Math.max(0, durationTicks);
		this.holdOverride = holdLastFrame;
		this.overrideSequence++;
	}

	public void clearOverrideIfVault() {
		if (HospitalAnimClips.DOCTOR_VAULT_WINDOW.equals(this.overrideClip)
				|| HospitalAnimClips.SURVIVOR_VAULT_WINDOW_FAST.equals(this.overrideClip)
				|| HospitalAnimClips.SURVIVOR_VAULT_WINDOW_MEDIUM.equals(this.overrideClip)
				|| HospitalAnimClips.SURVIVOR_VAULT_WINDOW_SLOW.equals(this.overrideClip)
				|| HospitalAnimClips.SURVIVOR_PALLET_VAULT_FAST.equals(this.overrideClip)
				|| HospitalAnimClips.SURVIVOR_PALLET_VAULT_SLOW.equals(this.overrideClip)) {
			this.overrideClip = "";
			this.overrideTicksRemaining = 0;
			this.holdOverride = false;
		}
	}

	public void tick(
			AbstractClientPlayer player,
			PlayerRole currentRole,
			SurvivorHealthState currentHealth,
			int currentChairStage
	) {
		this.role = currentRole;
		this.healthState = currentHealth == null ? SurvivorHealthState.HEALTHY : currentHealth;
		this.chairStage = currentChairStage;

		double px = player.getX();
		double pz = player.getZ();
		if (Double.isNaN(this.lastX) || Double.isNaN(this.lastZ)) {
			this.horizontalSpeed = 0.0;
		} else {
			double dist = Math.hypot(px - this.lastX, pz - this.lastZ);
			this.horizontalSpeed = dist > 4.0 ? 0.0 : dist;
		}
		this.lastX = px;
		this.lastZ = pz;
		this.sprinting = player.isSprinting();

		if (player.getSkin() != null) {
			this.cachedSkinTexture = player.getSkin().texture();
		}

		if (!this.holdOverride && this.overrideTicksRemaining > 0) {
			this.overrideTicksRemaining--;
			if (this.overrideTicksRemaining == 0) {
				this.overrideClip = "";
			}
		}
		this.activeResolvedClip = resolveCurrentClip();
	}

	public void prepareForRender(
			AbstractClientPlayer player,
			PlayerRole currentRole,
			SurvivorHealthState currentHealth,
			int currentChairStage,
			float headYawOffsetDeg,
			float headPitchDeg
	) {
		this.role = currentRole;
		this.healthState = currentHealth == null ? SurvivorHealthState.HEALTHY : currentHealth;
		this.chairStage = currentChairStage;
		this.headYawOffsetDeg = headYawOffsetDeg;
		this.headPitchDeg = headPitchDeg;
		if (player.getSkin() != null) {
			this.cachedSkinTexture = player.getSkin().texture();
		}
		this.activeResolvedClip = resolveCurrentClip();
	}

	public String resolveDoctorClipNow() {
		return PlayerAnimStateResolver.resolveDoctorClip(this.overrideClip, this.horizontalSpeed);
	}

	public String resolveCurrentClip() {
		if (this.role == PlayerRole.DOCTOR) {
			return PlayerAnimStateResolver.resolveDoctorClip(this.overrideClip, this.horizontalSpeed);
		}
		return PlayerAnimStateResolver.resolveSurvivorClip(
				this.overrideClip,
				this.healthState,
				this.chairStage,
				this.horizontalSpeed,
				this.sprinting
		);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "player_controller", 1, this::predicate));
	}

	private PlayState predicate(AnimationState<HospitalPlayerAnimatable> state) {
		String clip = resolveCurrentClip();
		this.activeResolvedClip = clip;
		if (this.overrideSequence != this.lastPlayedSequence && clip.equals(this.overrideClip)) {
			this.lastPlayedSequence = this.overrideSequence;
			state.resetCurrentAnimation();
		}
		RawAnimation fallback = this.role == PlayerRole.DOCTOR ? DEFAULT_DOCTOR_IDLE : DEFAULT_SURVIVOR_IDLE;
		return state.setAndContinue(getRawAnimation(clip, fallback));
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
