package com.hospital.client.mixin;

import com.hospital.client.HospitalModClient;
import com.hospital.client.anim.ClientPlayerAnimRegistry;
import com.hospital.client.anim.DoctorFpAnimatable;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces vanilla first-person hands & held items with GeckoLib doctor_fp.geo.json
 * strictly during ACTIVE matches when the local player is the DOCTOR in first-person view.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class DoctorFirstPersonHandMixin {
	@Inject(
			method = "renderHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/player/LocalPlayer;I)V",
			at = @At("HEAD"),
			cancellable = true
	)
	private void hospital$renderDoctorFirstPerson(
			float partialTick,
			PoseStack poseStack,
			MultiBufferSource.BufferSource bufferSource,
			LocalPlayer player,
			int packedLight,
			CallbackInfo ci
	) {
		if (HospitalModClient.getMatchState() != MatchState.ACTIVE
				|| HospitalModClient.getPlayerRole() != PlayerRole.DOCTOR
				|| player == null
				|| player.isSpectator()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (!mc.options.getCameraType().isFirstPerson()) {
			return;
		}

		DoctorFpAnimatable fp = ClientPlayerAnimRegistry.getOrCreateDoctorFp(player.getUUID());
		poseStack.pushPose();
		// Matches Blockbench 70 deg FOV preview camera offset [0, 0, +2] units
		poseStack.translate(0.0f, 0.0f, -2.0f / 16.0f);
		ClientPlayerAnimRegistry.getDoctorFpRenderer().render(
				poseStack, fp, bufferSource, null, null, packedLight, partialTick
		);
		poseStack.popPose();
		bufferSource.endBatch();
		ci.cancel();
	}
}
