package com.hospital.client.screen;

import com.hospital.client.window.ClientVaultController;
import com.hospital.config.HospitalConfig.WindowSettings;
import com.hospital.network.HospitalPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * In-game admin GUI for tuning every window vault parameter live without restarting Minecraft.
 * Opened via /hospital windowconfig.
 */
public class WindowConfigScreen extends Screen {
	private double fastVaultSeconds;
	private double mediumVaultSeconds;
	private double slowVaultSeconds;
	private double doctorVaultSeconds;
	private double coneHalfAngleDeg;
	private int minSprintTicks;
	private double coneGraceBlocks;
	private double reachBlocks;
	private double loudNoiseRadiusBlocks;
	private double loudNoiseDurationSeconds;
	private int lockThreshold;
	private double lockSeconds;
	private boolean lockAffectsDoctor;
	private boolean disableVanillaJumpInMatch;

	private final List<Row> rows = new ArrayList<>();

	public WindowConfigScreen() {
		super(Component.translatable("hospital.screen.window_config.title"));
		loadFrom(ClientVaultController.getClientConfig().snapshotWindowSettings());
	}

	private void loadFrom(WindowSettings s) {
		this.fastVaultSeconds = s.fastVaultSeconds();
		this.mediumVaultSeconds = s.mediumVaultSeconds();
		this.slowVaultSeconds = s.slowVaultSeconds();
		this.doctorVaultSeconds = s.doctorVaultSeconds();
		this.coneHalfAngleDeg = s.coneHalfAngleDeg();
		this.minSprintTicks = s.minSprintTicks();
		this.coneGraceBlocks = s.coneGraceBlocks();
		this.reachBlocks = s.reachBlocks();
		this.loudNoiseRadiusBlocks = s.loudNoiseRadiusBlocks();
		this.loudNoiseDurationSeconds = s.loudNoiseDurationSeconds();
		this.lockThreshold = s.lockThreshold();
		this.lockSeconds = s.lockSeconds();
		this.lockAffectsDoctor = s.lockAffectsDoctor();
		this.disableVanillaJumpInMatch = s.disableVanillaJumpInMatch();
	}

	private WindowSettings toSettings() {
		return new WindowSettings(
				this.fastVaultSeconds,
				this.mediumVaultSeconds,
				this.slowVaultSeconds,
				this.doctorVaultSeconds,
				this.coneHalfAngleDeg,
				this.minSprintTicks,
				this.coneGraceBlocks,
				this.reachBlocks,
				this.loudNoiseRadiusBlocks,
				this.loudNoiseDurationSeconds,
				this.lockThreshold,
				this.lockSeconds,
				this.lockAffectsDoctor,
				this.disableVanillaJumpInMatch
		);
	}

	private record Row(String labelKey, int x, int y, Supplier<String> valueSupplier) {
	}

