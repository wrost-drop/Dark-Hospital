package com.hospital.block;

import com.hospital.escape.sewer.SewerManager;
import com.hospital.escape.sewer.SewerStateMachine.Stage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Sewer Escape barrier block (B1 Boards [Crowbar] -> B2 Metal Bar [Wire Cutters] -> B3 Hatch [Screwdriver]).
 * Controlled via ClientObjectiveController RMB hold (2.0s) and SewerManager.
 */
public class SewerBarrierBlock extends Block {
	public enum StageProp implements StringRepresentable {
		BOARDS("boards", Stage.BOARDS),
		METAL_BAR("metal_bar", Stage.METAL_BAR),
		HATCH("hatch", Stage.HATCH);

		private final String name;
		private final Stage stage;

		StageProp(String name, Stage stage) {
			this.name = name;
			this.stage = stage;
		}

		@Override
		public String getSerializedName() {
			return this.name;
		}

		public Stage toStage() {
			return this.stage;
		}
	}

	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final EnumProperty<StageProp> STAGE = EnumProperty.create("stage", StageProp.class);
	public static final BooleanProperty CLEARED = BooleanProperty.create("cleared");
	public static final BooleanProperty CENTER = BooleanProperty.create("center");

	public SewerBarrierBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any()
				.setValue(FACING, Direction.EAST)
				.setValue(STAGE, StageProp.BOARDS)
				.setValue(CLEARED, false)
				.setValue(CENTER, true));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, STAGE, CLEARED, CENTER);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return this.defaultBlockState()
				.setValue(FACING, ctx.getHorizontalDirection().getOpposite())
				.setValue(CENTER, true);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return state.getValue(CENTER) ? RenderShape.MODEL : RenderShape.INVISIBLE;
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
		return state.getValue(CLEARED) || !state.getValue(CENTER);
	}

	@Override
	protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
		return 0;
	}

	@Override
	protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
		return 1.0f;
	}

	@Override
	public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!level.isClientSide && level instanceof ServerLevel sl) {
			SewerManager.registerBarrier(sl, pos, state.getValue(STAGE).toStage(), state.getValue(CENTER));
		}
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
		if (!level.isClientSide && !state.is(newState.getBlock())) {
			SewerManager.unregisterBarrier(pos);
		}
		super.onRemove(state, level, pos, newState, movedByPiston);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(CLEARED) ? Shapes.empty() : Shapes.block();
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(CLEARED) ? Shapes.empty() : Shapes.block();
	}
}
