package com.hospital.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Passive BlockEntity for LobbyConfigButtonBlock (zero server ticking).
 */
public class LobbyConfigButtonBlockEntity extends BlockEntity {
	private final AABB renderBounds;

	public LobbyConfigButtonBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.LOBBY_CONFIG_BUTTON_BLOCK_ENTITY, pos, state);
		this.renderBounds = new AABB(
				pos.getX() - 0.2, pos.getY() - 0.1, pos.getZ() - 0.2,
				pos.getX() + 1.2, pos.getY() + 1.1, pos.getZ() + 1.2
		);
	}

	public AABB getRenderBounds() {
		return this.renderBounds;
	}
}
