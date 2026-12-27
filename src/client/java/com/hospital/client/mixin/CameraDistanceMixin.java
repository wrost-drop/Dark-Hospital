package com.hospital.client.mixin;

import com.hospital.client.camera.ClientCameraController;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Camera.class)
public abstract class CameraDistanceMixin {
	@ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true)
	private float hospital$adjustSurvivorThirdPersonZoom(float original) {
		return ClientCameraController.filterMaxZoom(original);
	}
}
