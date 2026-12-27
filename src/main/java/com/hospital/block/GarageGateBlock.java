package com.hospital.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.Predicate;

/**
 * Partially-open Garage Exit Gate (7x2 opening, X=-142..-136 at Z=-19).
 * - passage=false (Y=2): visible corrugated shutter with hazard bar.
 * - passage=true  (Y=1): invisible crawlspace opening underneath shutter.
 * Role-conditional collision: blocks DOCTOR on both server & client across Y=1..2,
 * lets SURVIVORS run cleanly underneath to escape!
 */
public class GarageGateBlock extends Block {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final BooleanProperty PASSAGE = BooleanProperty.create("passage");
	private static final VoxelShape VISUAL_NORTH = Block.box(0, 9.5, 3.8, 16, 16, 12.2);
	private static final VoxelShape VISUAL_EAST = HospitalDecorPropBlock.rotateY(VISUAL_NORTH, 1);

	public static Predicate<Player> serverIsDoctor = p -> false;
	public static Predicate<Player> clientIsDoctor = p -> false;

	public GarageGateBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any()
				.setValue(FACING, Direction.NORTH)
				.setValue(PASSAGE, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PASSAGE);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return this.defaultBlockState()
				.setValue(FACING, ctx.getHorizontalDirection().getOpposite())
				.setValue(PASSAGE, false);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return state.getValue(PASSAGE) ? RenderShape.INVISIBLE : RenderShape.MODEL;
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (state.getValue(PASSAGE)) {
			return Shapes.empty();
		}
		Direction f = state.getValue(FACING);
		return (f == Direction.EAST || f == Direction.WEST) ? VISUAL_EAST : VISUAL_NORTH;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (context instanceof EntityCollisionContext ecc && ecc.getEntity() instanceof Player player) {
			boolean isDoc = player.level().isClientSide ? clientIsDoctor.test(player) : serverIsDoctor.test(player);
			if (isDoc) {
				return Shapes.block();
			}
		}
		return Shapes.empty();
	}
}
