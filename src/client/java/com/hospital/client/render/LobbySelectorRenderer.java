package com.hospital.client.render;

import com.hospital.block.LobbySelectorBlock;
import com.hospital.block.LobbySelectorBlockEntity;
import com.hospital.client.state.ClientGameState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

/**
 * Renders transparent floating Minecraft-font text for LobbySelectorBlock (no opaque box):
 * - KILLER mode: header + "< Random >" / "< PlayerName >" + subtle "LMB / RMB"
 * - SURVIVOR_COUNT mode: header + "< 2..6 >" + subtle "LMB / RMB"
 */
public class LobbySelectorRenderer implements BlockEntityRenderer<LobbySelectorBlockEntity> {
	private final Font font;

	public LobbySelectorRenderer(BlockEntityRendererProvider.Context context) {
		this.font = context.getFont();
	}

	@Override
	public int getViewDistance() {
		return 32;
	}

	@Override
	public void render(
			LobbySelectorBlockEntity be,
			float partialTick,
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int packedLight,
			int packedOverlay
	) {
		if (!(be.getBlockState().getBlock() instanceof LobbySelectorBlock selector)) {
			return;
		}
		Direction facing = be.getBlockState().getValue(LobbySelectorBlock.FACING);
		ClientGameState.LobbyStateSnapshot lobby = ClientGameState.getLobbyState();

		Component header;
		Component value;
		int valueColor;
		if (selector.getMode() == LobbySelectorBlock.Mode.KILLER) {
			header = Component.translatable("hospital.lobby.killer_label");
			if (lobby.isRandomDoctor()) {
				value = Component.literal("< ").append(Component.translatable("hospital.lobby.random")).append(" >");
				valueColor = 0xFFEAEFF7;
			} else {
				value = Component.literal("< " + lobby.selectedDoctorName() + " >");
				valueColor = 0xFFFF6B6B;
			}
		} else {
			header = Component.translatable("hospital.lobby.max_survivors_label");
			value = Component.literal("< " + lobby.maxSurvivors() + " >");
			valueColor = 0xFF7AD7F0;
		}
		Component hint = Component.translatable("hospital.lobby.selector_hint");

		poseStack.pushPose();
		poseStack.translate(0.5, 0.56, 0.5);
		poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
		poseStack.translate(0.0, 0.0, -0.15);

		// Header line
		drawCenteredLine(poseStack, bufferSource, header, 0.0f, 0.30f, 0.022f, 0xFFB8C4D4);
		// Main value line (scales down smoothly if a username is very long)
		int vw = this.font.width(value);
		float valScale = 0.036f;
		if (vw * valScale > 2.35f) {
			valScale = 2.35f / Math.max(1, vw);
		}
		drawCenteredLine(poseStack, bufferSource, value, 0.0f, 0.02f, valScale, valueColor);
		// Click hint line
		drawCenteredLine(poseStack, bufferSource, hint, 0.0f, -0.26f, 0.015f, 0xFF8C99AB);

		poseStack.popPose();
	}

	private void drawCenteredLine(
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			Component text,
			float xOffset,
			float yOffset,
			float scale,
			int color
	) {
		poseStack.pushPose();
		poseStack.translate(xOffset, yOffset, 0.0f);
		poseStack.scale(scale, -scale, scale);
		int tw = this.font.width(text);
		this.font.drawInBatch(
				text,
				-tw / 2.0f,
				-this.font.lineHeight / 2.0f,
				color,
				true,
				poseStack.last().pose(),
				bufferSource,
				Font.DisplayMode.NORMAL,
				0,
				LightTexture.FULL_BRIGHT
		);
		poseStack.popPose();
	}
}
