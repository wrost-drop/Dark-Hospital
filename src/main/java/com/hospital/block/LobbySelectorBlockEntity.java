package com.hospital.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Passive BlockEntity for LobbySelectorBlock (zero server ticking).
 */
public class LobbySelectorBlockEntity extends BlockEntity {
	private final AABB renderBounds;

	public LobbySelectorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.LOBBY_SELECTOR_BLOCK_ENTITY, pos, state);
		this.renderBounds = new AABB(
				pos.getX() - 1.2, pos.getY() - 0.5, pos.getZ() - 1.2,
				pos.getX() + 2.2, pos.getY() + 1.8, pos.getZ() + 2.2
		);
	}

	public AABB getRenderBounds() {
		return this.renderBounds;
	}
}
