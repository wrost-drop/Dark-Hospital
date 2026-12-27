package com.hospital.client.render;

import com.hospital.aura.ExitStatus;
import com.hospital.chair.ChairOccupancy;
import com.hospital.client.HospitalModClient;
import com.hospital.client.aura.ClientAuraManager;
import com.hospital.client.chair.ClientChairController;
import com.hospital.client.state.ClientGameState;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Unified through-wall block aura renderer (max 2 GPU draws per frame: QUADS + DEBUG_LINES):
 * - RED: OCCUPIED_ALIVE Electric Chairs -> visible to BOTH free Survivors and Doctor
 * - RED: ExitAuraMarker positions -> visible to Doctor map-wide (and in LOBBY for builder)
 * - YELLOW: cached nearby usable Windows & Pallets (8b) -> visible to Survivors
 */
public final class WorldAuraRenderer {
	private WorldAuraRenderer() {
	}

	public static void render(WorldRenderContext context) {
		PoseStack poseStack = context.matrixStack();
		Camera camera = context.camera();
		Minecraft mc = Minecraft.getInstance();
		if (poseStack == null || camera == null || mc.level == null) {
			return;
		}

		MatchState matchState = HospitalModClient.getMatchState();
		if (matchState != MatchState.ACTIVE) {
			return;
		}
		PlayerRole role = HospitalModClient.getPlayerRole();
		boolean showChairs = ClientAuraManager.shouldShowChairAuraToRole(role) && !ClientChairController.getTrackedChairs().isEmpty();
		boolean showExits = ClientAuraManager.shouldShowExitAuraToRole(matchState, role) && !ClientGameState.getExitMarkers().isEmpty();
		List<ClientAuraManager.ChaseBlockBox> chaseBoxes = ClientAuraManager.getCachedChaseBoxes();
		boolean showChase = role == PlayerRole.SURVIVOR && !chaseBoxes.isEmpty();

		if (!showChairs && !showExits && !showChase) {
			return;
		}

		Vec3 camPos = camera.getPosition();
		float pulse = 0.20f + 0.10f * (float) Math.sin((mc.level.getGameTime() + context.tickCounter().getGameTimeDeltaPartialTick(false)) * 0.20);
		Matrix4f mat = poseStack.last().pose();

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableDepthTest();
		RenderSystem.disableCull();
		RenderSystem.depthMask(false);
		RenderSystem.setShader(GameRenderer::getPositionColorShader);

		Tesselator tess = Tesselator.getInstance();

		// Pass 1: Soft translucent fill quads
		BufferBuilder quadBuf = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		boolean emittedQuads = false;

		if (showChairs) {
			for (BlockPos pos : ClientChairController.getTrackedChairs()) {
				ClientChairController.ChairInfo info = ClientChairController.getChairInfo(pos);
				if (info == null || info.occupancy != ChairOccupancy.OCCUPIED_ALIVE) {
					continue;
				}
				float r = info.stage >= 2 ? 1.0f : 0.93f;
				float g = info.stage >= 2 ? 0.10f : 0.17f;
				float b = 0.12f;
				float x0 = (float) (pos.getX() + 0.10 - camPos.x);
				float y0 = (float) (pos.getY() - camPos.y);
				float z0 = (float) (pos.getZ() + 0.10 - camPos.z);
				addBoxQuads(quadBuf, mat, x0, y0, z0, x0 + 0.80f, y0 + 1.95f, z0 + 0.80f, r, g, b, pulse + 0.08f);
				emittedQuads = true;
			}
		}

		if (showExits) {
			for (ClientGameState.ExitMarkerSnapshot exit : ClientGameState.getExitMarkers()) {
				BlockPos pos = exit.pos();
				float r = exit.status() == ExitStatus.DEPARTED ? 0.55f : 0.90f;
				float g = exit.status() == ExitStatus.READY ? 0.25f : 0.16f;
				float b = 0.16f;
				float x0 = (float) (pos.getX() + 0.08 - camPos.x);
				float y0 = (float) (pos.getY() - camPos.y);
				float z0 = (float) (pos.getZ() + 0.08 - camPos.z);
				addBoxQuads(quadBuf, mat, x0, y0, z0, x0 + 0.84f, y0 + 1.85f, z0 + 0.84f, r, g, b, pulse * 0.85f);
				emittedQuads = true;
			}
		}

		if (showChase) {
			for (ClientAuraManager.ChaseBlockBox box : chaseBoxes) {
				addBoxQuads(
						quadBuf, mat,
						(float) (box.minX() - camPos.x), (float) (box.minY() - camPos.y), (float) (box.minZ() - camPos.z),
						(float) (box.maxX() - camPos.x), (float) (box.maxY() - camPos.y), (float) (box.maxZ() - camPos.z),
						1.0f, 0.83f, 0.23f, 0.14f
				);
				emittedQuads = true;
			}
		}

		MeshData quadMesh = quadBuf.build();
		if (quadMesh != null) {
			BufferUploader.drawWithShader(quadMesh);

			// Pass 2: Crisp DbD-style outline edges
			BufferBuilder lineBuf = tess.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);

			if (showChairs) {
				for (BlockPos pos : ClientChairController.getTrackedChairs()) {
					ClientChairController.ChairInfo info = ClientChairController.getChairInfo(pos);
					if (info == null || info.occupancy != ChairOccupancy.OCCUPIED_ALIVE) {
						continue;
					}
					float x0 = (float) (pos.getX() + 0.10 - camPos.x);
					float y0 = (float) (pos.getY() - camPos.y);
					float z0 = (float) (pos.getZ() + 0.10 - camPos.z);
					addBoxEdges(lineBuf, mat, x0, y0, z0, x0 + 0.80f, y0 + 1.95f, z0 + 0.80f, 1.0f, 0.18f, 0.18f, 0.95f);
				}
			}

			if (showExits) {
				for (ClientGameState.ExitMarkerSnapshot exit : ClientGameState.getExitMarkers()) {
					BlockPos pos = exit.pos();
					float x0 = (float) (pos.getX() + 0.08 - camPos.x);
					float y0 = (float) (pos.getY() - camPos.y);
					float z0 = (float) (pos.getZ() + 0.08 - camPos.z);
					addBoxEdges(lineBuf, mat, x0, y0, z0, x0 + 0.84f, y0 + 1.85f, z0 + 0.84f, 0.95f, 0.22f, 0.22f, 0.90f);
				}
			}

			if (showChase) {
				for (ClientAuraManager.ChaseBlockBox box : chaseBoxes) {
					addBoxEdges(
							lineBuf, mat,
							(float) (box.minX() - camPos.x), (float) (box.minY() - camPos.y), (float) (box.minZ() - camPos.z),
							(float) (box.maxX() - camPos.x), (float) (box.maxY() - camPos.y), (float) (box.maxZ() - camPos.z),
							1.0f, 0.85f, 0.25f, 0.90f
					);
				}
			}

			MeshData lineMesh = lineBuf.build();
			if (lineMesh != null) {
				BufferUploader.drawWithShader(lineMesh);
			}
		}

