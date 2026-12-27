package com.hospital.block;

import com.hospital.HospitalMod;
import com.hospital.aura.ExitAuraRegistry;
import com.hospital.aura.ExitType;
import com.hospital.core.MatchState;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Placeable Phase 4 marker block for Doctor map-wide red exit auras.
 * Shift + RMB outside ACTIVE match cycles EXIT_TYPE:
 * ELEVATOR_WEST -> ELEVATOR_EAST -> HELICOPTER -> SEWER.
 */
public class ExitAuraMarkerBlock extends BaseEntityBlock {
	public static final MapCodec<ExitAuraMarkerBlock> CODEC = simpleCodec(ExitAuraMarkerBlock::new);
	public static final EnumProperty<ExitType> EXIT_TYPE = EnumProperty.create("exit_type", ExitType.class);
	public static final BooleanProperty MATCH_HIDDEN = BooleanProperty.create("match_hidden");
	private static final VoxelShape OUTLINE_SHAPE = Block.box(1, 0, 1, 15, 2, 15);

	public ExitAuraMarkerBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any()
				.setValue(EXIT_TYPE, ExitType.ELEVATOR_WEST)
				.setValue(MATCH_HIDDEN, false));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(EXIT_TYPE, MATCH_HIDDEN);
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return state.getValue(MATCH_HIDDEN) ? RenderShape.INVISIBLE : RenderShape.MODEL;
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return OUTLINE_SHAPE;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ExitAuraMarkerBlockEntity(pos, state);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player.isSpectator() || !player.isShiftKeyDown()) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide) {
			return InteractionResult.SUCCESS;
		}
		if (HospitalMod.getMatchManager().getState() == MatchState.ACTIVE) {
			return InteractionResult.PASS;
		}
		ExitType next = state.getValue(EXIT_TYPE).next();
		level.setBlock(pos, state.setValue(EXIT_TYPE, next), Block.UPDATE_ALL);
		if (level instanceof ServerLevel serverLevel) {
			ExitAuraRegistry.updateType(serverLevel, pos, next);
		}
		if (player instanceof ServerPlayer sp) {
			sp.displayClientMessage(
					Component.translatable("hospital.exit.marker_set", Component.translatable(next.getTranslationKey())),
					true
			);
		}
		return InteractionResult.CONSUME;
	}
}