	@Override
	protected void init() {
		this.rows.clear();
		int colWidth = 196;
		int gap = 14;
		int leftX = this.width / 2 - colWidth - gap / 2;
		int rightX = this.width / 2 + gap / 2;
		int startY = 36;
		int rowH = 26;

		// Left column — speeds & cone
		addDoubleRow("hospital.cfg.fast_vault", leftX, startY + rowH * 0, colWidth, 0.05, 0.2, 5.0,
				() -> this.fastVaultSeconds, v -> this.fastVaultSeconds = v, "%.2fs");
		addDoubleRow("hospital.cfg.medium_vault", leftX, startY + rowH * 1, colWidth, 0.05, 0.2, 5.0,
				() -> this.mediumVaultSeconds, v -> this.mediumVaultSeconds = v, "%.2fs");
		addDoubleRow("hospital.cfg.slow_vault", leftX, startY + rowH * 2, colWidth, 0.10, 0.2, 5.0,
				() -> this.slowVaultSeconds, v -> this.slowVaultSeconds = v, "%.2fs");
		addDoubleRow("hospital.cfg.doctor_vault", leftX, startY + rowH * 3, colWidth, 0.05, 0.2, 5.0,
				() -> this.doctorVaultSeconds, v -> this.doctorVaultSeconds = v, "%.2fs");
		addDoubleRow("hospital.cfg.cone_angle", leftX, startY + rowH * 4, colWidth, 5.0, 10.0, 80.0,
				() -> this.coneHalfAngleDeg, v -> this.coneHalfAngleDeg = v, "%.0f°");
		addIntRow("hospital.cfg.sprint_ticks", leftX, startY + rowH * 5, colWidth, 1, 0, 20,
				() -> this.minSprintTicks, v -> this.minSprintTicks = v, "%dt");
		addDoubleRow("hospital.cfg.cone_grace", leftX, startY + rowH * 6, colWidth, 0.05, 0.0, 1.0,
				() -> this.coneGraceBlocks, v -> this.coneGraceBlocks = v, "%.2fb");

		// Right column — reach, noise, locks, toggles
		addDoubleRow("hospital.cfg.reach", rightX, startY + rowH * 0, colWidth, 0.05, 0.8, 3.5,
				() -> this.reachBlocks, v -> this.reachBlocks = v, "%.2fb");
		addDoubleRow("hospital.cfg.noise_radius", rightX, startY + rowH * 1, colWidth, 2.0, 5.0, 128.0,
				() -> this.loudNoiseRadiusBlocks, v -> this.loudNoiseRadiusBlocks = v, "%.0fb");
		addDoubleRow("hospital.cfg.noise_duration", rightX, startY + rowH * 2, colWidth, 0.5, 0.5, 15.0,
				() -> this.loudNoiseDurationSeconds, v -> this.loudNoiseDurationSeconds = v, "%.1fs");
		addIntRow("hospital.cfg.lock_threshold", rightX, startY + rowH * 3, colWidth, 1, 1, 20,
				() -> this.lockThreshold, v -> this.lockThreshold = v, "%d");
		addDoubleRow("hospital.cfg.lock_seconds", rightX, startY + rowH * 4, colWidth, 5.0, 3.0, 180.0,
				() -> this.lockSeconds, v -> this.lockSeconds = v, "%.0fs");

		addBoolRow("hospital.cfg.lock_doctor", rightX, startY + rowH * 5, colWidth,
				() -> this.lockAffectsDoctor, v -> this.lockAffectsDoctor = v);
		addBoolRow("hospital.cfg.disable_jump", rightX, startY + rowH * 6, colWidth,
				() -> this.disableVanillaJumpInMatch, v -> this.disableVanillaJumpInMatch = v);

		// Bottom action buttons
		int btnY = this.height - 32;
		int btnW = 110;
		addRenderableWidget(Button.builder(Component.translatable("hospital.screen.save"), b -> {
			ClientPlayNetworking.send(new HospitalPayloads.UpdateWindowConfigPayload(toSettings()));
			onClose();
		}).bounds(this.width / 2 - btnW - 60, btnY, btnW, 20).build());

		addRenderableWidget(Button.builder(Component.translatable("hospital.screen.defaults"), b -> {
			loadFrom(WindowSettings.defaults());
			this.rebuildWidgets();
		}).bounds(this.width / 2 - 55, btnY, btnW, 20).build());

		addRenderableWidget(Button.builder(Component.translatable("hospital.screen.cancel"), b -> onClose())
				.bounds(this.width / 2 + 60, btnY, btnW, 20).build());
	}

	private void addDoubleRow(
			String labelKey, int x, int y, int width,
			double step, double min, double max,
			Supplier<Double> getter, Consumer<Double> setter, String fmt
	) {
		this.rows.add(new Row(labelKey, x, y, () -> String.format(Locale.ROOT, fmt, getter.get())));
		int btnSize = 20;
		addRenderableWidget(Button.builder(Component.literal("-"), b -> {
			double next = Math.max(min, Math.round((getter.get() - step) * 100.0) / 100.0);
			setter.accept(next);
		}).bounds(x + width - btnSize * 2 - 42, y, btnSize, 20).build());

		addRenderableWidget(Button.builder(Component.literal("+"), b -> {
			double next = Math.min(max, Math.round((getter.get() + step) * 100.0) / 100.0);
			setter.accept(next);
		}).bounds(x + width - btnSize, y, btnSize, 20).build());
	}

	private void addIntRow(
			String labelKey, int x, int y, int width,
			int step, int min, int max,
			Supplier<Integer> getter, Consumer<Integer> setter, String fmt
	) {
		this.rows.add(new Row(labelKey, x, y, () -> String.format(Locale.ROOT, fmt, getter.get())));
		int btnSize = 20;
		addRenderableWidget(Button.builder(Component.literal("-"), b ->
				setter.accept(Math.max(min, getter.get() - step)))
				.bounds(x + width - btnSize * 2 - 42, y, btnSize, 20).build());
		addRenderableWidget(Button.builder(Component.literal("+"), b ->
				setter.accept(Math.min(max, getter.get() + step)))
				.bounds(x + width - btnSize, y, btnSize, 20).build());
	}

	private void addBoolRow(
			String labelKey, int x, int y, int width,
			Supplier<Boolean> getter, Consumer<Boolean> setter
	) {
		this.rows.add(new Row(labelKey, x, y, () -> ""));
		addRenderableWidget(Button.builder(boolText(getter.get()), b -> {
			boolean next = !getter.get();
			setter.accept(next);
			b.setMessage(boolText(next));
		}).bounds(x + width - 62, y, 62, 20).build());
	}

	private static Component boolText(boolean value) {
		return Component.translatable(value ? "hospital.screen.yes" : "hospital.screen.no");
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		graphics.drawCenteredString(this.font, this.title, this.width / 2, 14, 0xFFE6A0);
		int colWidth = 196;
		for (Row row : this.rows) {
			graphics.drawString(this.font, Component.translatable(row.labelKey()), row.x(), row.y() + 6, 0xE6F2FF, true);
			String val = row.valueSupplier().get();
			if (!val.isEmpty()) {
				int valW = this.font.width(val);
				graphics.drawString(this.font, val, row.x() + colWidth - 41 - valW / 2, row.y() + 6, 0xFFD966, true);
			}
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
