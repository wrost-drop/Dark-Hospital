package com.hospital.client.mixin;

import com.hospital.client.aura.ClientAuraManager;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityAuraColorMixin {
	@Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
	private void hospital$overrideAuraOutlineColor(CallbackInfoReturnable<Integer> cir) {
		Entity self = (Entity) (Object) this;
		if (self.level().isClientSide() && ClientAuraManager.hasEntityAura(self.getUUID())) {
			cir.setReturnValue(ClientAuraManager.getEntityAuraColor(self.getUUID(), ClientAuraManager.COLOR_RED));
		}
	}
}
