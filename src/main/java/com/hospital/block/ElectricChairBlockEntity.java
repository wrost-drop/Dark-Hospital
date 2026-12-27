package com.hospital.block;

import com.hospital.HospitalMod;
import com.hospital.anim.ElectricChairAnimResolver;
import com.hospital.anim.HospitalAnimClips;
import com.hospital.chair.ChairOccupancy;
import com.hospital.chair.ElectricChairManager;
import com.hospital.core.Resettable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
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

import java.util.UUID;

/**
 * Passive GeckoLib BlockEntity on ElectricChairBlock (BASE part).
 * Zero server-side ticking; registers with ResetRegistry and ElectricChairManager.
 */
public class ElectricChairBlockEntity extends BlockEntity implements Resettable, GeoBlockEntity {
	private static final RawAnimation ANIM_IDLE_EMPTY = RawAnimation.begin().thenLoop(HospitalAnimClips.CHAIR_IDLE_EMPTY);
	private static final RawAnimation ANIM_LOCKS_SNAP = RawAnimation.begin().thenPlay(HospitalAnimClips.CHAIR_LOCKS_SNAP);
	private static final RawAnimation ANIM_STAGE1_ACTIVE = RawAnimation.begin().thenLoop(HospitalAnimClips.CHAIR_STAGE1_ACTIVE);
	private static final RawAnimation ANIM_STAGE2_ACTIVE = RawAnimation.begin().thenLoop(HospitalAnimClips.CHAIR_STAGE2_ACTIVE);
	private static final RawAnimation ANIM_SKILLCHECK_FAIL_SPARK = RawAnimation.begin().thenPlay(HospitalAnimClips.CHAIR_SKILLCHECK_FAIL_SPARK);
	private static final RawAnimation ANIM_STAGE3_EXECUTE = RawAnimation.begin().thenPlay(HospitalAnimClips.CHAIR_STAGE3_EXECUTE);
	private static final RawAnimation ANIM_CORPSE_IDLE = RawAnimation.begin().thenLoop(HospitalAnimClips.CHAIR_CORPSE_IDLE);
	private static final RawAnimation ANIM_CORPSE_DISSOLVE = RawAnimation.begin().thenPlay(HospitalAnimClips.CHAIR_CORPSE_DISSOLVE);

	private final String resetId;
	private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
	private final net.minecraft.world.phys.AABB renderBounds;

	// Client-side render cache updated via ChairStateSyncPayload / ClientChairController
	public ChairOccupancy clientOccupancy = ChairOccupancy.FREE;
	public UUID clientOccupantId = null;
	public int clientStage = 0;
	public int clientCorpseRemainingTicks = 0;
	public int clientDissolveTicks = 0;
	public int clientDissolveTotalTicks = 40;
	public int clientSparkTicks = 0;
	public int clientLockSnapTicks = 0;
	public boolean clientExecuting = false;
	public boolean clientStateSynced = false;

	public ElectricChairBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ELECTRIC_CHAIR_BLOCK_ENTITY, pos, state);
		this.resetId = "electric_chair:" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
		this.renderBounds = new net.minecraft.world.phys.AABB(
				pos.getX() - 0.6, pos.getY() - 0.1, pos.getZ() - 0.6,
				pos.getX() + 1.6, pos.getY() + 2.3, pos.getZ() + 1.6
		);
	}

	public net.minecraft.world.phys.AABB getRenderBounds() {
		return this.renderBounds;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "chair_controller", 2, this::animationPredicate));
	}

	private PlayState animationPredicate(AnimationState<ElectricChairBlockEntity> state) {
		ChairOccupancy occ;
		if (this.clientStateSynced && this.clientOccupancy != null) {
			occ = this.clientOccupancy;
		} else {
			BlockState bs = getBlockState();
			occ = bs.hasProperty(ElectricChairBlock.OCCUPANCY)
					? bs.getValue(ElectricChairBlock.OCCUPANCY)
					: ChairOccupancy.FREE;
		}
		String clip = ElectricChairAnimResolver.resolveChairClip(
				occ, this.clientStage, this.clientLockSnapTicks, this.clientSparkTicks, this.clientExecuting
		);
		return state.setAndContinue(rawAnimationForClip(clip));
	}

	private static RawAnimation rawAnimationForClip(String clip) {
		return switch (clip) {
			case HospitalAnimClips.CHAIR_LOCKS_SNAP -> ANIM_LOCKS_SNAP;
			case HospitalAnimClips.CHAIR_STAGE1_ACTIVE -> ANIM_STAGE1_ACTIVE;
			case HospitalAnimClips.CHAIR_STAGE2_ACTIVE -> ANIM_STAGE2_ACTIVE;
			case HospitalAnimClips.CHAIR_SKILLCHECK_FAIL_SPARK -> ANIM_SKILLCHECK_FAIL_SPARK;
			case HospitalAnimClips.CHAIR_STAGE3_EXECUTE -> ANIM_STAGE3_EXECUTE;
			case HospitalAnimClips.CHAIR_CORPSE_IDLE -> ANIM_CORPSE_IDLE;
			case HospitalAnimClips.CHAIR_CORPSE_DISSOLVE -> ANIM_CORPSE_DISSOLVE;
			default -> ANIM_IDLE_EMPTY;
		};
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.geoCache;
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
			HospitalMod.getMatchManager().getResetRegistry().register(this);
			ElectricChairManager.registerChair(serverLevel, this.worldPosition);
		}
	}

	@Override
	public void setRemoved() {
		if (this.level != null && !this.level.isClientSide) {
			HospitalMod.getMatchManager().getResetRegistry().unregister(this.resetId);
			ElectricChairManager.unregisterChair(this.worldPosition);
		}
		super.setRemoved();
	}

	@Override
	public String getResetId() {
		return this.resetId;
	}

	@Override
	public void resetForNewMatch(MinecraftServer server) {
		if (this.level instanceof ServerLevel serverLevel) {
			ElectricChairBlock.setOccupancy(serverLevel, this.worldPosition, ChairOccupancy.FREE);
		}
		this.clientOccupancy = ChairOccupancy.FREE;
		this.clientOccupantId = null;
		this.clientStage = 0;
		this.clientCorpseRemainingTicks = 0;
		this.clientDissolveTicks = 0;
		this.clientSparkTicks = 0;
		this.clientLockSnapTicks = 0;
		this.clientExecuting = false;
		this.clientStateSynced = false;
	}
}
