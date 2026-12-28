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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Live admin configuration GUI for Escape Gameplay & Special Items (/hospital escapeconfig).
 * Preserves unsaved edits across both pages and window resizes:
 * Page 0: Escapes & Match End | Page 1: Medkit & Pebble
 */
public class EscapeConfigScreen extends Screen {
	private final List<EditBox> page1Boxes = new ArrayList<>();
	private final List<String> page1LabelKeys = new ArrayList<>();
	private int page = 0;

	private int maxItems, fuelRequired, medkitCharges, medkitSpawn, pebbleSpawn;
	private double rareChance, installSec, takeoffSec, ejectSec, screamR, screamSec;
	private double elevSec, sewerSec, ventSec, pickupR, glowR, endingSec;
	private double medkitSpeed, pebbleStunSec, pebbleSpeed;
	private boolean consumeKeys, ejectInjures, autoEnd;
	private long seedOverride;

	private EditBox maxItemsBox, fuelBox, rareBox, installBox, takeoffBox, ejectBox, screamRBox, screamSecBox;
	private EditBox elevBox, sewerBox, ventBox, pickupRBox, glowRBox, endingBox;
	private EditBox medkitChargesBox, medkitSpeedBox, medkitSpawnBox, pebbleSpawnBox, pebbleStunBox, pebbleSpeedBox;

	public EscapeConfigScreen() {
		super(Component.translatable("hospital.escape.config.title"));
		loadDraft(ClientGameState.getEscapeConfig().snapshotEscapeSettings());
	}

	private void loadDraft(HospitalConfig.EscapeSettings s) {
		this.maxItems = s.survivorMaxObjectiveItems();
		this.rareChance = s.rareTier1DirectDropChance();
		this.consumeKeys = s.consumeKeysOnUnlock();
		this.elevSec = s.elevatorTravelSeconds();
		this.fuelRequired = s.helicopterFuelRequired();
		this.installSec = s.helicopterInstallSeconds();
		this.takeoffSec = s.helicopterTakeoffDelaySeconds();
		this.ejectSec = s.helicopterEjectHoldSeconds();
		this.ejectInjures = s.helicopterEjectInjuresSurvivors();
		this.screamR = s.helicopterScreamBlockRadiusBlocks();
		this.screamSec = s.helicopterScreamBlockSeconds();
		this.sewerSec = s.sewerActionSeconds();
		this.ventSec = s.ventTravelSeconds();
		this.pickupR = s.groundItemPickupReachBlocks();
		this.glowR = s.groundItemGlowRadiusBlocks();
		this.autoEnd = s.autoEndMatchWhenAllResolved();
		this.endingSec = s.matchEndingDurationSeconds();
		this.seedOverride = s.escapeSeedOverride();
		this.medkitCharges = s.medkitMaxCharges();
		this.medkitSpeed = s.medkitSelfHealSpeedMultiplier();
		this.medkitSpawn = s.medkitSpawnCount();
		this.pebbleSpawn = s.pebbleSpawnCount();
		this.pebbleStunSec = s.pebbleStunSeconds();
		this.pebbleSpeed = s.pebbleThrowSpeed();
	}

	private void commitCurrentPageToDraft() {
		if (this.page == 0) {
			this.maxItems = parseI(this.maxItemsBox, this.maxItems);
			this.fuelRequired = parseI(this.fuelBox, this.fuelRequired);
			this.rareChance = parseD(this.rareBox, this.rareChance);
			this.installSec = parseD(this.installBox, this.installSec);
			this.takeoffSec = parseD(this.takeoffBox, this.takeoffSec);
			this.ejectSec = parseD(this.ejectBox, this.ejectSec);
			this.screamR = parseD(this.screamRBox, this.screamR);
			this.screamSec = parseD(this.screamSecBox, this.screamSec);
			this.elevSec = parseD(this.elevBox, this.elevSec);
			this.sewerSec = parseD(this.sewerBox, this.sewerSec);
			this.ventSec = parseD(this.ventBox, this.ventSec);
			this.pickupR = parseD(this.pickupRBox, this.pickupR);
			this.glowR = parseD(this.glowRBox, this.glowR);
			this.endingSec = parseD(this.endingBox, this.endingSec);
		} else {
			this.medkitCharges = parseI(this.medkitChargesBox, this.medkitCharges);
			this.medkitSpeed = parseD(this.medkitSpeedBox, this.medkitSpeed);
			this.medkitSpawn = parseI(this.medkitSpawnBox, this.medkitSpawn);
			this.pebbleSpawn = parseI(this.pebbleSpawnBox, this.pebbleSpawn);
			this.pebbleStunSec = parseD(this.pebbleStunBox, this.pebbleStunSec);
			this.pebbleSpeed = parseD(this.pebbleSpeedBox, this.pebbleSpeed);
		}
	}

