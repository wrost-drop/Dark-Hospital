package com.hospital.block;

import com.hospital.pallet.PalletManager;
import com.hospital.pallet.PalletPart;
import com.hospital.pallet.PalletState;
import com.hospital.window.VaultManager;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 1-block-thick, 3-block-long Dead by Daylight wooden pallet multiblock.
 * CENTER part owns PalletBlockEntity (zero idle server ticking).
 * - UPRIGHT: LEFT & CENTER are walk-through; RIGHT has a slim outer-edge slab.
 * - DROPPED: solid 1.0x1.5-tall anti-jump collision on all 3 blocks (bypassed smoothly while vaulting).
 * - BROKEN: walk-through flat floor debris.
 */
public class PalletBlock extends HorizontalDirectionalBlock implements EntityBlock {
	public static final MapCodec<PalletBlock> CODEC = simpleCodec(PalletBlock::new);
	public static final EnumProperty<PalletPart> PART = EnumProperty.create("part", PalletPart.class);
	public static final EnumProperty<PalletState> STATE = EnumProperty.create("state", PalletState.class);

	private static final VoxelShape FLAT_DEBRIS = box(0, 0, 0, 16, 2, 16);
	private static final VoxelShape DROPPED_OUTLINE = box(0, 0, 0, 16, 16, 16);
	private static final VoxelShape DROPPED_COLLISION = box(0, 0, 0, 16, 24, 16);

	private static final VoxelShape UPRIGHT_EDGE_EAST = box(12, 0, 0, 16, 16, 16);
	private static final VoxelShape UPRIGHT_EDGE_WEST = box(0, 0, 0, 4, 16, 16);
	private static final VoxelShape UPRIGHT_EDGE_SOUTH = box(0, 0, 12, 16, 16, 16);
	private static final VoxelShape UPRIGHT_EDGE_NORTH = box(0, 0, 0, 16, 16, 4);

	public PalletBlock(Properties properties) {
		super(properties);
		registerDefaultState(this.stateDefinition.any()
				.setValue(FACING, Direction.NORTH)
				.setValue(PART, PalletPart.CENTER)
				.setValue(STATE, PalletState.UPRIGHT));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART, STATE);
	}

	public static BlockPos getLeftPos(BlockPos centerPos, Direction facing) {
		return centerPos.relative(facing.getCounterClockWise());
	}

	public static BlockPos getRightPos(BlockPos centerPos, Direction facing) {
		return centerPos.relative(facing.getClockWise());
	}

	public static BlockPos getMasterPos(BlockPos pos, BlockState state) {
		Direction facing = state.getValue(FACING);
		return switch (state.getValue(PART)) {
			case CENTER -> pos;
			case LEFT -> pos.relative(facing.getClockWise());
			case RIGHT -> pos.relative(facing.getCounterClockWise());
		};
	}

	public static void setAllPartsState(Level level, BlockPos centerPos, Direction facing, PalletState newState) {
		BlockPos[] parts = {
				getLeftPos(centerPos, facing),
				centerPos,
				getRightPos(centerPos, facing)
		};
		for (BlockPos p : parts) {
			if (!level.isLoaded(p)) {
				continue;
			}
			BlockState current = level.getBlockState(p);
			if (current.getBlock() instanceof PalletBlock && current.getValue(STATE) != newState) {
				level.setBlock(p, current.setValue(STATE, newState), Block.UPDATE_ALL);
			}
		}
	}

	@Nullable
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction facing = context.getHorizontalDirection().getOpposite();
		BlockPos centerPos = context.getClickedPos();
		BlockPos leftPos = getLeftPos(centerPos, facing);
		BlockPos rightPos = getRightPos(centerPos, facing);
		Level level = context.getLevel();
		if (level.getWorldBorder().isWithinBounds(leftPos)
				&& level.getWorldBorder().isWithinBounds(rightPos)
				&& level.getBlockState(leftPos).canBeReplaced(context)
				&& level.getBlockState(rightPos).canBeReplaced(context)) {
			return defaultBlockState()
					.setValue(FACING, facing)
					.setValue(PART, PalletPart.CENTER)
					.setValue(STATE, PalletState.UPRIGHT);
		}
		return null;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (!level.isClientSide() && state.getValue(PART) == PalletPart.CENTER) {
			Direction facing = state.getValue(FACING);
			level.setBlock(getLeftPos(pos, facing), state.setValue(PART, PalletPart.LEFT), Block.UPDATE_ALL);
			level.setBlock(getRightPos(pos, facing), state.setValue(PART, PalletPart.RIGHT), Block.UPDATE_ALL);
		}
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide()) {
			BlockPos centerPos = getMasterPos(pos, state);
			Direction facing = state.getValue(FACING);
			removeOtherParts(level, centerPos, pos, facing, player);
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
		if (!state.is(newState.getBlock()) && !level.isClientSide()) {
			BlockPos centerPos = getMasterPos(pos, state);
			Direction facing = state.getValue(FACING);
			removeOtherParts(level, centerPos, pos, facing, null);
			if (state.getValue(PART) == PalletPart.CENTER) {
				PalletManager.onPalletRemoved(level, centerPos);
				VaultManager.onObstacleRemoved(centerPos);
			}
		}
		super.onRemove(state, level, pos, newState, movedByPiston);
	}

	private void removeOtherParts(Level level, BlockPos centerPos, BlockPos destroyedPos, Direction facing, @Nullable Player player) {
		BlockPos[] parts = {
				getLeftPos(centerPos, facing),
				centerPos,
				getRightPos(centerPos, facing)
		};
		for (BlockPos p : parts) {
			if (p.equals(destroyedPos)) {
				continue;
			}
			BlockState partner = level.getBlockState(p);
			if (partner.is(this)) {
				level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
				if (player != null) {
					level.levelEvent(player, 2001, p, Block.getId(partner));
				}
			}
		}
	}

	private static VoxelShape uprightEdgeShape(Direction facing) {
		return switch (facing.getClockWise()) {
			case EAST -> UPRIGHT_EDGE_EAST;
			case WEST -> UPRIGHT_EDGE_WEST;
			case SOUTH -> UPRIGHT_EDGE_SOUTH;
			case NORTH -> UPRIGHT_EDGE_NORTH;
			default -> UPRIGHT_EDGE_EAST;
		};
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(STATE)) {
			case UPRIGHT -> state.getValue(PART) == PalletPart.RIGHT
					? uprightEdgeShape(state.getValue(FACING))
					: FLAT_DEBRIS;
			case DROPPED -> DROPPED_OUTLINE;
			case BROKEN -> FLAT_DEBRIS;
		};
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(STATE)) {
			case UPRIGHT -> state.getValue(PART) == PalletPart.RIGHT
					? uprightEdgeShape(state.getValue(FACING))
					: Shapes.empty();
			case DROPPED -> {
				if (context instanceof EntityCollisionContext ecc && ecc.getEntity() instanceof Player player) {
					if (VaultManager.isPlayerVaulting(player.getUUID(), player.level().isClientSide())) {
						yield Shapes.empty();
					}
				}
				yield DROPPED_COLLISION;
			}
			case BROKEN -> Shapes.empty();
		};
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Nullable
	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(PART) == PalletPart.CENTER ? new PalletBlockEntity(pos, state) : null;
	}
}
