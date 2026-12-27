package com.hospital.client.render;

import com.hospital.block.LobbyConfigButtonBlock;
import com.hospital.block.LobbyConfigButtonBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;

/**
 * Renders the sleek dark-slate beveled 1x1 admin Config Hub button block in the Lobby.
 */
public class LobbyConfigButtonRenderer implements BlockEntityRenderer<LobbyConfigButtonBlockEntity> {
	private final Font font;

	public LobbyConfigButtonRenderer(BlockEntityRendererProvider.Context context) {
		this.font = context.getFont();
	}

	@Override
	public int getViewDistance() {
		return 32;
	}

	@Override
	public void render(
			LobbyConfigButtonBlockEntity be,
			float partialTick,
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int packedLight,
			int packedOverlay
	) {
		Direction facing = be.getBlockState().getValue(LobbyConfigButtonBlock.FACING);

		poseStack.pushPose();
		poseStack.translate(0.5, 0.5, 0.5);
		poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
		poseStack.translate(0.0, 0.0, -0.25);

		Matrix4f mat = poseStack.last().pose();
		VertexConsumer vc = bufferSource.getBuffer(RenderType.gui());

		drawQuad(vc, mat, -0.44f, -0.44f, 0.0f, 0.44f, 0.44f, 12, 16, 22, 255);
		drawQuad(vc, mat, -0.40f, -0.40f, 0.01f, 0.40f, 0.40f, 70, 82, 98, 255);
		drawQuad(vc, mat, -0.36f, -0.36f, 0.02f, 0.36f, 0.36f, 34, 41, 52, 255);
		drawQuad(vc, mat, -0.36f, 0.31f, 0.025f, 0.36f, 0.36f, 108, 130, 158, 255);

		Component label = Component.translatable("hospital.lobby.configs_label");
		poseStack.pushPose();
		poseStack.translate(0.0, 0.0, 0.036);
		int tw = this.font.width(label);
		float s = Math.min(0.020f, 0.68f / Math.max(1, tw));
		poseStack.scale(s, -s, s);
		this.font.drawInBatch(
				label,
				-tw / 2.0f,
				-this.font.lineHeight / 2.0f,
				0xFFE8F0FA,
				true,
				poseStack.last().pose(),
				bufferSource,
				Font.DisplayMode.NORMAL,
				0,
				LightTexture.FULL_BRIGHT
		);
		poseStack.popPose();

		poseStack.popPose();
	}

	private static void drawQuad(
			VertexConsumer vc, Matrix4f m,
			float x0, float y0, float z, float x1, float y1,
			int r, int g, int b, int a
	) {
		vc.addVertex(m, x0, y0, z).setColor(r, g, b, a);
		vc.addVertex(m, x1, y0, z).setColor(r, g, b, a);
		vc.addVertex(m, x1, y1, z).setColor(r, g, b, a);
		vc.addVertex(m, x0, y1, z).setColor(r, g, b, a);
	}
}
