package com.hospital.client.render;

import com.hospital.client.HospitalModClient;
import com.hospital.client.state.ClientGameState;
import com.hospital.core.MatchState;
import com.hospital.item.ModItems;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;

/**
 * Renders Phase 5 objective items FLAT on the hospital floor (zero bobbing, zero spinning).
 * Uses cached ItemStacks per ObjectiveItemType for zero per-frame allocations!
 */
public final class GroundItemRenderer {
	private static final Map<ObjectiveItemType, ItemStack> STACK_CACHE = new EnumMap<>(ObjectiveItemType.class);
	private static final BlockPos.MutableBlockPos LIGHT_POS = new BlockPos.MutableBlockPos();

	private GroundItemRenderer() {
	}

	public static ItemStack cachedStack(ObjectiveItemType type) {
		return STACK_CACHE.computeIfAbsent(type, t -> new ItemStack(itemForType(t)));
	}

	public static Item itemForType(ObjectiveItemType type) {
		return switch (type) {
			case KEY_BASEMENT -> ModItems.KEY_BASEMENT;
			case KEY_ROOF -> ModItems.KEY_ROOF;
			case KEY_ROOM -> ModItems.KEY_ROOM;
			case KEYCARD_ELEVATOR_WEST -> ModItems.KEYCARD_ELEVATOR_WEST;
			case KEYCARD_ELEVATOR_EAST -> ModItems.KEYCARD_ELEVATOR_EAST;
			case FUSE -> ModItems.FUSE;
			case CIRCUIT_BOARD -> ModItems.CIRCUIT_BOARD;
			case ROTOR_BLADE -> ModItems.ROTOR_BLADE;
			case WINDSHIELD -> ModItems.WINDSHIELD;
			case DIESEL_FUEL -> ModItems.DIESEL_FUEL;
			case CROWBAR -> ModItems.CROWBAR;
			case WIRE_CUTTERS -> ModItems.WIRE_CUTTERS;
			case SCREWDRIVER -> ModItems.SCREWDRIVER;
			case MEDKIT -> ModItems.MEDKIT;
			case PEBBLE -> ModItems.PEBBLE;
		};
	}

	public static void render(WorldRenderContext context) {
		if (HospitalModClient.getMatchState() != MatchState.ACTIVE) {
			return;
		}
		Collection<HospitalPayloads.GroundItemNetEntry> items = ClientGameState.getGroundItems();
		if (items.isEmpty()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		PoseStack poseStack = context.matrixStack();
		Camera camera = context.camera();
		MultiBufferSource consumers = context.consumers();
		if (poseStack == null || camera == null || consumers == null || mc.level == null) {
			return;
		}

		Vec3 cam = camera.getPosition();
		ItemRenderer ir = mc.getItemRenderer();
		double glowR = ClientGameState.getEscapeConfig().groundItemGlowRadiusBlocks;
		double glowRSq = glowR * glowR;
		float pulse = 0.35f + 0.18f * (float) Math.sin((mc.level.getGameTime() + context.tickCounter().getGameTimeDeltaPartialTick(false)) * 0.18);

		com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
		com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
		int renderedCount = 0;
		boolean anyGlint = false;
		for (HospitalPayloads.GroundItemNetEntry entry : items) {
			double dx = entry.x() - cam.x;
			double dy = entry.y() - cam.y;
			double dz = entry.z() - cam.z;
			double distSq = dx * dx + dy * dy + dz * dz;
			if (distSq > 28.0 * 28.0 || Math.abs(dy) > 9.0) {
				continue;
			}
			ObjectiveItemType type = ObjectiveItemType.fromId(entry.itemTypeId());
			if (type == null) {
				continue;
			}
			ItemStack stack = cachedStack(type);
			float scale = (type == ObjectiveItemType.ROTOR_BLADE) ? 1.15f
					: (type == ObjectiveItemType.WINDSHIELD) ? 0.90f
					: (type == ObjectiveItemType.DIESEL_FUEL) ? 0.72f
					: (type == ObjectiveItemType.MEDKIT) ? 0.68f
					: (type == ObjectiveItemType.PEBBLE) ? 0.48f
					: 0.62f;

			boolean nearGlow = distSq <= glowRSq;
			if (nearGlow) {
				anyGlint = true;
			}
			// Fullbright local light when nearby in direct line of sight (depth test ON — NEVER through walls!)
			int light;
			if (nearGlow) {
				light = 0x00F000F0;
			} else {
				LIGHT_POS.set(entry.x(), entry.y() + 0.1, entry.z());
				light = LevelRenderer.getLightColor(mc.level, LIGHT_POS);
			}

			poseStack.pushPose();
			poseStack.translate(dx, dy + 0.025, dz);
			poseStack.mulPose(Axis.YP.rotationDegrees(entry.yawDeg()));
			poseStack.mulPose(Axis.XP.rotationDegrees(90.0f)); // FLAT on floor, NO spin, NO bob!
			poseStack.scale(scale, scale, scale);
			ir.renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
					poseStack, consumers, mc.level, 0);
			poseStack.popPose();
			renderedCount++;
		}
		if (renderedCount > 0 && consumers instanceof MultiBufferSource.BufferSource bufferSource) {
			bufferSource.endBatch();
		}
		if (!anyGlint) {
			return;
		}

		// Non-x-ray subtle pulsing floor glint ring (depth test strictly ENABLED so walls occlude it!)
		com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
		com.mojang.blaze3d.systems.RenderSystem.enableBlend();
		com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
		com.mojang.blaze3d.systems.RenderSystem.depthMask(false);
		com.mojang.blaze3d.systems.RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionColorShader);
		com.mojang.blaze3d.vertex.BufferBuilder buf = com.mojang.blaze3d.vertex.Tesselator.getInstance()
				.begin(com.mojang.blaze3d.vertex.VertexFormat.Mode.DEBUG_LINES, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR);
		org.joml.Matrix4f m = poseStack.last().pose();
		for (HospitalPayloads.GroundItemNetEntry entry : items) {
			double dx = entry.x() - cam.x;
			double dy = entry.y() - cam.y;
			double dz = entry.z() - cam.z;
			if (dx * dx + dy * dy + dz * dz > glowRSq) {
				continue;
			}
			float x0 = (float) (dx - 0.30);
			float y0 = (float) (dy + 0.01);
			float z0 = (float) (dz - 0.30);
			float x1 = x0 + 0.60f;
			float z1 = z0 + 0.60f;
			buf.addVertex(m, x0, y0, z0).setColor(1.0f, 0.96f, 0.72f, pulse);
			buf.addVertex(m, x1, y0, z0).setColor(1.0f, 0.96f, 0.72f, pulse);
			buf.addVertex(m, x1, y0, z0).setColor(1.0f, 0.96f, 0.72f, pulse);
			buf.addVertex(m, x1, y0, z1).setColor(1.0f, 0.96f, 0.72f, pulse);
			buf.addVertex(m, x1, y0, z1).setColor(1.0f, 0.96f, 0.72f, pulse);
			buf.addVertex(m, x0, y0, z1).setColor(1.0f, 0.96f, 0.72f, pulse);
			buf.addVertex(m, x0, y0, z1).setColor(1.0f, 0.96f, 0.72f, pulse);
			buf.addVertex(m, x0, y0, z0).setColor(1.0f, 0.96f, 0.72f, pulse);
		}
		com.mojang.blaze3d.vertex.MeshData mesh = buf.build();
		if (mesh != null) {
			com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(mesh);
		}
		com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
		com.mojang.blaze3d.systems.RenderSystem.disableBlend();
	}
}
