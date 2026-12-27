package com.hospital.block;

import com.hospital.HospitalMod;
import com.hospital.core.MatchState;
import com.hospital.core.NotificationService;
import com.hospital.window.VaultManager;
import com.hospital.window.WindowPart;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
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
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 2-block-wide, 1-block-tall, 0.5-block-thick DbD vault window.
 * LEFT half is the master owning WindowBlockEntity (rendered dynamically with mimic texture,
 * yellow cloth, and per-player Entity lock bars).
 * Collision shape is 1.5 blocks tall as a safeguard against vanilla jumping.
 */
public class WindowBlock extends HorizontalDirectionalBlock implements EntityBlock {
	public static final MapCodec<WindowBlock> CODEC = simpleCodec(WindowBlock::new);
	public static final EnumProperty<WindowPart> PART = EnumProperty.create("part", WindowPart.class);

	// 0.5-block-thick (8/16) outline shapes
	private static final VoxelShape OUTLINE_NS = box(0, 0, 4, 16, 16, 12);
	private static final VoxelShape OUTLINE_EW = box(4, 0, 0, 12, 16, 16);

	// 0.5-block-thick x 1.5-block-tall collision shapes (blocks vanilla hopping)
	private static final VoxelShape COLLISION_NS = box(0, 0, 4, 16, 24, 12);
	private static final VoxelShape COLLISION_EW = box(4, 0, 0, 12, 24, 16);

	public WindowBlock(Properties properties) {
		super(properties);
		registerDefaultState(this.stateDefinition.any()
				.setValue(FACING, Direction.NORTH)
				.setValue(PART, WindowPart.LEFT));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART);
	}

	public static BlockPos getPartnerPos(BlockPos pos, BlockState state) {
		Direction facing = state.getValue(FACING);
		Direction right = facing.getClockWise();
		return state.getValue(PART) == WindowPart.LEFT ? pos.relative(right) : pos.relative(right.getOpposite());
	}

	public static BlockPos getMasterPos(BlockPos pos, BlockState state) {
		return state.getValue(PART) == WindowPart.LEFT ? pos : getPartnerPos(pos, state);
	}

	@Nullable
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction facing = context.getHorizontalDirection().getOpposite();
		BlockPos leftPos = context.getClickedPos();
		BlockPos rightPos = leftPos.relative(facing.getClockWise());
		Level level = context.getLevel();
		if (level.getWorldBorder().isWithinBounds(rightPos) && level.getBlockState(rightPos).canBeReplaced(context)) {
			return defaultBlockState().setValue(FACING, facing).setValue(PART, WindowPart.LEFT);
		}
		return null;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (!level.isClientSide() && state.getValue(PART) == WindowPart.LEFT) {
			BlockPos rightPos = getPartnerPos(pos, state);
			BlockState rightState = state.setValue(PART, WindowPart.RIGHT);
			level.setBlock(rightPos, rightState, Block.UPDATE_ALL);
		}
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide()) {
			BlockPos partnerPos = getPartnerPos(pos, state);
			BlockState partnerState = level.getBlockState(partnerPos);
			if (partnerState.is(this) && partnerState.getValue(PART) != state.getValue(PART)) {
				level.setBlock(partnerPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
				level.levelEvent(player, 2001, partnerPos, Block.getId(partnerState));
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
		if (!state.is(newState.getBlock()) && !level.isClientSide()) {
			BlockPos partnerPos = getPartnerPos(pos, state);
			BlockState partnerState = level.getBlockState(partnerPos);
			if (partnerState.is(this) && partnerState.getValue(PART) != state.getValue(PART)) {
				level.removeBlock(partnerPos, false);
			}
			if (state.getValue(PART) == WindowPart.LEFT) {
				VaultManager.onWindowRemoved(pos);
			}
		}
		super.onRemove(state, level, pos, newState, movedByPiston);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(FACING).getAxis() == Direction.Axis.Z ? OUTLINE_NS : OUTLINE_EW;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (context instanceof EntityCollisionContext ecc && ecc.getEntity() instanceof Player player) {
			if (VaultManager.isPlayerVaulting(player.getUUID(), player.level().isClientSide())) {
				return Shapes.empty();
			}
		}
		return state.getValue(FACING).getAxis() == Direction.Axis.Z ? COLLISION_NS : COLLISION_EW;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Nullable
	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(PART) == WindowPart.LEFT ? new WindowBlockEntity(pos, state) : null;
	}

	private boolean canEditMimic(Player player) {
		if (player.isCreative()) {
			return true;
		}
		if (HospitalMod.getMatchManager() != null && HospitalMod.getMatchManager().getState() == MatchState.LOBBY) {
			return true;
		}
		return false;
	}

	@Override
	protected ItemInteractionResult useItemOn(
			ItemStack stack,
			BlockState state,
			Level level,
			BlockPos pos,
			Player player,
			InteractionHand hand,
			BlockHitResult hitResult
	) {
		if (player.isSpectator() || !player.isShiftKeyDown() || hand != InteractionHand.MAIN_HAND) {
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) {
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (blockItem.getBlock() == this) {
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (level.isClientSide()) {
			return ItemInteractionResult.SUCCESS;
		}
		if (!canEditMimic(player)) {
			if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
				NotificationService.sendPrompt(sp, "hospital.window.mimic_blocked_active");
			}
			return ItemInteractionResult.CONSUME;
		}

		BlockState candidate = blockItem.getBlock().defaultBlockState();
		if (!candidate.isCollisionShapeFullBlock(level, pos)) {
			if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
				NotificationService.sendPrompt(sp, "hospital.window.mimic_not_full");
			}
			return ItemInteractionResult.CONSUME;
		}

		BlockPos masterPos = getMasterPos(pos, state);
		BlockEntity be = level.getBlockEntity(masterPos);
		if (be instanceof WindowBlockEntity windowBe) {
			windowBe.setMimicState(candidate);
			if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
				NotificationService.sendPrompt(sp, "hospital.window.mimic_set",
						candidate.getBlock().getName().getString());
			}
		}
		return ItemInteractionResult.CONSUME;
	}

	@Override
	protected InteractionResult useWithoutItem(
			BlockState state,
			Level level,
			BlockPos pos,
			Player player,
			BlockHitResult hitResult
	) {
		if (player.isSpectator() || !player.isShiftKeyDown()) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!canEditMimic(player)) {
			if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
				NotificationService.sendPrompt(sp, "hospital.window.mimic_blocked_active");
			}
			return InteractionResult.CONSUME;
		}
		BlockPos masterPos = getMasterPos(pos, state);
		BlockEntity be = level.getBlockEntity(masterPos);
		if (be instanceof WindowBlockEntity windowBe) {
			windowBe.setMimicState(null);
			if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
				NotificationService.sendPrompt(sp, "hospital.window.mimic_reset");
			}
		}
		return InteractionResult.CONSUME;
	}
}
