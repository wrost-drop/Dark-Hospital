package com.hospital.client.screen;

import com.hospital.client.HospitalModClient;
import com.hospital.client.doctor.ClientDoctorAbilityController;
import com.hospital.client.render.GroundItemRenderer;
import com.hospital.client.state.ClientGameState;
import com.hospital.client.window.ClientVaultController;
import com.hospital.config.HospitalConfig;
import com.hospital.objective.ObjectiveItemType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Identical 7-tab gameplay guide for both Survivors and Doctor.
 * Dynamically interpolates live HospitalConfig timings and bound key names.
 */
public class GuideScreen extends Screen {
	private static final String[] TAB_KEYS = {
			"hospital.guide.tab.pallets",
			"hospital.guide.tab.windows",
			"hospital.guide.tab.chairs",
			"hospital.guide.tab.doctor",
			"hospital.guide.tab.escapes",
			"hospital.guide.tab.items",
			"hospital.guide.tab.controls"
	};

	private final Screen parent;
	private int activeTab = 0;
	private int scrollOffset = 0;

	public GuideScreen(Screen parent) {
		super(Component.translatable("hospital.guide.title"));
		this.parent = parent;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void init() {
		int tabW = 114;
		int x = 12;
		int y = 34;
		for (int i = 0; i < TAB_KEYS.length; i++) {
			final int idx = i;
			this.addRenderableWidget(Button.builder(
					Component.translatable(TAB_KEYS[i]),
					btn -> {
						this.activeTab = idx;
						this.scrollOffset = 0;
					}
			).bounds(x, y + i * 24, tabW, 20).build());
		}

		this.addRenderableWidget(Button.builder(
				Component.translatable("hospital.guide.back"),
				btn -> this.onClose()
		).bounds(x, this.height - 30, tabW, 20).build());
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().setScreen(this.parent);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		this.scrollOffset = Math.max(0, this.scrollOffset - (int) (scrollY * 18));
		return true;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		g.fill(0, 0, this.width, this.height, 0xDD090D12);
		int contentX = 138;
		int contentY = 34;
		int contentW = Math.max(160, this.width - contentX - 16);
		int contentH = Math.max(100, this.height - contentY - 16);

		g.fill(contentX - 1, contentY - 1, contentX + contentW + 1, contentY + contentH + 1, 0xFF3E4856);
		g.fill(contentX, contentY, contentX + contentW, contentY + contentH, 0xEE0F141B);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);

		g.drawString(this.font, this.title, 14, 14, 0xFFF0F4FA, true);

		int contentX = 138;
		int contentY = 34;
		int contentW = Math.max(160, this.width - contentX - 16);
		int contentH = Math.max(100, this.height - contentY - 16);

		// Highlight active tab border
		g.fill(10, 34 + this.activeTab * 24, 12, 34 + this.activeTab * 24 + 20, 0xFF7AD7F0);

		g.enableScissor(contentX + 4, contentY + 4, contentX + contentW - 4, contentY + contentH - 4);
		int drawY = contentY + 10 - this.scrollOffset;

		if (this.activeTab == 5) {
			// Items tab: render every ObjectiveItemType with its real icon + type + consumable badge + desc
			g.drawString(this.font, Component.translatable("hospital.guide.tab.items"), contentX + 10, drawY, 0xFFFDF0A6, true);
			drawY += 16;
			for (ObjectiveItemType type : ObjectiveItemType.values()) {
				String id = type.getId();
				g.renderItem(GroundItemRenderer.cachedStack(type), contentX + 10, drawY);
				g.drawString(this.font, Component.translatable("item.hospital." + id), contentX + 30, drawY + 1, 0xFFF0F4FA, true);
				boolean cons = SharedMenuScreen.isConsumable(type);
				g.drawString(this.font,
						Component.translatable("hospital.item.type." + id)
								.append(" · ")
								.append(Component.translatable(cons ? "hospital.item.meta.consumed" : "hospital.item.meta.reusable")),
						contentX + 30, drawY + 11, cons ? 0xFFFFB4B4 : 0xFF8EF5A8, false);
				int ty = drawY + 23;
				for (FormattedCharSequence line : this.font.split(Component.translatable("hospital.item.desc." + id), contentW - 44)) {
					g.drawString(this.font, line, contentX + 30, ty, 0xFFC8D3E0, false);
					ty += 10;
				}
				drawY = ty + 8;
			}
		} else {
			List<Component> lines = buildTabLines(this.activeTab);
			for (int i = 0; i < lines.size(); i++) {
				int color = (i == 0) ? 0xFFFDF0A6 : 0xFFD5DFEA;
				for (FormattedCharSequence wrapped : this.font.split(lines.get(i), contentW - 22)) {
					g.drawString(this.font, wrapped, contentX + 10, drawY, color, i == 0);
					drawY += 11;
				}
				drawY += 4;
			}
		}
		g.disableScissor();
	}

