package com.hospital.block;

import com.hospital.HospitalMod;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 3x1 horizontal wall-mounted emerald PLAY button multiblock for the closed Lobby.
 * CENTER owns LobbyPlayButtonBlockEntity (zero server ticking).
 * Clicking any of the 3 parts requests the 3-second non-cancellable match countdown (OP >= 2).
 */
public class LobbyPlayButtonBlock extends HorizontalDirectionalBlock implements EntityBlock {
	public enum Part implements StringRepresentable {
		LEFT("left"),
		CENTER("center"),
		RIGHT("right");

		private final String name;

		Part(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return this.name;
		}
	}

	public static final MapCodec<LobbyPlayButtonBlock> CODEC = simpleCodec(LobbyPlayButtonBlock::new);
	public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

	// Slim panel mounted against the wall behind FACING
	private static final VoxelShape SHAPE_NORTH = Block.box(0, 2, 12, 16, 14, 16);
	private static final VoxelShape SHAPE_SOUTH = Block.box(0, 2, 0, 16, 14, 4);
	private static final VoxelShape SHAPE_WEST = Block.box(12, 2, 0, 16, 14, 16);
	private static final VoxelShape SHAPE_EAST = Block.box(0, 2, 0, 4, 14, 16);

	public LobbyPlayButtonBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any()
				.setValue(FACING, Direction.NORTH)
				.setValue(PART, Part.CENTER));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART);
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

	@Nullable
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction facing = context.getHorizontalDirection().getOpposite();
		BlockPos center = context.getClickedPos();
		BlockPos left = getLeftPos(center, facing);
		BlockPos right = getRightPos(center, facing);
		Level level = context.getLevel();
		if (!level.getWorldBorder().isWithinBounds(left) || !level.getWorldBorder().isWithinBounds(right)) {
			return null;
		}
		if (!level.getBlockState(left).canBeReplaced(context) || !level.getBlockState(right).canBeReplaced(context)) {
			return null;
		}
		return this.defaultBlockState().setValue(FACING, facing).setValue(PART, Part.CENTER);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (!level.isClientSide && state.getValue(PART) == Part.CENTER) {
			Direction facing = state.getValue(FACING);
			level.setBlock(getLeftPos(pos, facing), state.setValue(PART, Part.LEFT), Block.UPDATE_ALL);
			level.setBlock(getRightPos(pos, facing), state.setValue(PART, Part.RIGHT), Block.UPDATE_ALL);
		}
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide) {
			Direction facing = state.getValue(FACING);
			BlockPos center = getMasterPos(pos, state);
			for (BlockPos p : new BlockPos[]{getLeftPos(center, facing), center, getRightPos(center, facing)}) {
				if (!p.equals(pos) && level.getBlockState(p).getBlock() instanceof LobbyPlayButtonBlock) {
					level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
				}
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide && player instanceof ServerPlayer sp) {
			HospitalMod.getMatchManager().requestStartCountdown(sp);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Nullable
	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(PART) == Part.CENTER ? new LobbyPlayButtonBlockEntity(pos, state) : null;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.ENTITYBLOCK_ANIMATED;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(FACING)) {
			case SOUTH -> SHAPE_SOUTH;
			case WEST -> SHAPE_WEST;
			case EAST -> SHAPE_EAST;
			default -> SHAPE_NORTH;
		};
	}
}
