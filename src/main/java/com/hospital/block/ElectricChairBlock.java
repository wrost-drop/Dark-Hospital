package com.hospital.block;

import com.hospital.chair.ChairOccupancy;
import com.hospital.chair.ChairPart;
import com.hospital.chair.ElectricChairManager;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 1x2x1 multiblock Electric Chair (BASE owns ElectricChairBlockEntity, TOP is partner).
 * Rendered by ElectricChairBlockEntityRenderer; zero idle ticking.
 */
public class ElectricChairBlock extends HorizontalDirectionalBlock implements EntityBlock {
	public static final MapCodec<ElectricChairBlock> CODEC = simpleCodec(ElectricChairBlock::new);
	public static final EnumProperty<ChairPart> PART = EnumProperty.create("part", ChairPart.class);
	public static final EnumProperty<ChairOccupancy> OCCUPANCY = EnumProperty.create("occupancy", ChairOccupancy.class);

	private static final VoxelShape BASE_SHAPE = Block.box(1.5, 0.0, 1.5, 14.5, 16.0, 14.5);
	private static final VoxelShape TOP_SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0);

	public ElectricChairBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any()
				.setValue(FACING, Direction.NORTH)
				.setValue(PART, ChairPart.BASE)
				.setValue(OCCUPANCY, ChairOccupancy.FREE));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART, OCCUPANCY);
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(PART) == ChairPart.BASE ? BASE_SHAPE : TOP_SHAPE;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (state.getValue(OCCUPANCY) == ChairOccupancy.OCCUPIED_ALIVE) {
			// Allow seated player to sit cleanly inside the chair seat without collision ejection
			return Shapes.empty();
		}
		return state.getValue(PART) == ChairPart.BASE ? Block.box(2.0, 0.0, 2.0, 14.0, 9.0, 14.0) : Shapes.empty();
	}

	public static BlockPos getBasePos(BlockPos pos, BlockState state) {
		return state.getValue(PART) == ChairPart.TOP ? pos.below() : pos;
	}

	public static void setOccupancy(Level level, BlockPos basePos, ChairOccupancy occupancy) {
		if (!level.isLoaded(basePos)) {
			return;
		}
		BlockState baseState = level.getBlockState(basePos);
		if (baseState.getBlock() instanceof ElectricChairBlock) {
			level.setBlock(basePos, baseState.setValue(OCCUPANCY, occupancy), Block.UPDATE_ALL);
		}
		BlockPos topPos = basePos.above();
		if (level.isLoaded(topPos)) {
			BlockState topState = level.getBlockState(topPos);
			if (topState.getBlock() instanceof ElectricChairBlock) {
				level.setBlock(topPos, topState.setValue(OCCUPANCY, occupancy), Block.UPDATE_ALL);
			}
		}
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		Level level = context.getLevel();
		BlockPos basePos = context.getClickedPos();
		BlockPos topPos = basePos.above();
		if (!level.getWorldBorder().isWithinBounds(basePos) || topPos.getY() >= level.getMaxBuildHeight()) {
			return null;
		}
		if (!level.getBlockState(topPos).canBeReplaced(context)) {
			return null;
		}
		Direction facing = context.getHorizontalDirection().getOpposite();
		return this.defaultBlockState()
				.setValue(FACING, facing)
				.setValue(PART, ChairPart.BASE)
				.setValue(OCCUPANCY, ChairOccupancy.FREE);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (!level.isClientSide && state.getValue(PART) == ChairPart.BASE) {
			BlockState topState = state.setValue(PART, ChairPart.TOP);
			level.setBlock(pos.above(), topState, Block.UPDATE_ALL);
		}
	}

	@Override
	public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		if (state.getValue(PART) == ChairPart.TOP) {
			BlockState below = level.getBlockState(pos.below());
			return below.getBlock() instanceof ElectricChairBlock && below.getValue(PART) == ChairPart.BASE;
		}
		return super.canSurvive(state, level, pos);
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide) {
			BlockPos partner = state.getValue(PART) == ChairPart.BASE ? pos.above() : pos.below();
			BlockState partnerState = level.getBlockState(partner);
			if (partnerState.is(this)) {
				level.removeBlock(partner, false);
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
		// Only tear down the multiblock partner when actually replaced by a different block,
		// NOT when updating OCCUPIED / CORPSE / DISSOLVING / FREE state.
		if (!state.is(newState.getBlock())) {
			if (!level.isClientSide) {
				BlockPos basePos = getBasePos(pos, state);
				ElectricChairManager.unregisterChair(basePos);
			}
			BlockPos partner = state.getValue(PART) == ChairPart.BASE ? pos.above() : pos.below();
			BlockState partnerState = level.getBlockState(partner);
			if (partnerState.is(this)) {
				level.removeBlock(partner, false);
			}
		}
		super.onRemove(state, level, pos, newState, movedByPiston);
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(PART) == ChairPart.BASE ? new ElectricChairBlockEntity(pos, state) : null;
	}
}
