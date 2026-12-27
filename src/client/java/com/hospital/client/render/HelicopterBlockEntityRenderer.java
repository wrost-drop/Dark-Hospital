package com.hospital.client.render;

import com.hospital.block.HelicopterBlockEntity;
import com.hospital.client.render.geo.HelicopterGeoModel;
import com.hospital.client.state.ClientGameState;
import com.hospital.escape.helicopter.HelicopterManager;
import com.hospital.network.HospitalPayloads;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.9.6 renderer for the Roof Medevac Helicopter.
 * Uses entityTranslucent so the cracked cockpit windshield stays semi-transparent over the 4 seats,
 * and AutoGlowingGeoLayer (helicopter_glowmask.png) for fuel LEDs, dashboard, strobes & scream arcs.
 */
public class HelicopterBlockEntityRenderer extends GeoBlockRenderer<HelicopterBlockEntity> {
	public HelicopterBlockEntityRenderer(BlockEntityRendererProvider.Context ctx) {
		super(new HelicopterGeoModel());
		addRenderLayer(new AutoGlowingGeoLayer<>(this));
	}

	@Override
	public RenderType getRenderType(
			HelicopterBlockEntity animatable,
			ResourceLocation texture,
			@Nullable MultiBufferSource bufferSource,
			float partialTick
	) {
		return RenderType.entityTranslucent(texture);
	}

	@Override
	public int getViewDistance() {
		return 96;
	}

	@Override
	public boolean shouldRenderOffScreen(HelicopterBlockEntity blockEntity) {
		return true;
	}

	@Override
	public boolean shouldRender(HelicopterBlockEntity be, net.minecraft.world.phys.Vec3 camPos) {
		HospitalPayloads.HelicopterStatePayload st = ClientGameState.getHelicopterState();
		if (st != null && "DEPARTED".equals(st.phase())) {
			return false;
		}
		double dx = (be.getBlockPos().getX() + 0.5) - camPos.x;
		double dy = (be.getBlockPos().getY() + 2.0) - camPos.y;
		double dz = (be.getBlockPos().getZ() + 0.5) - camPos.z;
		if (dx * dx + dy * dy + dz * dz > 96.0 * 96.0) {
			return false;
		}
		var fwd = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector();
		return (dx * fwd.x + dy * fwd.y + dz * fwd.z) > -8.0;
	}

	@Override
	public void render(
			HelicopterBlockEntity be, float partialTick, PoseStack poseStack,
			MultiBufferSource bufferSource, int packedLight, int packedOverlay
	) {
		HospitalPayloads.HelicopterStatePayload st = ClientGameState.getHelicopterState();
		if (st == null) {
			be.clientPhase = "INCOMPLETE";
			be.clientBladeInstalled = false;
			be.clientWindshieldInstalled = false;
			be.clientFuelInstalled = 0;
			be.clientFuelRequired = 5;
			be.clientScreamBlockTicks = 0;
			be.clientEjectShaking = false;
		} else {
			be.clientPhase = st.phase();
			be.clientBladeInstalled = st.bladeInstalled();
			be.clientWindshieldInstalled = st.windshieldInstalled();
			be.clientFuelInstalled = st.fuelInstalled();
			be.clientFuelRequired = Math.max(1, st.fuelRequired());
			be.clientScreamBlockTicks = st.screamBlockTicks();
			be.clientEjectShaking = st.ejectShaking();
		}
		if ("DEPARTED".equals(be.clientPhase)) {
			return;
		}
		float s = HelicopterManager.HELI_SCALE;
		poseStack.pushPose();
		poseStack.translate(0.5, 0.0, 0.5);
		poseStack.scale(s, s, s);
		poseStack.translate(-0.5, 0.0, -0.5);
		super.render(be, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
		poseStack.popPose();
	}
}
