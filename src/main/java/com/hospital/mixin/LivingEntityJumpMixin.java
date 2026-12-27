package com.hospital.mixin;

import com.hospital.window.JumpGuard;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityJumpMixin {
	@Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
	private void hospital$suppressVanillaJump(CallbackInfo ci) {
		if ((Object) this instanceof Player player && JumpGuard.shouldCancelJump(player)) {
			ci.cancel();
		}
	}
}
