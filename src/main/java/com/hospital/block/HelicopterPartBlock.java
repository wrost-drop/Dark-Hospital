package com.hospital.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * Zero-tick, zero-BlockEntity invisible hull proxy block forming the full 3D hitbox
 * and physical collision volume of the enlarged 1.8x Roof Evacuation Helicopter.
 * - Blocks walking through the helicopter fuselage/skids/tail boom on both server & client.
 * - Seated passengers & spectators bypass collision cleanly (zero suffocation inside cabin).
 * - Drops to Shapes.empty() automatically when the helicopter enters FLYING or DEPARTED.
 */
public class HelicopterPartBlock extends Block {
	public static BooleanSupplier serverIsGone = () -> false;
	public static BooleanSupplier clientIsGone = () -> false;
	public static Predicate<Player> serverIsPassenger = p -> false;
	public static Predicate<Player> clientIsPassenger = p -> false;

	public HelicopterPartBlock(Properties properties) {
		super(properties);
	}

	public static boolean isGone(BlockGetter level) {
		boolean isClient = (level instanceof Level lv) && lv.isClientSide;
		return isClient ? clientIsGone.getAsBoolean() : serverIsGone.getAsBoolean();
	}

	public static boolean isPassenger(Player player) {
		if (player == null) {
			return false;
		}
		return player.level().isClientSide ? clientIsPassenger.test(player) : serverIsPassenger.test(player);
	}

	public static VoxelShape resolveHullCollision(BlockGetter level, CollisionContext context) {
		if (isGone(level)) {
			return Shapes.empty();
		}
		if (context instanceof EntityCollisionContext ecc && ecc.getEntity() instanceof Player player) {
			if (player.isSpectator() || isPassenger(player)) {
				return Shapes.empty();
			}
		}
		return Shapes.block();
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
		return true;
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
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return isGone(level) ? Shapes.empty() : Shapes.block();
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return resolveHullCollision(level, context);
	}
}
