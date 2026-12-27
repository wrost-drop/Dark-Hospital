package com.hospital.window;

import net.minecraft.world.entity.player.Player;

import java.util.function.Predicate;

/**
 * Tiny client/server bridge used by LivingEntityJumpMixin to suppress vanilla jumping
 * cleanly without brittle bytecode targets.
 */
public final class JumpGuard {
	private static Predicate<Player> serverGuard = p -> false;
	private static Predicate<Player> clientGuard = p -> false;

	private JumpGuard() {
	}

	public static void setServerGuard(Predicate<Player> guard) {
		serverGuard = guard == null ? p -> false : guard;
	}

	public static void setClientGuard(Predicate<Player> guard) {
		clientGuard = guard == null ? p -> false : guard;
	}

	public static boolean shouldCancelJump(Player player) {
		if (player == null) {
			return false;
		}
		return player.level().isClientSide() ? clientGuard.test(player) : serverGuard.test(player);
	}
}
