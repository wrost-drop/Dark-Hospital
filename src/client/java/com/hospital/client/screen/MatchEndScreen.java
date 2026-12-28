package com.hospital.client.screen;

import com.hospital.client.render.PlayerHead3DRenderer;
import com.hospital.client.state.ClientGameState;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.network.HospitalPayloads;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/**
 * Post-match results screen displaying outcome, match duration, 3D Survivor heads,
 * chair stages, escape route, and live return-to-lobby countdown.
 */
public class MatchEndScreen extends Screen {
	private final HospitalPayloads.MatchEndPayload payload;

	public MatchEndScreen(HospitalPayloads.MatchEndPayload payload) {
		super(Component.translatable("hospital.end.title"));
		this.payload = payload;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void init() {
		this.addRenderableWidget(Button.builder(
				Component.translatable("hospital.screen.close"),
				btn -> this.onClose()
		).bounds(this.width / 2 - 55, this.height - 32, 110, 20).build());
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		g.fill(0, 0, this.width, this.height, 0xD8090C11);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);

		int cx = this.width / 2;
		String outcomeKey;
		int outcomeColor;
		switch (this.payload.outcome()) {
			case "DOCTOR_WIN" -> {
				outcomeKey = "hospital.end.outcome.doctor_win";
				outcomeColor = 0xFFFF5A5F;
			}
			case "SURVIVORS_WIN" -> {
				outcomeKey = "hospital.end.outcome.survivors_win";
				outcomeColor = 0xFF6CE59A;
			}
			default -> {
				outcomeKey = "hospital.end.outcome.draw";
				outcomeColor = 0xFFFFD166;
			}
		}

		// Big outcome header
		g.pose().pushPose();
		g.pose().translate(cx, 22, 0);
		g.pose().scale(1.6f, 1.6f, 1.0f);
		g.drawCenteredString(this.font, Component.translatable(outcomeKey), 0, 0, outcomeColor);
		g.pose().popPose();

		int totalSec = Math.max(0, this.payload.durationTicks() / 20);
		String timeStr = String.format(Locale.ROOT, "%02d:%02d", totalSec / 60, totalSec % 60);
		g.drawCenteredString(this.font,
				Component.translatable("hospital.end.summary",
						timeStr,
						this.payload.escapedCount(),
						this.payload.deadCount(),
						this.payload.totalSurvivors()),
				cx, 46, 0xFFC9D4E2);

		// Player rows (supports Doctor + up to 6 Survivors cleanly)
		List<HospitalPayloads.MatchEndPlayerEntry> players = this.payload.players();
		int panelW = Math.min(360, this.width - 36);
		int px = cx - panelW / 2;
		int rowH = players.size() >= 6 ? 24 : 28;
		int gap = 4;
		int y = 66;

		for (HospitalPayloads.MatchEndPlayerEntry entry : players) {
			if (y + rowH > this.height - 54) {
				break;
			}
			boolean isDoc = PlayerRole.fromId(entry.role()) == PlayerRole.DOCTOR;
			SurvivorHealthState hs;
			try {
				hs = SurvivorHealthState.valueOf(entry.healthState());
			} catch (IllegalArgumentException ex) {
				hs = SurvivorHealthState.HEALTHY;
			}
			int border = isDoc ? 0xFFC93434 : (hs == SurvivorHealthState.ESCAPED ? 0xFF38B86A : 0xFF3E4856);
			g.fill(px - 1, y - 1, px + panelW + 1, y + rowH + 1, border);
			g.fill(px, y, px + panelW, y + rowH, 0xDD11161E);

			if (!isDoc) {
				float tr = hs == SurvivorHealthState.DEAD ? 0.45f : 1.0f;
				float tg = hs == SurvivorHealthState.DEAD ? 0.45f : 1.0f;
				float tb = hs == SurvivorHealthState.DEAD ? 0.48f : 1.0f;
				PlayerHead3DRenderer.render(g, entry.id(), px + 4, y + (rowH - 20) / 2, 20, tr, tg, tb, 1.0f);
			} else {
				g.drawString(this.font, "✦", px + 10, y + (rowH - 8) / 2, 0xFFFF5A5F, true);
			}

			g.drawString(this.font, entry.name(), px + 28, y + (rowH - 8) / 2,
					isDoc ? 0xFFFF8888 : 0xFFF0F4FA, false);

			Component rightText;
			int rightColor;
			if (isDoc) {
				rightText = Component.translatable("hospital.role.doctor");
				rightColor = 0xFFFF6B6B;
			} else if (hs == SurvivorHealthState.ESCAPED) {
				String routeKey = switch (entry.escapeRoute()) {
					case "HELICOPTER" -> "hospital.end.route.helicopter";
					case "ELEVATOR", "ELEVATOR_WEST", "ELEVATOR_EAST" -> "hospital.end.route.elevator";
					case "SEWER" -> "hospital.end.route.sewer";
					case "HATCH" -> "hospital.end.route.hatch";
					case "BROKEN_WINDOW" -> "hospital.end.route.broken_window";
					default -> "hospital.hud.escaped_short";
				};
				rightText = Component.translatable(routeKey);
				rightColor = 0xFF6CE59A;
			} else {
				rightText = Component.translatable("hospital.end.chair_stages_fmt", entry.chairStages());
				rightColor = 0xFFE06C75;
			}
			int rw = this.font.width(rightText);
			g.drawString(this.font, rightText, px + panelW - rw - 8, y + (rowH - 8) / 2, rightColor, false);
			y += rowH + gap;
		}

		int retSecs = Math.max(0, (int) Math.ceil(ClientGameState.getMatchEndTicksRemaining() / 20.0));
		g.drawCenteredString(this.font,
				Component.translatable("hospital.end.returning", retSecs),
				cx, this.height - 48, 0xFF9AA8BC);
	}
}
