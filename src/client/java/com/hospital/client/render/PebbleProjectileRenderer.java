package com.hospital.client.render;

import com.hospital.network.HospitalPayloads;
import com.hospital.objective.ObjectiveItemType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Lightweight renderer for thrown Pebbles (zero cost when no pebbles are airborne).
 */
public final class PebbleProjectileRenderer {
	private static final Map<UUID, ClientPebble> PEBBLES = new HashMap<>();
	private static final BlockPos.MutableBlockPos LIGHT_POS = new BlockPos.MutableBlockPos();

	private PebbleProjectileRenderer() {
	}

	private static final class ClientPebble {
		double prevX, prevY, prevZ;
		double x, y, z;
		double vx, vy, vz;
		int ageTicks = 0;
		int staleTicks = 0;

		ClientPebble(double x, double y, double z, double vx, double vy, double vz) {
			this.prevX = x;
			this.prevY = y;
			this.prevZ = z;
			this.x = x;
			this.y = y;
			this.z = z;
			this.vx = vx;
			this.vy = vy;
			this.vz = vz;
		}
	}

	public static void onSync(HospitalPayloads.PebbleProjectileSyncPayload p) {
		if (!p.active()) {
			PEBBLES.remove(p.id());
			return;
		}
		ClientPebble cp = PEBBLES.get(p.id());
		if (cp == null) {
			PEBBLES.put(p.id(), new ClientPebble(p.x(), p.y(), p.z(), p.vx(), p.vy(), p.vz()));
		} else {
			cp.prevX = cp.x;
			cp.prevY = cp.y;
			cp.prevZ = cp.z;
			cp.x = p.x();
			cp.y = p.y();
			cp.z = p.z();
			cp.vx = p.vx();
			cp.vy = p.vy();
			cp.vz = p.vz();
			cp.staleTicks = 0;
		}
	}

	public static void tick() {
		if (PEBBLES.isEmpty()) {
			return;
		}
		Iterator<Map.Entry<UUID, ClientPebble>> it = PEBBLES.entrySet().iterator();
		while (it.hasNext()) {
			ClientPebble cp = it.next().getValue();
			cp.ageTicks++;
			cp.staleTicks++;
			if (cp.staleTicks > 15 || cp.ageTicks > 80) {
				it.remove();
			}
		}
	}

	public static void clear() {
		PEBBLES.clear();
	}

	public static void render(WorldRenderContext context) {
		if (PEBBLES.isEmpty()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		PoseStack poseStack = context.matrixStack();
		Camera camera = context.camera();
		MultiBufferSource consumers = context.consumers();
		if (poseStack == null || camera == null || consumers == null || mc.level == null) {
			return;
		}
		float pt = context.tickCounter().getGameTimeDeltaPartialTick(false);
		Vec3 cam = camera.getPosition();
		ItemRenderer ir = mc.getItemRenderer();
		ItemStack stack = GroundItemRenderer.cachedStack(ObjectiveItemType.PEBBLE);

		for (ClientPebble cp : PEBBLES.values()) {
			double rx = cp.prevX + (cp.x - cp.prevX) * pt;
			double ry = cp.prevY + (cp.y - cp.prevY) * pt;
			double rz = cp.prevZ + (cp.z - cp.prevZ) * pt;

			LIGHT_POS.set(Math.floor(rx), Math.floor(ry), Math.floor(rz));
			int light = LevelRenderer.getLightColor(mc.level, LIGHT_POS);
			float yaw = (float) Math.toDegrees(Math.atan2(cp.vx, cp.vz));
			float spin = (cp.ageTicks + pt) * 32.0f;

			poseStack.pushPose();
			poseStack.translate(rx - cam.x, ry - cam.y, rz - cam.z);
			poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
			poseStack.mulPose(Axis.XP.rotationDegrees(spin));
			poseStack.scale(0.55f, 0.55f, 0.55f);
			ir.renderStatic(stack, ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY,
					poseStack, consumers, mc.level, 0);
			poseStack.popPose();
		}
		if (consumers instanceof MultiBufferSource.BufferSource bufferSource) {
			bufferSource.endBatch();
		}
	}
}
