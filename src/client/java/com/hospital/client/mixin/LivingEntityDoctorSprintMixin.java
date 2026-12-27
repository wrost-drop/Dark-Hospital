package com.hospital.client.mixin;

import com.hospital.client.HospitalModClient;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blocks setSprinting(true) for the local Doctor during ACTIVE matches.
 * Targets LivingEntity directly because LocalPlayer inherits (does not override) setSprinting.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityDoctorSprintMixin {
	@Inject(method = "setSprinting", at = @At("HEAD"), cancellable = true)
	private void hospital$blockDoctorSetSprinting(boolean sprinting, CallbackInfo ci) {
		if (sprinting
				&& (Object) this == Minecraft.getInstance().player
				&& HospitalModClient.getMatchState() == MatchState.ACTIVE
				&& HospitalModClient.getPlayerRole() == PlayerRole.DOCTOR) {
			ci.cancel();
		}
	}
}
