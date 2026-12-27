package com.hospital.block;

import com.hospital.HospitalMod;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Transparent floating-text selector block for the Lobby:
 * - KILLER mode: < Random > / < PlayerName >
 * - SURVIVOR_COUNT mode: < 2..6 >
 * RMB cycles +1; non-sneaking LMB cycles -1 (intercepted in AttackBlockCallback).
 * Shift + LMB breaks/removes normally in Creative.
 */
public class LobbySelectorBlock extends HorizontalDirectionalBlock implements EntityBlock {
	public enum Mode {
		KILLER,
		SURVIVOR_COUNT
	}

	public static final MapCodec<LobbySelectorBlock> CODEC_KILLER =
			simpleCodec(props -> new LobbySelectorBlock(props, Mode.KILLER));
	public static final MapCodec<LobbySelectorBlock> CODEC_SURVIVOR_COUNT =
			simpleCodec(props -> new LobbySelectorBlock(props, Mode.SURVIVOR_COUNT));

	private static final VoxelShape SHAPE = Block.box(0, 2, 0, 16, 14, 16);
	private final Mode mode;

	public LobbySelectorBlock(Properties properties, Mode mode) {
		super(properties);
		this.mode = mode;
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	public Mode getMode() {
		return this.mode;
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return this.mode == Mode.KILLER ? CODEC_KILLER : CODEC_SURVIVOR_COUNT;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Nullable
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	public void cycle(ServerPlayer player, int delta) {
		if (this.mode == Mode.KILLER) {
			HospitalMod.getMatchManager().cycleSelectedDoctor(player, delta);
		} else {
			HospitalMod.getMatchManager().cycleMaxSurvivors(player, delta);
		}
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide && player instanceof ServerPlayer sp) {
			cycle(sp, 1);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Nullable
	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new LobbySelectorBlockEntity(pos, state);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.ENTITYBLOCK_ANIMATED;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}
}