	@Override
	protected void init() {
		this.page1Boxes.clear();
		this.page1LabelKeys.clear();
		int cx = this.width / 2;
		int l = cx - 155;
		int r = cx + 10;

		if (this.page == 0) {
			this.maxItemsBox = field(l, 32, String.valueOf(this.maxItems));
			this.fuelBox = field(r, 32, String.valueOf(this.fuelRequired));
			this.rareBox = field(l, 58, fmt(this.rareChance));
			this.installBox = field(r, 58, fmt(this.installSec));
			this.takeoffBox = field(l, 84, fmt(this.takeoffSec));
			this.ejectBox = field(r, 84, fmt(this.ejectSec));
			this.screamRBox = field(l, 110, fmt(this.screamR));
			this.screamSecBox = field(r, 110, fmt(this.screamSec));
			this.elevBox = field(l, 136, fmt(this.elevSec));
			this.sewerBox = field(r, 136, fmt(this.sewerSec));
			this.ventBox = field(l, 162, fmt(this.ventSec));
			this.pickupRBox = field(r, 162, fmt(this.pickupR));
			this.glowRBox = field(l, 188, fmt(this.glowR));
			this.endingBox = field(r, 188, fmt(this.endingSec));

			addRenderableWidget(Button.builder(toggle("Keys", this.consumeKeys), b -> {
				this.consumeKeys = !this.consumeKeys;
				b.setMessage(toggle("Keys", this.consumeKeys));
			}).bounds(cx - 155, 212, 100, 20).build());
			addRenderableWidget(Button.builder(toggle("EjectDmg", this.ejectInjures), b -> {
				this.ejectInjures = !this.ejectInjures;
				b.setMessage(toggle("EjectDmg", this.ejectInjures));
			}).bounds(cx - 50, 212, 100, 20).build());
			addRenderableWidget(Button.builder(toggle("AutoEnd", this.autoEnd), b -> {
				this.autoEnd = !this.autoEnd;
				b.setMessage(toggle("AutoEnd", this.autoEnd));
			}).bounds(cx + 55, 212, 100, 20).build());
		} else {
			this.medkitChargesBox = labeledField(l, 44, "hospital.ecfg.medkit_max_charges", String.valueOf(this.medkitCharges));
			this.medkitSpeedBox = labeledField(r, 44, "hospital.ecfg.medkit_self_heal_speed", fmt(this.medkitSpeed));
			this.medkitSpawnBox = labeledField(l, 84, "hospital.ecfg.medkit_spawn_count", String.valueOf(this.medkitSpawn));
			this.pebbleSpawnBox = labeledField(r, 84, "hospital.ecfg.pebble_spawn_count", String.valueOf(this.pebbleSpawn));
			this.pebbleStunBox = labeledField(l, 124, "hospital.ecfg.pebble_stun_seconds", fmt(this.pebbleStunSec));
			this.pebbleSpeedBox = labeledField(r, 124, "hospital.ecfg.pebble_throw_speed", fmt(this.pebbleSpeed));
		}

		int btnY = this.height - 30;
		addRenderableWidget(Button.builder(
				Component.literal((this.page + 1) + "/2 →"),
				b -> {
					commitCurrentPageToDraft();
					this.page = (this.page + 1) % 2;
					this.rebuildWidgets();
				}).bounds(cx - 155, btnY, 70, 20).build());
		addRenderableWidget(Button.builder(
				Component.translatable("hospital.screen.defaults"),
				b -> {
					loadDraft(HospitalConfig.EscapeSettings.defaults());
					this.rebuildWidgets();
				}).bounds(cx - 80, btnY, 80, 20).build());
		addRenderableWidget(Button.builder(
				Component.translatable("hospital.screen.save"),
				b -> saveAndClose()).bounds(cx + 5, btnY, 75, 20).build());
		addRenderableWidget(Button.builder(
				Component.translatable("hospital.screen.cancel"),
				b -> this.onClose()).bounds(cx + 85, btnY, 70, 20).build());
	}

