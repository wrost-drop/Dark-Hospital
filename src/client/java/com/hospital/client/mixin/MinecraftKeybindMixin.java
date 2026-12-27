package com.hospital.client.mixin;

import com.hospital.client.HospitalModClient;
import com.hospital.client.objective.ClientObjectiveController;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts vanilla match keybinds BEFORE Minecraft.handleKeybinds() executes them:
 * - Blocks vanilla Inventory (E) during ACTIVE matches
 * - Blocks vanilla Offhand Swap (F) so pickupKey (F) stays clean
 * - Redirects vanilla Drop (Q or user rebind) strictly to Survivor's 3-slot drop
 * - Redirects Survivor hotbar keys 1-3 to custom 3-slot bar and blocks vanilla slot switching
 */
@Mixin(Minecraft.class)
public abstract class MinecraftKeybindMixin {
	@Shadow
	@Final
	public Options options;

	@Shadow
	public LocalPlayer player;

	@Inject(method = "handleKeybinds", at = @At("HEAD"))
	private void hospital$interceptMatchKeybinds(CallbackInfo ci) {
		Minecraft mc = (Minecraft) (Object) this;
		if (this.player == null || mc.screen != null) {
			return;
		}
		MatchState matchState = HospitalModClient.getMatchState();
		PlayerRole role = HospitalModClient.getPlayerRole();
		if (!ClientObjectiveController.shouldInterceptMatchKeys(matchState, role, this.player.isSpectator())) {
			return;
		}

		boolean openMenu = false;
		while (this.options.keyInventory.consumeClick()) {
			openMenu = true;
		}
		while (HospitalModClient.sharedMenuKey.consumeClick()) {
			openMenu = true;
		}
		if (openMenu
				&& !com.hospital.client.hud.SkillCheckOverlay.isAcceptingInput()
				&& !com.hospital.client.state.ClientGameState.isPlayerInVent(this.player.getUUID())) {
			mc.setScreen(new com.hospital.client.screen.SharedMenuScreen());
			return;
		}
		while (this.options.keySwapOffhand.consumeClick()) {
			// Suppress vanilla offhand swap so F is dedicated to ground item pickup
		}

		boolean dropPressed = false;
		while (this.options.keyDrop.consumeClick()) {
			dropPressed = true;
		}
		if (dropPressed && role == PlayerRole.SURVIVOR) {
			ClientObjectiveController.handleInterceptedDrop(mc);
		}

		if (role == PlayerRole.SURVIVOR) {
			int totalSlots = 1 + Math.max(1, com.hospital.client.state.ClientGameState.getEscapeConfig().survivorMaxObjectiveItems);
			for (int i = 0; i < this.options.keyHotbarSlots.length; i++) {
				boolean pressed = false;
				while (this.options.keyHotbarSlots[i].consumeClick()) {
					pressed = true;
				}
				if (pressed && i < totalSlots) {
					ClientObjectiveController.handleInterceptedSlotKey(i);
				}
			}
		}
	}
}
