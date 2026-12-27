package com.hospital.block;

import com.hospital.HospitalMod;
import com.hospital.core.Resettable;
import com.hospital.pallet.PalletManager;
import com.hospital.pallet.PalletState;
import com.hospital.window.VaultManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Master BlockEntity for the CENTER block of a 1x3 wooden pallet.
 * Zero idle ticking — only stores client animation timers and ResetRegistry registration.
 */
public class PalletBlockEntity extends BlockEntity implements Resettable {
	// Client-side transient animation state
	public transient long dropAnimStartTick = -1L;
	public transient int dropAnimTotalTicks = 5;
	public transient int breakShakeTicks = 0;
	private final net.minecraft.world.phys.AABB renderBounds;

	public PalletBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.PALLET_BLOCK_ENTITY, pos, state);
		this.renderBounds = new net.minecraft.world.phys.AABB(
				pos.getX() - 1.6, pos.getY() - 0.1, pos.getZ() - 1.6,
				pos.getX() + 2.6, pos.getY() + 2.9, pos.getZ() + 2.6
		);
	}

	public net.minecraft.world.phys.AABB getRenderBounds() {
		return this.renderBounds;
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		if (!level.isClientSide() && HospitalMod.getMatchManager() != null) {
			HospitalMod.getMatchManager().getResetRegistry().register(this);
		}
	}

	@Override
	public void setRemoved() {
		super.setRemoved();
		if (this.level != null && !this.level.isClientSide() && HospitalMod.getMatchManager() != null) {
			HospitalMod.getMatchManager().getResetRegistry().unregister(getResetId());
			PalletManager.onPalletRemoved(this.worldPosition);
			VaultManager.onObstacleRemoved(this.worldPosition);
		}
	}

	@Override
	public String getResetId() {
		return "pallet:" + this.worldPosition.toShortString();
	}

	@Override
	public void resetForNewMatch(MinecraftServer server) {
		if (this.level == null || this.level.isClientSide() || !this.level.isLoaded(this.worldPosition)) {
			return;
		}
		BlockState self = this.level.getBlockState(this.worldPosition);
		if (self.getBlock() instanceof PalletBlock) {
			Direction facing = self.getValue(PalletBlock.FACING);
			PalletBlock.setAllPartsState(this.level, this.worldPosition, facing, PalletState.UPRIGHT);
		}
	}

	public void triggerClientDropAnim(long gameTime, int durationTicks) {
		this.dropAnimStartTick = gameTime;
		this.dropAnimTotalTicks = Math.max(1, durationTicks);
	}
}
