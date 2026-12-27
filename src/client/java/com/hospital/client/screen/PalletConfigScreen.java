package com.hospital.client.screen;

import com.hospital.client.window.ClientVaultController;
import com.hospital.config.HospitalConfig.PalletSettings;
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
 * In-game admin GUI for tuning every pallet parameter live without restarting Minecraft.
 * Opened via /hospital palletconfig.
 */
public class PalletConfigScreen extends Screen {
	private double stunSeconds;
	private double blindnessSeconds;
	private double stunWidthBlocks;
	private double stunLengthBlocks;
	private double breakSeconds;
	private double slowVaultSeconds;
	private double fastVaultSeconds;
	private double interactReachBlocks;
	private int dropAnimTicks;
	private boolean loudNoiseOnDrop;
	private boolean loudNoiseOnFastVault;

	private final List<Row> rows = new ArrayList<>();

	public PalletConfigScreen() {
		super(Component.translatable("hospital.screen.pallet_config.title"));
		loadFrom(ClientVaultController.getClientConfig().snapshotPalletSettings());
	}

	private void loadFrom(PalletSettings s) {
		this.stunSeconds = s.stunSeconds();
		this.blindnessSeconds = s.blindnessSeconds();
		this.stunWidthBlocks = s.stunWidthBlocks();
		this.stunLengthBlocks = s.stunLengthBlocks();
		this.breakSeconds = s.breakSeconds();
		this.slowVaultSeconds = s.slowVaultSeconds();
		this.fastVaultSeconds = s.fastVaultSeconds();
		this.interactReachBlocks = s.interactReachBlocks();
		this.dropAnimTicks = s.dropAnimTicks();
		this.loudNoiseOnDrop = s.loudNoiseOnDrop();
		this.loudNoiseOnFastVault = s.loudNoiseOnFastVault();
	}

	private PalletSettings toSettings() {
		return new PalletSettings(
				this.stunSeconds,
				this.blindnessSeconds,
				this.stunWidthBlocks,
				this.stunLengthBlocks,
				this.breakSeconds,
				this.slowVaultSeconds,
				this.fastVaultSeconds,
				this.interactReachBlocks,
				this.dropAnimTicks,
				this.loudNoiseOnDrop,
				this.loudNoiseOnFastVault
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
		int startY = 38;
		int rowH = 26;

		// Left column — stun & break
		addDoubleRow("hospital.pcfg.stun_seconds", leftX, startY + rowH * 0, colWidth, 0.25, 0.25, 10.0,
				() -> this.stunSeconds, v -> this.stunSeconds = v, "%.2fs");
		addDoubleRow("hospital.pcfg.blindness_seconds", leftX, startY + rowH * 1, colWidth, 0.25, 0.0, 10.0,
				() -> this.blindnessSeconds, v -> this.blindnessSeconds = v, "%.2fs");
		addDoubleRow("hospital.pcfg.stun_width", leftX, startY + rowH * 2, colWidth, 0.10, 1.0, 4.0,
				() -> this.stunWidthBlocks, v -> this.stunWidthBlocks = v, "%.2fb");
		addDoubleRow("hospital.pcfg.stun_length", leftX, startY + rowH * 3, colWidth, 0.10, 2.0, 5.0,
				() -> this.stunLengthBlocks, v -> this.stunLengthBlocks = v, "%.2fb");
		addDoubleRow("hospital.pcfg.break_seconds", leftX, startY + rowH * 4, colWidth, 0.10, 0.30, 8.0,
				() -> this.breakSeconds, v -> this.breakSeconds = v, "%.2fs");
		addIntRow("hospital.pcfg.drop_anim_ticks", leftX, startY + rowH * 5, colWidth, 1, 1, 20,
				() -> this.dropAnimTicks, v -> this.dropAnimTicks = v, "%dt");

		// Right column — vaults, reach & loud noise toggles
		addDoubleRow("hospital.pcfg.slow_vault", rightX, startY + rowH * 0, colWidth, 0.10, 0.20, 5.0,
				() -> this.slowVaultSeconds, v -> this.slowVaultSeconds = v, "%.2fs");
		addDoubleRow("hospital.pcfg.fast_vault", rightX, startY + rowH * 1, colWidth, 0.05, 0.20, 5.0,
				() -> this.fastVaultSeconds, v -> this.fastVaultSeconds = v, "%.2fs");
		addDoubleRow("hospital.pcfg.reach", rightX, startY + rowH * 2, colWidth, 0.05, 1.0, 3.5,
				() -> this.interactReachBlocks, v -> this.interactReachBlocks = v, "%.2fb");
		addBoolRow("hospital.pcfg.noise_drop", rightX, startY + rowH * 3, colWidth,
				() -> this.loudNoiseOnDrop, v -> this.loudNoiseOnDrop = v);
		addBoolRow("hospital.pcfg.noise_fast_vault", rightX, startY + rowH * 4, colWidth,
				() -> this.loudNoiseOnFastVault, v -> this.loudNoiseOnFastVault = v);

		// Bottom action buttons
		int btnY = this.height - 32;
		int btnW = 110;
		addRenderableWidget(Button.builder(Component.translatable("hospital.screen.save"), b -> {
			ClientPlayNetworking.send(new HospitalPayloads.UpdatePalletConfigPayload(toSettings()));
			onClose();
		}).bounds(this.width / 2 - btnW - 60, btnY, btnW, 20).build());

		addRenderableWidget(Button.builder(Component.translatable("hospital.screen.defaults"), b -> {
			loadFrom(PalletSettings.defaults());
			clearWidgets();
			init();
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
