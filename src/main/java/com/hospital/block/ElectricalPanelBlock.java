package com.hospital.block;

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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Electrical panel block (T1 Fuse in Basement Electrical Room, T2 Circuit Board on Roof).
 * Instant RMB insertion; restoring both plays global POWER_RESTORED sound only.
 */
public class ElectricalPanelBlock extends Block {
	public enum PanelType implements StringRepresentable {
		FUSE("fuse"),
		CIRCUIT_BOARD("circuit_board");

		private final String name;

		PanelType(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return this.name;
		}
	}

	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final EnumProperty<PanelType> PANEL_TYPE = EnumProperty.create("panel_type", PanelType.class);
	public static final BooleanProperty ACTIVATED = BooleanProperty.create("activated");

	private static final VoxelShape NORTH_SHAPE = Block.box(1.0, 0.0, 9.5, 15.0, 16.0, 16.0);
	private static final VoxelShape EAST_SHAPE = HospitalDecorPropBlock.rotateY(NORTH_SHAPE, 1);
	private static final VoxelShape SOUTH_SHAPE = HospitalDecorPropBlock.rotateY(NORTH_SHAPE, 2);
	private static final VoxelShape WEST_SHAPE = HospitalDecorPropBlock.rotateY(NORTH_SHAPE, 3);

	public ElectricalPanelBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any()
				.setValue(FACING, Direction.NORTH)
				.setValue(PANEL_TYPE, PanelType.FUSE)
				.setValue(ACTIVATED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PANEL_TYPE, ACTIVATED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!level.isClientSide && level instanceof ServerLevel sl) {
			ElevatorManager.registerPanel(sl, pos);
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
		return getShape(state, level, pos, context);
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
			ElevatorManager.registerPanel(sl, pos);
			boolean isFuse = state.getValue(PANEL_TYPE) == PanelType.FUSE;
			if (ElevatorManager.handleElectricalPanelUse(sp, sl, pos, isFuse)) {
				boolean active = isFuse
						? ElevatorManager.getStateMachine().isFuseInserted()
						: ElevatorManager.getStateMachine().isBoardInserted();
				if (active && !state.getValue(ACTIVATED)) {
					sl.setBlock(pos, state.setValue(ACTIVATED, true), Block.UPDATE_ALL);
				}
			}
		}
		return InteractionResult.CONSUME;
	}
}
