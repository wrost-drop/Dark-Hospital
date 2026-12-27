package com.hospital.block;

import com.hospital.block.ElevatorReaderBlock.ElevatorSideProp;
import com.hospital.escape.elevator.ElevatorManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Automated steel elevator cabin door (controlled exclusively by ElevatorManager).
 */
public class ElevatorDoorBlock extends Block {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final EnumProperty<ElevatorSideProp> SIDE = EnumProperty.create("side", ElevatorSideProp.class);
	public static final BooleanProperty IS_F2 = BooleanProperty.create("is_f2");
	public static final BooleanProperty OPEN = BooleanProperty.create("open");

	private static final VoxelShape CLOSED_NORTH = Block.box(0, 0, 5.5, 16, 16, 10.5);
	private static final VoxelShape CLOSED_EAST = HospitalDecorPropBlock.rotateY(CLOSED_NORTH, 1);
	private static final VoxelShape OPEN_NORTH = Shapes.or(
			Block.box(0, 0, 5.5, 2.2, 16, 10.5),
			Block.box(13.8, 0, 5.5, 16, 16, 10.5),
			Block.box(0, 14, 5.5, 16, 16, 10.5));
	private static final VoxelShape OPEN_EAST = HospitalDecorPropBlock.rotateY(OPEN_NORTH, 1);

	public ElevatorDoorBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any()
				.setValue(FACING, Direction.NORTH)
				.setValue(SIDE, ElevatorSideProp.WEST)
				.setValue(IS_F2, true)
				.setValue(OPEN, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, SIDE, IS_F2, OPEN);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return this.defaultBlockState()
				.setValue(FACING, ctx.getHorizontalDirection().getOpposite())
				.setValue(IS_F2, ctx.getClickedPos().getY() >= 15);
	}

	@Override
	public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!level.isClientSide && level instanceof ServerLevel sl) {
			ElevatorManager.registerDoor(sl, pos, state.getValue(SIDE).toSide(), state.getValue(IS_F2));
		}
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
		if (!level.isClientSide && !state.is(newState.getBlock())) {
			ElevatorManager.unregisterDoor(pos);
		}
		super.onRemove(state, level, pos, newState, movedByPiston);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		Direction f = state.getValue(FACING);
		boolean eastWest = (f == Direction.EAST || f == Direction.WEST);
		if (state.getValue(OPEN)) {
			return eastWest ? OPEN_EAST : OPEN_NORTH;
		}
		return eastWest ? CLOSED_EAST : CLOSED_NORTH;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (state.getValue(OPEN)) {
			return Shapes.empty();
		}
		Direction f = state.getValue(FACING);
		return (f == Direction.EAST || f == Direction.WEST) ? CLOSED_EAST : CLOSED_NORTH;
	}
}
