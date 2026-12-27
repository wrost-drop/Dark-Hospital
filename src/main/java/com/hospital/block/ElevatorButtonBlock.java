package com.hospital.block;

import com.hospital.block.ElevatorReaderBlock.ElevatorSideProp;
import com.hospital.escape.elevator.ElevatorManager;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Exterior call or interior Go Up / Go Down elevator button.
 */
public class ElevatorButtonBlock extends Block {
	public enum Location implements StringRepresentable {
		EXT_F2("ext_f2", true, false),
		EXT_B1("ext_b1", false, false),
		CABIN_F2("cabin_f2", true, true),
		CABIN_B1("cabin_b1", false, true);

		private final String name;
		private final boolean f2;
		private final boolean interior;

		Location(String name, boolean f2, boolean interior) {
			this.name = name;
			this.f2 = f2;
			this.interior = interior;
		}

		@Override
		public String getSerializedName() {
			return this.name;
		}

		public boolean isF2() {
			return this.f2;
		}

		public boolean isInterior() {
			return this.interior;
		}
	}

	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final EnumProperty<ElevatorSideProp> SIDE = EnumProperty.create("side", ElevatorSideProp.class);
	public static final EnumProperty<Location> LOCATION = EnumProperty.create("location", Location.class);

	private static final VoxelShape NORTH_SHAPE = Block.box(4.5, 3.5, 13.0, 11.5, 12.5, 16.0);
	private static final VoxelShape EAST_SHAPE = HospitalDecorPropBlock.rotateY(NORTH_SHAPE, 1);
	private static final VoxelShape SOUTH_SHAPE = HospitalDecorPropBlock.rotateY(NORTH_SHAPE, 2);
	private static final VoxelShape WEST_SHAPE = HospitalDecorPropBlock.rotateY(NORTH_SHAPE, 3);

	public ElevatorButtonBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any()
				.setValue(FACING, Direction.NORTH)
				.setValue(SIDE, ElevatorSideProp.WEST)
				.setValue(LOCATION, Location.EXT_F2));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, SIDE, LOCATION);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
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
			Location loc = state.getValue(LOCATION);
			ElevatorManager.handleButtonUse(sp, sl, pos, state.getValue(SIDE).toSide(), loc.isF2(), loc.isInterior());
		}
		return InteractionResult.CONSUME;
	}
}
