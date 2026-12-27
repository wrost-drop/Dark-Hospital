package com.hospital.client.screen;

import com.hospital.client.state.ClientGameState;
import com.hospital.config.HospitalConfig;
import com.hospital.network.HospitalPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * Live admin configuration GUI for Phase 5 Escape Gameplay (/hospital escapeconfig).
 */
public class EscapeConfigScreen extends Screen {
	private EditBox maxItemsBox, fuelBox, rareBox, installBox, takeoffBox, ejectBox, screamRBox, screamSecBox;
	private EditBox elevBox, sewerBox, ventBox, pickupRBox, glowRBox, endingBox;
	private boolean consumeKeys, ejectInjures, autoEnd;
	private final long seedOverride;

	public EscapeConfigScreen() {
		super(Component.translatable("hospital.escape.config.title"));
		HospitalConfig.EscapeSettings s = ClientGameState.getEscapeConfig().snapshotEscapeSettings();
		this.consumeKeys = s.consumeKeysOnUnlock();
		this.ejectInjures = s.helicopterEjectInjuresSurvivors();
		this.autoEnd = s.autoEndMatchWhenAllResolved();
		this.seedOverride = s.escapeSeedOverride();
	}

	@Override
	protected void init() {
		HospitalConfig.EscapeSettings s = ClientGameState.getEscapeConfig().snapshotEscapeSettings();
		int cx = this.width / 2;
		int l = cx - 155;
		int r = cx + 10;
		this.maxItemsBox = field(l, 32, String.valueOf(s.survivorMaxObjectiveItems()));
		this.fuelBox = field(r, 32, String.valueOf(s.helicopterFuelRequired()));
		this.rareBox = field(l, 60, fmt(s.rareTier1DirectDropChance()));
		this.installBox = field(r, 60, fmt(s.helicopterInstallSeconds()));
		this.takeoffBox = field(l, 88, fmt(s.helicopterTakeoffDelaySeconds()));
		this.ejectBox = field(r, 88, fmt(s.helicopterEjectHoldSeconds()));
		this.screamRBox = field(l, 116, fmt(s.helicopterScreamBlockRadiusBlocks()));
		this.screamSecBox = field(r, 116, fmt(s.helicopterScreamBlockSeconds()));
		this.elevBox = field(l, 144, fmt(s.elevatorTravelSeconds()));
		this.sewerBox = field(r, 144, fmt(s.sewerActionSeconds()));
		this.ventBox = field(l, 172, fmt(s.ventTravelSeconds()));
		this.pickupRBox = field(r, 172, fmt(s.groundItemPickupReachBlocks()));
		this.glowRBox = field(l, 200, fmt(s.groundItemGlowRadiusBlocks()));
		this.endingBox = field(r, 200, fmt(s.matchEndingDurationSeconds()));

		addRenderableWidget(Button.builder(toggle("Keys", this.consumeKeys), b -> {
			this.consumeKeys = !this.consumeKeys;
			b.setMessage(toggle("Keys", this.consumeKeys));
		}).bounds(cx - 155, 224, 100, 20).build());
		addRenderableWidget(Button.builder(toggle("EjectDmg", this.ejectInjures), b -> {
			this.ejectInjures = !this.ejectInjures;
			b.setMessage(toggle("EjectDmg", this.ejectInjures));
		}).bounds(cx - 50, 224, 100, 20).build());
		addRenderableWidget(Button.builder(toggle("AutoEnd", this.autoEnd), b -> {
			this.autoEnd = !this.autoEnd;
			b.setMessage(toggle("AutoEnd", this.autoEnd));
		}).bounds(cx + 55, 224, 100, 20).build());

		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> saveAndClose())
				.bounds(cx - 102, this.height - 28, 98, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> this.onClose())
				.bounds(cx + 4, this.height - 28, 98, 20).build());
	}

	private EditBox field(int x, int y, String val) {
		EditBox box = new EditBox(this.font, x + 76, y, 68, 16, Component.empty());
		box.setValue(val);
		addRenderableWidget(box);
		return box;
	}

	private Component toggle(String label, boolean on) {
		return Component.literal(label + ": " + (on ? "ON" : "OFF"));
	}

	private void saveAndClose() {
		HospitalConfig.EscapeSettings s = new HospitalConfig.EscapeSettings(
				parseI(this.maxItemsBox, 3),
				2,
				parseD(this.rareBox, 0.15),
				this.consumeKeys,
				parseD(this.elevBox, 10.0),
				2.0,
				parseI(this.fuelBox, 5),
				parseD(this.installBox, 1.0),
				parseD(this.takeoffBox, 2.5),
				parseD(this.ejectBox, 2.0),
				this.ejectInjures,
				parseD(this.screamRBox, 8.0),
				parseD(this.screamSecBox, 10.0),
				parseD(this.sewerBox, 2.0),
				parseD(this.ventBox, 3.0),
				parseD(this.pickupRBox, 2.6),
				parseD(this.glowRBox, 10.0),
				this.autoEnd,
				parseD(this.endingBox, 8.0),
				this.seedOverride
		);
		ClientPlayNetworking.send(new HospitalPayloads.UpdateEscapeConfigPayload(s));
		this.onClose();
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		int cx = this.width / 2;
		int l = cx - 155;
		int r = cx + 10;
		g.drawCenteredString(this.font, this.title, cx, 10, 0xFFFFFF);
		g.drawString(this.font, "Slots", l, 36, 0xDDDDDD);
		g.drawString(this.font, "Fuel", r, 36, 0xDDDDDD);
		g.drawString(this.font, "Rare%", l, 64, 0xDDDDDD);
		g.drawString(this.font, "Install s", r, 64, 0xDDDDDD);
		g.drawString(this.font, "Takeoff s", l, 92, 0xDDDDDD);
		g.drawString(this.font, "Eject s", r, 92, 0xDDDDDD);
		g.drawString(this.font, "Scream R", l, 120, 0xDDDDDD);
		g.drawString(this.font, "Block s", r, 120, 0xDDDDDD);
		g.drawString(this.font, "Elev s", l, 148, 0xDDDDDD);
		g.drawString(this.font, "Sewer s", r, 148, 0xDDDDDD);
		g.drawString(this.font, "Vent s", l, 176, 0xDDDDDD);
		g.drawString(this.font, "Pickup R", r, 176, 0xDDDDDD);
		g.drawString(this.font, "Glow R", l, 204, 0xDDDDDD);
		g.drawString(this.font, "End s", r, 204, 0xDDDDDD);
	}

	private static double parseD(EditBox b, double def) {
		try {
			return Double.parseDouble(b.getValue().trim());
		} catch (Exception e) {
			return def;
		}
	}

	private static int parseI(EditBox b, int def) {
		try {
			return Integer.parseInt(b.getValue().trim());
		} catch (Exception e) {
			return def;
		}
	}

	private static String fmt(double v) {
		return String.format(Locale.ROOT, "%.2f", v);
	}
}
