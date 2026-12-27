package com.hospital.client.screen;

import com.hospital.network.HospitalPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Unified dark-medical Config Hub opened from lobby_config_button.
 * Backed by an extensible list covering all 5 existing configs (easy to extend in future phases).
 */
public class ConfigHubScreen extends Screen {
	public record ConfigEntry(String id, String titleKey, String descKey, int accentColor) {
	}

	private static final List<ConfigEntry> ENTRIES = List.of(
			new ConfigEntry("doctor", "hospital.confighub.doctor.title", "hospital.confighub.doctor.desc", 0xFFE63946),
			new ConfigEntry("combat", "hospital.confighub.combat.title", "hospital.confighub.combat.desc", 0xFFF4A261),
			new ConfigEntry("pallet", "hospital.confighub.pallet.title", "hospital.confighub.pallet.desc", 0xFFB08968),
			new ConfigEntry("window", "hospital.confighub.window.title", "hospital.confighub.window.desc", 0xFFE9C46A),
			new ConfigEntry("escape", "hospital.confighub.escape.title", "hospital.confighub.escape.desc", 0xFF4CC9F0)
	);

	public ConfigHubScreen() {
		super(Component.translatable("hospital.confighub.title"));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		int btnW = Math.min(280, this.width - 40);
		int rowH = 26;
		int gap = 8;
		int startY = Math.max(44, (this.height - (ENTRIES.size() * (rowH + gap) + 34)) / 2);

		for (int i = 0; i < ENTRIES.size(); i++) {
			ConfigEntry entry = ENTRIES.get(i);
			int y = startY + i * (rowH + gap);
			this.addRenderableWidget(Button.builder(
					Component.translatable(entry.titleKey()),
					btn -> ClientPlayNetworking.send(new HospitalPayloads.OpenConfigScreenRequestPayload(entry.id()))
			).bounds(cx - btnW / 2, y, btnW, rowH).build());
		}

		this.addRenderableWidget(Button.builder(
				Component.translatable("hospital.screen.close"),
				btn -> this.onClose()
		).bounds(cx - 55, startY + ENTRIES.size() * (rowH + gap) + 10, 110, 20).build());
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		g.fill(0, 0, this.width, this.height, 0xBB090D12);
		int cx = this.width / 2;
		int btnW = Math.min(280, this.width - 40);
		int panelPad = 18;
		int rowH = 26;
		int gap = 8;
		int startY = Math.max(44, (this.height - (ENTRIES.size() * (rowH + gap) + 34)) / 2);
		int panelTop = startY - 30;
		int panelBot = startY + ENTRIES.size() * (rowH + gap) + 40;

		g.fill(cx - btnW / 2 - panelPad - 1, panelTop - 1, cx + btnW / 2 + panelPad + 1, panelBot + 1, 0xFF3E4856);
		g.fill(cx - btnW / 2 - panelPad, panelTop, cx + btnW / 2 + panelPad, panelBot, 0xEE0F141B);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);

		int cx = this.width / 2;
		int btnW = Math.min(280, this.width - 40);
		int rowH = 26;
		int gap = 8;
		int startY = Math.max(44, (this.height - (ENTRIES.size() * (rowH + gap) + 34)) / 2);
		int panelTop = startY - 30;

		g.drawCenteredString(this.font, this.title, cx, panelTop + 10, 0xFFF0F4FA);

		// Colored left accent stripe on each button row
		for (int i = 0; i < ENTRIES.size(); i++) {
			ConfigEntry entry = ENTRIES.get(i);
			int y = startY + i * (rowH + gap);
			int x = cx - btnW / 2;
			g.fill(x - 4, y + 1, x - 1, y + rowH - 1, entry.accentColor() | 0xFF000000);
		}
	}
}
