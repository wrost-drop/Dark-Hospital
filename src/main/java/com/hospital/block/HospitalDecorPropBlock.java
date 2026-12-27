package com.hospital.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Lightweight zero-BlockEntity directional decor prop (lamp, vent duct, pipe, ceiling grate, furniture).
 * 100% static baked chunk mesh for high FPS.
 */
public class HospitalDecorPropBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<HospitalDecorPropBlock> CODEC = simpleCodec(HospitalDecorPropBlock::new);

	private final VoxelShape northShape;
	private final VoxelShape eastShape;
	private final VoxelShape southShape;
	private final VoxelShape westShape;
	private final VoxelShape northCollision;
	private final VoxelShape eastCollision;
	private final VoxelShape southCollision;
	private final VoxelShape westCollision;

	public HospitalDecorPropBlock(Properties properties) {
		this(properties, box(1, 13, 1, 15, 16, 15));
	}

	public HospitalDecorPropBlock(Properties properties, VoxelShape northShape) {
		this(properties, northShape, northShape);
	}

	public HospitalDecorPropBlock(Properties properties, VoxelShape northShape, VoxelShape northCollision) {
		super(properties);
		this.northShape = northShape;
		this.eastShape = rotateY(northShape, 1);
		this.southShape = rotateY(northShape, 2);
		this.westShape = rotateY(northShape, 3);
		this.northCollision = northCollision;
		this.eastCollision = rotateY(northCollision, 1);
		this.southCollision = rotateY(northCollision, 2);
		this.westCollision = rotateY(northCollision, 3);
		registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(FACING)) {
			case EAST -> this.eastShape;
			case SOUTH -> this.southShape;
			case WEST -> this.westShape;
			default -> this.northShape;
		};
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (!this.hasCollision) {
			return Shapes.empty();
		}
		return switch (state.getValue(FACING)) {
			case EAST -> this.eastCollision;
			case SOUTH -> this.southCollision;
			case WEST -> this.westCollision;
			default -> this.northCollision;
		};
	}

	public static VoxelShape rotateY(VoxelShape shape, int quarters) {
		int q = ((quarters % 4) + 4) % 4;
		if (q == 0 || shape.isEmpty()) {
			return shape;
		}
		VoxelShape current = shape;
		for (int i = 0; i < q; i++) {
			final VoxelShape[] acc = { Shapes.empty() };
			current.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) ->
					acc[0] = Shapes.or(acc[0], Shapes.box(1.0 - maxZ, minY, minX, 1.0 - minZ, maxY, maxX)));
			current = acc[0];
		}
		return current;
	}
}
