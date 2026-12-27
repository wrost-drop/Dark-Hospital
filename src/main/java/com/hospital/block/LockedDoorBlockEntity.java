package com.hospital.block;

import com.hospital.door.LockedDoorManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Passive BlockEntity storing a door's lock groupId (roomId, "ZONE_BASEMENT", or "ZONE_ROOF").
 */
public class LockedDoorBlockEntity extends BlockEntity {
	private static final String GROUP_KEY = "GroupId";
	private String groupId = "";

	public LockedDoorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.LOCKED_DOOR_BLOCK_ENTITY, pos, state);
	}

	public String getGroupId() {
		return this.groupId;
	}

	public void setGroupId(String groupId) {
		this.groupId = groupId == null ? "" : groupId;
		setChanged();
		if (this.level instanceof ServerLevel sl) {
			LockedDoorManager.registerDoor(sl, this.worldPosition, this.groupId);
		}
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		if (!level.isClientSide && level instanceof ServerLevel sl) {
			LockedDoorManager.registerDoor(sl, this.worldPosition, this.groupId);
		}
	}

	@Override
	public void setRemoved() {
		if (this.level != null && !this.level.isClientSide) {
			LockedDoorManager.unregisterDoor(this.worldPosition);
		}
		super.setRemoved();
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putString(GROUP_KEY, this.groupId);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		this.groupId = tag.getString(GROUP_KEY);
		if (this.level instanceof ServerLevel sl) {
			LockedDoorManager.registerDoor(sl, this.worldPosition, this.groupId);
		}
	}
}
