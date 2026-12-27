package com.hospital.block;

import com.hospital.HospitalMod;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Placeable zero-tick, zero-BlockEntity player spawn marker block:
 * - LOBBY: where players spawn on join and after match end / stop.
 * - GAME: candidate match spawns (automatically grouped F1 vs F2 by FloorDetector).
 * Automatically hidden during ACTIVE matches (MATCH_HIDDEN = true).
 */
public class PlayerSpawnMarkerBlock extends HorizontalDirectionalBlock {
	public enum MarkerKind {
		LOBBY,
		GAME
	}

	public static final MapCodec<PlayerSpawnMarkerBlock> CODEC_LOBBY =
			simpleCodec(props -> new PlayerSpawnMarkerBlock(props, MarkerKind.LOBBY));
	public static final MapCodec<PlayerSpawnMarkerBlock> CODEC_GAME =
			simpleCodec(props -> new PlayerSpawnMarkerBlock(props, MarkerKind.GAME));

	public static final BooleanProperty MATCH_HIDDEN = BooleanProperty.create("match_hidden");
	private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 1.5, 14);
	private final MarkerKind kind;

	public PlayerSpawnMarkerBlock(Properties properties, MarkerKind kind) {
		super(properties);
		this.kind = kind;
		this.registerDefaultState(this.stateDefinition.any()
				.setValue(FACING, Direction.NORTH)
				.setValue(MATCH_HIDDEN, false));
	}

	public MarkerKind getKind() {
		return this.kind;
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return this.kind == MarkerKind.LOBBY ? CODEC_LOBBY : CODEC_GAME;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, MATCH_HIDDEN);
	}

	@Nullable
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return state.getValue(MATCH_HIDDEN) ? RenderShape.INVISIBLE : RenderShape.MODEL;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(MATCH_HIDDEN) ? Shapes.empty() : SHAPE;
	}

	@Override
	public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!level.isClientSide && !oldState.is(this) && level instanceof ServerLevel sl) {
			HospitalMod.getMatchManager().registerSpawnMarker(sl, pos, state);
		}
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
		if (!level.isClientSide && !newState.is(this)) {
			HospitalMod.getMatchManager().unregisterSpawnMarker(pos);
		}
		super.onRemove(state, level, pos, newState, movedByPiston);
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}
}
