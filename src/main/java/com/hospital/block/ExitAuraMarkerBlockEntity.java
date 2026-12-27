package com.hospital.block;

import com.hospital.HospitalMod;
import com.hospital.aura.ExitAuraRegistry;
import com.hospital.aura.ExitStatus;
import com.hospital.aura.ExitType;
import com.hospital.core.Resettable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Passive BlockEntity for ExitAuraMarkerBlock. Zero idle ticking.
 */
public class ExitAuraMarkerBlockEntity extends BlockEntity implements Resettable {
	private final String resetId;

	public ExitAuraMarkerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.EXIT_AURA_MARKER_BLOCK_ENTITY, pos, state);
		this.resetId = "exit_marker:" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
			HospitalMod.getMatchManager().getResetRegistry().register(this);
			ExitType type = this.getBlockState().hasProperty(ExitAuraMarkerBlock.EXIT_TYPE)
					? this.getBlockState().getValue(ExitAuraMarkerBlock.EXIT_TYPE)
					: ExitType.ELEVATOR_WEST;
			ExitAuraRegistry.registerMarker(serverLevel, this.worldPosition, type);
		}
	}

	@Override
	public void setRemoved() {
		if (this.level != null && !this.level.isClientSide && this.level instanceof ServerLevel serverLevel) {
			HospitalMod.getMatchManager().getResetRegistry().unregister(this.resetId);
			ExitAuraRegistry.unregisterMarker(serverLevel.getServer(), this.worldPosition);
		}
		super.setRemoved();
	}

	@Override
	public String getResetId() {
		return this.resetId;
	}

	@Override
	public void resetForNewMatch(MinecraftServer server) {
		ExitAuraRegistry.setStatus(server, this.worldPosition, ExitStatus.INACTIVE);
	}
}
