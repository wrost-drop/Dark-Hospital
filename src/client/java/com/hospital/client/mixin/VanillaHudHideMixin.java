package com.hospital.client.mixin;

import com.hospital.client.HospitalModClient;
import com.hospital.core.MatchState;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class VanillaHudHideMixin {
	@Inject(method = "renderHotbarAndDecorations", at = @At("HEAD"), cancellable = true)
	private void hospital$hideVanillaHotbarInMatch(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
		if (HospitalModClient.getMatchState() == MatchState.ACTIVE) {
			ci.cancel();
		}
	}

	@Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
	private void hospital$hideVanillaEffectsInMatch(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
		if (HospitalModClient.getMatchState() == MatchState.ACTIVE) {
			ci.cancel();
		}
	}

	@Inject(method = "renderExperienceLevel", at = @At("HEAD"), cancellable = true)
	private void hospital$hideExperienceLevelInMatch(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
		if (HospitalModClient.getMatchState() == MatchState.ACTIVE) {
			ci.cancel();
		}
	}
}