	@Override
	public void resize(net.minecraft.client.Minecraft mc, int width, int height) {
		commitCurrentPageToDraft();
		super.resize(mc, width, height);
	}

	private EditBox field(int x, int y, String val) {
		EditBox box = new EditBox(this.font, x + 76, y, 68, 16, Component.empty());
		box.setValue(val);
		addRenderableWidget(box);
		return box;
	}

	private EditBox labeledField(int x, int y, String key, String value) {
		EditBox box = new EditBox(this.font, x, y + 11, 145, 17, Component.translatable(key));
		box.setValue(value);
		addRenderableWidget(box);
		this.page1Boxes.add(box);
		this.page1LabelKeys.add(key);
		return box;
	}

	private Component toggle(String label, boolean on) {
		return Component.literal(label + ": " + (on ? "ON" : "OFF"));
	}

	private void saveAndClose() {
		commitCurrentPageToDraft();
		HospitalConfig.EscapeSettings s = new HospitalConfig.EscapeSettings(
				this.maxItems,
				this.rareChance,
				this.consumeKeys,
				this.elevSec,
				this.fuelRequired,
				this.installSec,
				this.takeoffSec,
				this.ejectSec,
				this.ejectInjures,
				this.screamR,
				this.screamSec,
				this.sewerSec,
				this.ventSec,
				this.pickupR,
				this.glowR,
				this.autoEnd,
				this.endingSec,
				this.seedOverride,
				this.medkitCharges,
				this.medkitSpeed,
				this.medkitSpawn,
				this.pebbleSpawn,
				this.pebbleStunSec,
				this.pebbleSpeed
		);
		ClientGameState.applyEscapeConfig(s);
		ClientPlayNetworking.send(new HospitalPayloads.UpdateEscapeConfigPayload(s));
		this.onClose();
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		int cx = this.width / 2;
		int l = cx - 155;
		int r = cx + 10;
		g.drawCenteredString(this.font, this.title, cx, 10, 0xFF8FB8FF);
		if (this.page == 0) {
			g.drawString(this.font, "Slots", l, 36, 0xDDDDDD);
			g.drawString(this.font, "Fuel", r, 36, 0xDDDDDD);
			g.drawString(this.font, "Rare%", l, 62, 0xDDDDDD);
			g.drawString(this.font, "Install s", r, 62, 0xDDDDDD);
			g.drawString(this.font, "Takeoff s", l, 88, 0xDDDDDD);
			g.drawString(this.font, "Eject s", r, 88, 0xDDDDDD);
			g.drawString(this.font, "Scream R", l, 114, 0xDDDDDD);
			g.drawString(this.font, "Block s", r, 114, 0xDDDDDD);
			g.drawString(this.font, "Elev s", l, 140, 0xDDDDDD);
			g.drawString(this.font, "Sewer s", r, 140, 0xDDDDDD);
			g.drawString(this.font, "Vent s", l, 166, 0xDDDDDD);
			g.drawString(this.font, "Pickup R", r, 166, 0xDDDDDD);
			g.drawString(this.font, "Glow R", l, 192, 0xDDDDDD);
			g.drawString(this.font, "End s", r, 192, 0xDDDDDD);
		} else {
			g.drawCenteredString(this.font, Component.translatable("hospital.ecfg.page_special"), cx, 24, 0xFFA5D6A7);
			for (int i = 0; i < this.page1Boxes.size(); i++) {
				EditBox box = this.page1Boxes.get(i);
				g.drawString(this.font, Component.translatable(this.page1LabelKeys.get(i)), box.getX(), box.getY() - 10, 0xFFDDE3EC, false);
			}
		}
	}

	private static double parseD(EditBox b, double def) {
		if (b == null) {
			return def;
		}
		try {
			return Double.parseDouble(b.getValue().trim());
		} catch (NumberFormatException e) {
			return def;
		}
	}

	private static int parseI(EditBox b, int def) {
		if (b == null) {
			return def;
		}
		try {
			return Integer.parseInt(b.getValue().trim());
		} catch (NumberFormatException e) {
			return def;
		}
	}

	private static String fmt(double v) {
		return String.format(Locale.ROOT, "%.2f", v);
	}
}
