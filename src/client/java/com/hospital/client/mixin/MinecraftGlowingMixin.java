package com.hospital.client.mixin;

import com.hospital.client.aura.ClientAuraManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftGlowingMixin {
	@Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
	private void hospital$forceAuraOutline(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (entity != null && ClientAuraManager.hasEntityAura(entity.getUUID())) {
			cir.setReturnValue(true);
		}
	}
}
