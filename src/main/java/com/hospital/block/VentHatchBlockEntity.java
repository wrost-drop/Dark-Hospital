package com.hospital.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Passive BlockEntity storing one-way F2->F1 vent exit coordinates. Zero idle ticking.
 */
public class VentHatchBlockEntity extends BlockEntity {
	private String ventId = "vent";
	private int exitX;
	private int exitY;
	private int exitZ;
	private boolean hasExit = false;
	private float exitYaw = 0.0f;

	public VentHatchBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.VENT_HATCH_BLOCK_ENTITY, pos, state);
	}

	public String getVentId() {
		return this.ventId;
	}

	public BlockPos getExitPos() {
		return this.hasExit ? new BlockPos(this.exitX, this.exitY, this.exitZ) : null;
	}

	public float getExitYaw() {
		return this.exitYaw;
	}

	public void setExit(String ventId, BlockPos exitPos, float exitYaw) {
		this.ventId = ventId == null ? "vent" : ventId;
		this.exitX = exitPos.getX();
		this.exitY = exitPos.getY();
		this.exitZ = exitPos.getZ();
		this.hasExit = true;
		this.exitYaw = exitYaw;
		setChanged();
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putString("VentId", this.ventId);
		tag.putBoolean("HasExit", this.hasExit);
		tag.putInt("ExitX", this.exitX);
		tag.putInt("ExitY", this.exitY);
		tag.putInt("ExitZ", this.exitZ);
		tag.putFloat("ExitYaw", this.exitYaw);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		this.ventId = tag.getString("VentId");
		this.hasExit = tag.getBoolean("HasExit");
		this.exitX = tag.getInt("ExitX");
		this.exitY = tag.getInt("ExitY");
		this.exitZ = tag.getInt("ExitZ");
		this.exitYaw = tag.getFloat("ExitYaw");
	}
}