	private List<Component> buildTabLines(int tab) {
		HospitalConfig w = ClientVaultController.getClientConfig();
		HospitalConfig c = com.hospital.client.camera.ClientCameraController.getClientConfig();
		HospitalConfig d = ClientGameState.getDoctorConfig();
		HospitalConfig e = ClientGameState.getEscapeConfig();
		Minecraft mc = Minecraft.getInstance();
		String screamKey = ClientDoctorAbilityController.getScreamKeyDisplayName(mc);

		List<Component> list = new ArrayList<>();
		switch (tab) {
			case 0 -> {
				list.add(Component.translatable("hospital.guide.tab.pallets"));
				list.add(Component.translatable("hospital.guide.pallets.body1", fmt(w.palletStunSeconds), fmt(w.palletStunBlindnessSeconds)));
				list.add(Component.translatable("hospital.guide.pallets.body2", fmt(w.palletBreakSeconds)));
				list.add(Component.translatable("hospital.guide.pallets.body3", fmt(w.palletFastVaultSeconds), fmt(w.palletSlowVaultSeconds)));
			}
			case 1 -> {
				list.add(Component.translatable("hospital.guide.tab.windows"));
				list.add(Component.translatable("hospital.guide.windows.body1",
						fmt(w.survivorFastVaultSeconds), fmt(w.survivorMediumVaultSeconds), fmt(w.survivorSlowVaultSeconds)));
				list.add(Component.translatable("hospital.guide.windows.body2", fmt(w.doctorVaultSeconds)));
				list.add(Component.translatable("hospital.guide.windows.body3", w.windowVaultLockThreshold, fmt(w.windowVaultLockSeconds)));
			}
			case 2 -> {
				list.add(Component.translatable("hospital.guide.tab.chairs"));
				list.add(Component.translatable("hospital.guide.chairs.body1", fmt(c.chairStageSeconds), fmt(c.chairRescueSeconds)));
				list.add(Component.translatable("hospital.guide.chairs.body2", fmt(c.chairSkillCheckFailPenaltySeconds)));
				list.add(Component.translatable("hospital.guide.chairs.body3", fmt(c.healDurationSeconds), fmt(c.postRescueInvulnerabilitySeconds)));
			}
			case 3 -> {
				list.add(Component.translatable("hospital.guide.tab.doctor"));
				list.add(Component.translatable("hospital.guide.doctor.body1", fmt(c.lungeDistanceBlocks), fmt(c.doctorHitLockSeconds)));
				list.add(Component.translatable("hospital.guide.doctor.body2", fmt(d.dischargeChargeSeconds), fmt(d.dischargeRangeBlocks), fmt(d.dischargeBlockInteractSeconds), fmt(d.dischargeCooldownSeconds)));
				list.add(Component.translatable("hospital.guide.doctor.body3", screamKey, fmt(d.wailingScreamChargeSeconds), fmt(d.wailingScreamCooldownSeconds)));
				list.add(Component.translatable("hospital.guide.doctor.body4", fmt(d.terrorRadiusBlocks), fmt(d.redStainLengthBlocks), fmt(d.redStainWidthBlocks)));
			}
			case 4 -> {
				list.add(Component.translatable("hospital.guide.tab.escapes"));
				list.add(Component.translatable("hospital.guide.escapes.heli", e.helicopterFuelRequired, fmt(e.helicopterTakeoffDelaySeconds)));
				list.add(Component.translatable("hospital.guide.escapes.elev", fmt(e.elevatorTravelSeconds)));
				list.add(Component.translatable("hospital.guide.escapes.sewer", fmt(e.sewerActionSeconds)));
				list.add(Component.translatable("hospital.guide.escapes.vent", fmt(e.ventTravelSeconds)));
			}
			default -> {
				list.add(Component.translatable("hospital.guide.tab.controls"));
				list.add(Component.translatable("hospital.guide.controls.body1",
						HospitalModClient.pickupKey.getTranslatedKeyMessage().getString(),
						mc.options.keyDrop.getTranslatedKeyMessage().getString(),
						HospitalModClient.sharedMenuKey.getTranslatedKeyMessage().getString()));
				list.add(Component.translatable("hospital.guide.controls.body2",
						mc.options.keyJump.getTranslatedKeyMessage().getString(),
						mc.options.keyUse.getTranslatedKeyMessage().getString(),
						screamKey));
				list.add(Component.translatable("hospital.guide.controls.body3"));
			}
		}
		return list;
	}

	private static String fmt(double v) {
		return v == Math.rint(v)
				? String.format(Locale.ROOT, "%.0f", v)
				: String.format(Locale.ROOT, "%.1f", v);
	}
}
