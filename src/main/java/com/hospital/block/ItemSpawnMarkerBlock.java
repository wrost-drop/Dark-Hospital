package com.hospital.block;

import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Placeable zero-tick spawn marker block for Phase 5 objective items.
 * Hidden automatically during ACTIVE matches (MATCH_HIDDEN = true).
 */
public class ItemSpawnMarkerBlock extends Block {
	public enum MarkerType implements StringRepresentable {
		OPEN_CORRIDOR("open_corridor"),
		ROOM_SPAWN("room_spawn"),
		FUEL_ANYWHERE("fuel_anywhere");

		private final String name;

		MarkerType(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return this.name;
		}
	}

	public static final EnumProperty<MarkerType> MARKER_TYPE = EnumProperty.create("marker_type", MarkerType.class);
	public static final BooleanProperty MATCH_HIDDEN = BooleanProperty.create("match_hidden");
	private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 1.5, 14);

	public ItemSpawnMarkerBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any()
				.setValue(MARKER_TYPE, MarkerType.OPEN_CORRIDOR)
				.setValue(MATCH_HIDDEN, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(MARKER_TYPE, MATCH_HIDDEN);
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return state.getValue(MATCH_HIDDEN) ? RenderShape.INVISIBLE : RenderShape.MODEL;
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(MATCH_HIDDEN) ? Shapes.empty() : SHAPE;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}
}
