package com.hospital.block;

import com.hospital.escape.elevator.ElevatorManager;
import com.hospital.escape.elevator.ElevatorStateMachine.Side;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Wall-mounted keycard reader next to West (LW) or East (LE) elevator.
 */
public class ElevatorReaderBlock extends Block {
	public enum ElevatorSideProp implements StringRepresentable {
		WEST("west", Side.WEST),
		EAST("east", Side.EAST);

		private final String name;
		private final Side side;

		ElevatorSideProp(String name, Side side) {
			this.name = name;
			this.side = side;
		}

		@Override
		public String getSerializedName() {
			return this.name;
		}

		public Side toSide() {
			return this.side;
		}
	}

	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final EnumProperty<ElevatorSideProp> SIDE = EnumProperty.create("side", ElevatorSideProp.class);
	public static final BooleanProperty UNLOCKED = BooleanProperty.create("unlocked");

	private static final VoxelShape NORTH_SHAPE = Block.box(4.0, 1.0, 12.0, 12.0, 13.5, 16.0);
	private static final VoxelShape EAST_SHAPE = HospitalDecorPropBlock.rotateY(NORTH_SHAPE, 1);
	private static final VoxelShape SOUTH_SHAPE = HospitalDecorPropBlock.rotateY(NORTH_SHAPE, 2);
	private static final VoxelShape WEST_SHAPE = HospitalDecorPropBlock.rotateY(NORTH_SHAPE, 3);

	public ElevatorReaderBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any()
				.setValue(FACING, Direction.NORTH)
				.setValue(SIDE, ElevatorSideProp.WEST)
				.setValue(UNLOCKED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, SIDE, UNLOCKED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!level.isClientSide && level instanceof ServerLevel sl) {
			ElevatorManager.registerReader(sl, pos);
		}
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(FACING)) {
			case EAST -> EAST_SHAPE;
			case SOUTH -> SOUTH_SHAPE;
			case WEST -> WEST_SHAPE;
			default -> NORTH_SHAPE;
		};
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected net.minecraft.world.ItemInteractionResult useItemOn(
			net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos,
			Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
		return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide) {
			return InteractionResult.SUCCESS;
		}
		if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
			ElevatorManager.registerReader(sl, pos);
			Side side = state.getValue(SIDE).toSide();
			ElevatorManager.handleReaderUse(sp, sl, pos, side);
			if (ElevatorManager.getStateMachine().unit(side).isUnlocked() && !state.getValue(UNLOCKED)) {
				sl.setBlock(pos, state.setValue(UNLOCKED, true), Block.UPDATE_ALL);
			}
		}
		return InteractionResult.CONSUME;
	}
}
