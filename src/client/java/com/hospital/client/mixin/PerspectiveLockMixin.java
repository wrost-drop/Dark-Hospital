package com.hospital.client.mixin;

import com.hospital.client.camera.ClientCameraController;
import net.minecraft.client.CameraType;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Options.class)
public abstract class PerspectiveLockMixin {
	@ModifyVariable(method = "setCameraType", at = @At("HEAD"), argsOnly = true)
	private CameraType hospital$enforceRoleCameraType(CameraType requested) {
		if (!ClientCameraController.isPerspectiveLocked()) {
			return requested;
		}
		return ClientCameraController.filterRequestedCameraType(requested);
	}
}
