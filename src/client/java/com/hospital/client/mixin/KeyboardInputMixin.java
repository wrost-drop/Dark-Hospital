package com.hospital.client.mixin;

import com.hospital.client.HospitalModClient;
import com.hospital.client.pallet.ClientPalletController;
import com.hospital.client.window.ClientVaultController;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void hospital$filterMatchMovementInputs(boolean isMovingSlowly, float sneakFactor, CallbackInfo ci) {
		if (HospitalModClient.getMatchState() != MatchState.ACTIVE) {
			return;
		}
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) {
			return;
		}
		Input input = (Input) (Object) this;
		var heli = com.hospital.client.state.ClientGameState.getHelicopterState();
		boolean inHeli = heli != null && heli.passengers().contains(player.getUUID());
		if (com.hospital.client.state.ClientGameState.isPlayerInVent(player.getUUID()) || inHeli) {
			input.forwardImpulse = 0.0f;
			input.leftImpulse = 0.0f;
			input.jumping = false;
			input.shiftKeyDown = false;
			return;
		}
		if (ClientPalletController.isLocalPlayerLocked()
				|| com.hospital.client.combat.ClientCombatController.isDoctorHitLocked()
				|| com.hospital.client.combat.ClientHealthController.getLocalHealthState() == com.hospital.core.SurvivorHealthState.ON_CHAIR) {
			input.forwardImpulse = 0.0f;
			input.leftImpulse = 0.0f;
			input.jumping = false;
			return;
		}
		if (ClientVaultController.getClientConfig().disableVanillaJumpInMatch
				&& !player.isSpectator()
				&& !player.getAbilities().flying) {
			input.jumping = false;
		}
		if (HospitalModClient.getPlayerRole() == PlayerRole.DOCTOR) {
			input.shiftKeyDown = false;
		}
	}
}
