package com.hospital.client.mixin;

import com.hospital.client.HospitalModClient;
import com.hospital.client.window.ClientVaultController;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerDoctorMixin {
	@Inject(method = "canStartSprinting", at = @At("HEAD"), cancellable = true)
	private void hospital$blockDoctorCanStartSprinting(CallbackInfoReturnable<Boolean> cir) {
		if (HospitalModClient.getMatchState() == MatchState.ACTIVE
				&& HospitalModClient.getPlayerRole() == PlayerRole.DOCTOR) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "isAutoJumpEnabled", at = @At("HEAD"), cancellable = true)
	private void hospital$disableAutoJumpInMatch(CallbackInfoReturnable<Boolean> cir) {
		if (HospitalModClient.getMatchState() == MatchState.ACTIVE
				&& ClientVaultController.getClientConfig().disableVanillaJumpInMatch) {
			cir.setReturnValue(false);
		}
	}
}