		RenderSystem.depthMask(true);
		RenderSystem.enableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.disableBlend();
	}

	private static void addBoxQuads(
			BufferBuilder buf, Matrix4f m,
			float x0, float y0, float z0, float x1, float y1, float z1,
			float r, float g, float b, float a
	) {
		buf.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
		buf.addVertex(m, x1, y0, z0).setColor(r, g, b, a);
		buf.addVertex(m, x1, y1, z0).setColor(r, g, b, a);
		buf.addVertex(m, x0, y1, z0).setColor(r, g, b, a);

		buf.addVertex(m, x1, y0, z1).setColor(r, g, b, a);
		buf.addVertex(m, x0, y0, z1).setColor(r, g, b, a);
		buf.addVertex(m, x0, y1, z1).setColor(r, g, b, a);
		buf.addVertex(m, x1, y1, z1).setColor(r, g, b, a);

		buf.addVertex(m, x0, y0, z1).setColor(r, g, b, a);
		buf.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
		buf.addVertex(m, x0, y1, z0).setColor(r, g, b, a);
		buf.addVertex(m, x0, y1, z1).setColor(r, g, b, a);

		buf.addVertex(m, x1, y0, z0).setColor(r, g, b, a);
		buf.addVertex(m, x1, y0, z1).setColor(r, g, b, a);
		buf.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
		buf.addVertex(m, x1, y1, z0).setColor(r, g, b, a);

		buf.addVertex(m, x0, y1, z0).setColor(r, g, b, a);
		buf.addVertex(m, x1, y1, z0).setColor(r, g, b, a);
		buf.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
		buf.addVertex(m, x0, y1, z1).setColor(r, g, b, a);
	}

	private static void addBoxEdges(
			BufferBuilder buf, Matrix4f m,
			float x0, float y0, float z0, float x1, float y1, float z1,
			float r, float g, float b, float a
	) {
		edge(buf, m, x0, y0, z0, x1, y0, z0, r, g, b, a);
		edge(buf, m, x1, y0, z0, x1, y0, z1, r, g, b, a);
		edge(buf, m, x1, y0, z1, x0, y0, z1, r, g, b, a);
		edge(buf, m, x0, y0, z1, x0, y0, z0, r, g, b, a);

		edge(buf, m, x0, y1, z0, x1, y1, z0, r, g, b, a);
		edge(buf, m, x1, y1, z0, x1, y1, z1, r, g, b, a);
		edge(buf, m, x1, y1, z1, x0, y1, z1, r, g, b, a);
		edge(buf, m, x0, y1, z1, x0, y1, z0, r, g, b, a);

		edge(buf, m, x0, y0, z0, x0, y1, z0, r, g, b, a);
		edge(buf, m, x1, y0, z0, x1, y1, z0, r, g, b, a);
		edge(buf, m, x1, y0, z1, x1, y1, z1, r, g, b, a);
		edge(buf, m, x0, y0, z1, x0, y1, z1, r, g, b, a);
	}

	private static void edge(
			BufferBuilder buf, Matrix4f m,
			float x0, float y0, float z0, float x1, float y1, float z1,
			float r, float g, float b, float a
	) {
		buf.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
		buf.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
	}
}
