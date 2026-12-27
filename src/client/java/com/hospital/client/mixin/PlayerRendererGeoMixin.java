package com.hospital.client.mixin;

import com.hospital.anim.PlayerAnimStateResolver;
import com.hospital.client.HospitalModClient;
import com.hospital.client.anim.ClientPlayerAnimRegistry;
import com.hospital.client.anim.HospitalPlayerAnimatable;
import com.hospital.client.chair.ClientChairController;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces vanilla PlayerRenderer with GeckoLib doctor.geo.json / survivor.geo.json
 * strictly during ACTIVE matches for DOCTOR and living SURVIVOR roles.
 * LOBBY, SPECTATOR, and unrelated worlds remain 100% vanilla.
 */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererGeoMixin {
	@Inject(
			method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"),
			cancellable = true
	)
	private void hospital$renderGeoPlayer(
			AbstractClientPlayer player,
			float entityYaw,
			float partialTick,
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int packedLight,
			CallbackInfo ci
	) {
		ClientPlayerAnimRegistry.ResolvedPlayerState state = ClientPlayerAnimRegistry.resolvePlayerState(player);
		if (com.hospital.client.state.ClientGameState.isPlayerInVent(player.getUUID())) {
			ci.cancel();
			return;
		}
		if (!PlayerAnimStateResolver.shouldReplacePlayerModel(
				HospitalModClient.getMatchState(), state.role(), state.healthState(), player.isSpectator())) {
			return;
		}

		Minecraft mc = Minecraft.getInstance();
		if (player == mc.player && state.role() == PlayerRole.DOCTOR && mc.options.getCameraType().isFirstPerson()) {
			ci.cancel();
			return;
		}

		float bodyYaw;
		if (state.role() == PlayerRole.SURVIVOR && state.healthState() == SurvivorHealthState.ON_CHAIR) {
			Direction chairFacing = ClientChairController.getChairFacingForOccupant(mc, player.getUUID());
			bodyYaw = chairFacing != null
					? chairFacing.toYRot()
					: Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
		} else {
			bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
		}

		float headYaw = Mth.wrapDegrees(Mth.rotLerp(partialTick, player.yHeadRotO, player.yHeadRot) - bodyYaw);
		float headPitch = Mth.lerp(partialTick, player.xRotO, player.getXRot());

		HospitalPlayerAnimatable animatable = ClientPlayerAnimRegistry.getOrCreate(player.getUUID());
		animatable.prepareForRender(player, state.role(), state.healthState(), state.chairStage(), headYaw, headPitch);

		poseStack.pushPose();
		poseStack.mulPose(Axis.YP.rotationDegrees(180.0f - bodyYaw));
		if (state.role() == PlayerRole.DOCTOR) {
			ClientPlayerAnimRegistry.getDoctorRenderer().render(
					poseStack, animatable, bufferSource, null, null, packedLight, partialTick
			);
		} else {
			ClientPlayerAnimRegistry.getSurvivorRenderer().render(
					poseStack, animatable, bufferSource, null, null, packedLight, partialTick
			);
		}
		poseStack.popPose();
		ci.cancel();
	}
}
