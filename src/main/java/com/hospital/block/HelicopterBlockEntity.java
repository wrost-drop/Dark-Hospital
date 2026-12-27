package com.hospital.block;

import com.hospital.anim.HelicopterAnimResolver;
import com.hospital.anim.HospitalAnimClips;
import com.hospital.escape.helicopter.HelicopterManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public class HelicopterBlockEntity extends BlockEntity implements GeoBlockEntity {
	private static final RawAnimation ANIM_IDLE_INCOMPLETE = RawAnimation.begin().thenLoop(HospitalAnimClips.HELI_IDLE_INCOMPLETE);
	private static final RawAnimation ANIM_READY = RawAnimation.begin().thenLoop(HospitalAnimClips.HELI_READY);
	private static final RawAnimation ANIM_SHAKE_EJECT = RawAnimation.begin().thenLoop(HospitalAnimClips.HELI_SHAKE_EJECT);
	private static final RawAnimation ANIM_ENGINE_START = RawAnimation.begin().thenPlayAndHold(HospitalAnimClips.HELI_ENGINE_START);
	private static final RawAnimation ANIM_TAKEOFF = RawAnimation.begin().thenPlayAndHold(HospitalAnimClips.HELI_TAKEOFF);
	private static final RawAnimation ANIM_SCREAM_DISABLED = RawAnimation.begin().thenLoop(HospitalAnimClips.HELI_SCREAM_DISABLED);

	private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

	// Client-side render cache populated by HelicopterBlockEntityRenderer (no client imports in main!)
	public String clientPhase = "INCOMPLETE";
	public boolean clientBladeInstalled = false;
	public boolean clientWindshieldInstalled = false;
	public int clientFuelInstalled = 0;
	public int clientFuelRequired = 5;
	public int clientScreamBlockTicks = 0;
	public boolean clientEjectShaking = false;
	private final net.minecraft.world.phys.AABB renderBounds;

	public HelicopterBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.HELICOPTER_BLOCK_ENTITY, pos, state);
		this.renderBounds = new net.minecraft.world.phys.AABB(
				pos.getX() - 6.5, pos.getY() - 0.5, pos.getZ() - 6.5,
				pos.getX() + 7.5, pos.getY() + 6.0, pos.getZ() + 7.5
		);
	}

	public net.minecraft.world.phys.AABB getRenderBounds() {
		return this.renderBounds;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "helicopter_controller", 2, this::animationPredicate));
	}

	private PlayState animationPredicate(AnimationState<HelicopterBlockEntity> state) {
		String clip = HelicopterAnimResolver.resolveHelicopterClip(
				this.clientPhase, this.clientEjectShaking, this.clientScreamBlockTicks
		);
		return state.setAndContinue(rawAnimationForClip(clip));
	}

	private static RawAnimation rawAnimationForClip(String clip) {
		return switch (clip) {
			case HospitalAnimClips.HELI_READY -> ANIM_READY;
			case HospitalAnimClips.HELI_SHAKE_EJECT -> ANIM_SHAKE_EJECT;
			case HospitalAnimClips.HELI_ENGINE_START -> ANIM_ENGINE_START;
			case HospitalAnimClips.HELI_TAKEOFF -> ANIM_TAKEOFF;
			case HospitalAnimClips.HELI_SCREAM_DISABLED -> ANIM_SCREAM_DISABLED;
			default -> ANIM_IDLE_INCOMPLETE;
		};
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.geoCache;
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		if (!level.isClientSide && level instanceof ServerLevel sl) {
			HelicopterManager.registerHelicopter(sl, this.worldPosition);
		}
	}

	@Override
	public void setRemoved() {
		if (this.level != null && !this.level.isClientSide) {
			HelicopterManager.unregisterHelicopter(this.worldPosition);
		}
		super.setRemoved();
	}
}
