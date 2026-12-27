package com.hospital.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Passive BlockEntity on CENTER part of LobbyPlayButtonBlock (zero server ticking).
 * Caches frustum-culling bounds for the 3x1 button panel.
 */
public class LobbyPlayButtonBlockEntity extends BlockEntity {
	private final AABB renderBounds;

	public LobbyPlayButtonBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.LOBBY_PLAY_BUTTON_BLOCK_ENTITY, pos, state);
		this.renderBounds = new AABB(
				pos.getX() - 1.6, pos.getY() - 0.1, pos.getZ() - 1.6,
				pos.getX() + 2.6, pos.getY() + 1.2, pos.getZ() + 2.6
		);
	}

	public AABB getRenderBounds() {
		return this.renderBounds;
	}
}
