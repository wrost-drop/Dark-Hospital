package com.hospital.client.mixin;

import com.hospital.client.combat.ClientCombatController;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftAttackMixin {
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void hospital$interceptScalpelAttack(CallbackInfoReturnable<Boolean> cir) {
		if (ClientCombatController.tryInterceptLeftClick((Minecraft) (Object) this)) {
			cir.setReturnValue(false);
		}
	}
}
