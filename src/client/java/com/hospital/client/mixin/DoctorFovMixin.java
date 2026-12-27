package com.hospital.client.mixin;

import com.hospital.client.HospitalModClient;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class DoctorFovMixin {
	@Inject(method = "getFieldOfViewModifier", at = @At("HEAD"), cancellable = true)
	private void hospital$lockDoctorFov(CallbackInfoReturnable<Float> cir) {
		Minecraft mc = Minecraft.getInstance();
		if ((Object) this == mc.player
				&& HospitalModClient.getMatchState() == MatchState.ACTIVE
				&& HospitalModClient.getPlayerRole() == PlayerRole.DOCTOR) {
			cir.setReturnValue(1.0f);
		}
	}
}
