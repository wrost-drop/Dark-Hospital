package com.hospital.client.render;

import com.hospital.block.LobbyPlayButtonBlock;
import com.hospital.block.LobbyPlayButtonBlockEntity;
import com.hospital.client.state.ClientGameState;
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
 * Renders the 3x1 wall-mounted emerald-green beveled PLAY button (Minecraft font) on the CENTER BE.
 * Switches cleanly to a pulsing amber "3 / 2 / 1" during the Lobby countdown.
 */
public class LobbyPlayButtonRenderer implements BlockEntityRenderer<LobbyPlayButtonBlockEntity> {
	private final Font font;

	public LobbyPlayButtonRenderer(BlockEntityRendererProvider.Context context) {
		this.font = context.getFont();
	}

	@Override
	public int getViewDistance() {
		return 36;
	}

	@Override
	public boolean shouldRenderOffScreen(LobbyPlayButtonBlockEntity blockEntity) {
		return true;
	}

	@Override
	public boolean shouldRender(LobbyPlayButtonBlockEntity be, net.minecraft.world.phys.Vec3 camPos) {
		double dx = (be.getBlockPos().getX() + 0.5) - camPos.x;
		double dy = (be.getBlockPos().getY() + 0.5) - camPos.y;
		double dz = (be.getBlockPos().getZ() + 0.5) - camPos.z;
		if (dx * dx + dy * dy + dz * dz > 36.0 * 36.0) {
			return false;
		}
		var fwd = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector();
		return (dx * fwd.x + dy * fwd.y + dz * fwd.z) > -3.0;
	}

	@Override
	public void render(
			LobbyPlayButtonBlockEntity be,
			float partialTick,
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int packedLight,
			int packedOverlay
	) {
		if (be.getBlockState().getValue(LobbyPlayButtonBlock.PART) != LobbyPlayButtonBlock.Part.CENTER) {
			return;
		}
		Direction facing = be.getBlockState().getValue(LobbyPlayButtonBlock.FACING);
		int cdTicks = ClientGameState.getLobbyState().countdownTicks();
		boolean counting = cdTicks > 0;

		poseStack.pushPose();
		poseStack.translate(0.5, 0.5, 0.5);
		poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
		// Panel sits flush against the wall-mounted hitbox facing strictly outward along local +Z
		poseStack.translate(0.0, 0.0, -0.25);

		Matrix4f mat = poseStack.last().pose();
		VertexConsumer vc = bufferSource.getBuffer(RenderType.gui());

		// Outer dark frame (3.0 x 0.92 blocks wide)
		float halfW = 1.48f;
		float halfH = 0.44f;
		drawColoredQuad(vc, mat, -halfW, -halfH, 0.0f, halfW, halfH, 0.0f, 10, 18, 12, 255);

		// Bevel border
		float bW = halfW - 0.06f;
		float bH = halfH - 0.05f;
		if (counting) {
			drawColoredQuad(vc, mat, -bW, -bH, 0.01f, bW, bH, 0.01f, 130, 82, 16, 255);
		} else {
			drawColoredQuad(vc, mat, -bW, -bH, 0.01f, bW, bH, 0.01f, 26, 99, 50, 255);
		}

		// Inner face + top highlight strip
		float fW = bW - 0.04f;
		float fH = bH - 0.04f;
		if (counting) {
			drawColoredQuad(vc, mat, -fW, -fH, 0.02f, fW, fH, 0.02f, 200, 132, 28, 255);
			drawColoredQuad(vc, mat, -fW, fH - 0.06f, 0.025f, fW, fH, 0.025f, 245, 190, 80, 255);
		} else {
			drawColoredQuad(vc, mat, -fW, -fH, 0.02f, fW, fH, 0.02f, 36, 140, 70, 255);
			drawColoredQuad(vc, mat, -fW, fH - 0.06f, 0.025f, fW, fH, 0.025f, 57, 192, 99, 255);
		}

		// Centered bold Minecraft-font text
		Component label = counting
				? Component.literal(String.valueOf((int) Math.ceil(cdTicks / 20.0)))
				: Component.translatable("hospital.lobby.play_label");

		poseStack.pushPose();
		poseStack.translate(0.0, 0.0, 0.038);
		// Invert Y so font renders upright in world space, and scale smoothly to fit 3x1 face
		float textScale = counting ? 0.058f : 0.046f;
		int tw = this.font.width(label);
		if (tw * textScale > 2.45f) {
			textScale = 2.45f / Math.max(1, tw);
		}
		poseStack.scale(textScale, -textScale, textScale);
		float tx = -tw / 2.0f;
		float ty = -this.font.lineHeight / 2.0f;
		this.font.drawInBatch(
				label,
				tx, ty,
				counting ? 0xFFFFF4D2 : 0xFFF2FFF5,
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

	private static void drawColoredQuad(
			VertexConsumer vc, Matrix4f m,
			float x0, float y0, float z0,
			float x1, float y1, float z1,
			int r, int g, int b, int a
	) {
		vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
		vc.addVertex(m, x1, y0, z0).setColor(r, g, b, a);
		vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
		vc.addVertex(m, x0, y1, z1).setColor(r, g, b, a);
	}
}
