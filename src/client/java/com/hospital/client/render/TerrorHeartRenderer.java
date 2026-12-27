package com.hospital.client.render;

import com.hospital.HospitalMod;
import com.hospital.client.HospitalModClient;
import com.hospital.client.state.ClientGameState;
import com.hospital.core.PlayerRole;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Renders a DbD-style glowing red beating heart sprite inside the local Survivor's chest
 * when in 3rd-person view inside the Doctor's Terror Radius. Zero overhead when outside radius.
 */
public final class TerrorHeartRenderer {
	private static final ResourceLocation HEART_TEX = HospitalMod.id("textures/misc/terror_heart.png");

	private TerrorHeartRenderer() {
	}

	public static void render(WorldRenderContext context) {
		if (HospitalModClient.getMatchState() != com.hospital.core.MatchState.ACTIVE
				|| HospitalModClient.getPlayerRole() != PlayerRole.SURVIVOR) {
			return;
		}
		if (!ClientGameState.getDoctorConfig().visualHeartbeatEnabled) {
			return;
		}
		ClientGameState.TerrorRadiusSnapshot tr = ClientGameState.getTerrorRadius();
		if (tr.intensity() <= 0.01f) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer self = mc.player;
		PoseStack poseStack = context.matrixStack();
		Camera camera = context.camera();
		if (self == null || !self.isAlive() || self.isSpectator() || poseStack == null || camera == null) {
			return;
		}
		if (mc.options.getCameraType() == CameraType.FIRST_PERSON) {
			return;
		}

		float pt = context.tickCounter().getGameTimeDeltaPartialTick(false);
		double wx = Mth.lerp(pt, self.xOld, self.getX());
		double wy = Mth.lerp(pt, self.yOld, self.getY()) + 1.15;
		double wz = Mth.lerp(pt, self.zOld, self.getZ());
		Vec3 camPos = camera.getPosition();

		float pulse = tr.heartbeatPulse();
		float half = 0.19f + pulse * 0.08f + tr.intensity() * 0.04f;
		float alpha = Math.min(0.95f, 0.30f + tr.intensity() * 0.50f + pulse * 0.25f);

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableDepthTest();
		RenderSystem.disableCull();
		RenderSystem.depthMask(false);
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, HEART_TEX);

		poseStack.pushPose();
		poseStack.translate(wx - camPos.x, wy - camPos.y, wz - camPos.z);
		poseStack.mulPose(camera.rotation());
		Matrix4f mat = poseStack.last().pose();

		BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		buf.addVertex(mat, -half, -half, 0.0f).setUv(0.0f, 1.0f).setColor(1.0f, 1.0f, 1.0f, alpha);
		buf.addVertex(mat, half, -half, 0.0f).setUv(1.0f, 1.0f).setColor(1.0f, 1.0f, 1.0f, alpha);
		buf.addVertex(mat, half, half, 0.0f).setUv(1.0f, 0.0f).setColor(1.0f, 1.0f, 1.0f, alpha);
		buf.addVertex(mat, -half, half, 0.0f).setUv(0.0f, 0.0f).setColor(1.0f, 1.0f, 1.0f, alpha);
		com.mojang.blaze3d.vertex.MeshData mesh = buf.build();
		if (mesh != null) {
			BufferUploader.drawWithShader(mesh);
		}

		poseStack.popPose();

		RenderSystem.depthMask(true);
		RenderSystem.enableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.disableBlend();
	}
}
