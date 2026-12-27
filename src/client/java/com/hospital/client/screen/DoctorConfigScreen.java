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
 * Live admin configuration GUI for Phase 4 parameters (/hospital doctorconfig).
 * Preserves unsaved edits across all 4 pages:
 * Page 0: Discharge | Page 1: Wailing Scream & Terror Radius | Page 2: Auras, Scratches, Speeds & Floors | Page 3: Red Stain
 */
public class DoctorConfigScreen extends Screen {
	private final List<EditBox> boxes = new ArrayList<>();
	private final List<String> labelKeys = new ArrayList<>();
	private int page = 0;

	private double dCharge, dRange, dWidth, dChargeSlow, dCancelSlow, dPostSlow, dCd, dHealthyCd, dInjSlow, dInjSlowSec;
	private double sCharge, sChargeSlow, sCd, sAura, sNoise, terrorRadius, scratchSec, chaseAuraRadius;
	private boolean visualHeart, scratchDocOnly, enableChaseAuras, showDefaultHud, enforceAtmosphere;
	private double survSpeed, docOverSprint, floorB1F1, floorF1F2, floorF2Roof;
	private boolean redStainEnabled, redStainVisibleToDoctor;
	private double redStainLength, redStainWidth, redStainOpacity;

	private EditBox dChargeBox, dRangeBox, dWidthBox, dChargeSlowBox, dCancelSlowBox, dPostSlowBox, dCdBox, dHealthyCdBox, dInjSlowBox, dInjSlowSecBox;
	private EditBox sChargeBox, sChargeSlowBox, sCdBox, sAuraBox, sNoiseBox, terrorRadiusBox;
	private EditBox scratchSecBox, chaseAuraRadiusBox, survSpeedBox, docOverSprintBox, floorB1F1Box, floorF1F2Box, floorF2RoofBox;
	private EditBox redStainLengthBox, redStainWidthBox, redStainOpacityBox;

	public DoctorConfigScreen() {
		super(Component.translatable("hospital.doctor.config.title"));
		loadDraft(ClientGameState.getDoctorConfig().snapshotDoctorSettings());
	}

	private void loadDraft(HospitalConfig.DoctorSettings s) {
		this.dCharge = s.dischargeChargeSeconds();
		this.dRange = s.dischargeRangeBlocks();
		this.dWidth = s.dischargeWidthBlocks();
		this.dChargeSlow = s.dischargeChargeSlowFraction();
		this.dCancelSlow = s.dischargeCancelSlowSeconds();
		this.dPostSlow = s.dischargePostFireSlowSeconds();
		this.dCd = s.dischargeCooldownSeconds();
		this.dHealthyCd = s.dischargeHealthyHitCooldownSeconds();
		this.dInjSlow = s.dischargeInjuredSlowFraction();
		this.dInjSlowSec = s.dischargeInjuredSlowSeconds();

		this.sCharge = s.wailingScreamChargeSeconds();
		this.sChargeSlow = s.wailingScreamChargeSlowFraction();
		this.sCd = s.wailingScreamCooldownSeconds();
		this.sAura = s.wailingScreamAuraSeconds();
		this.sNoise = s.wailingScreamLoudNoiseSeconds();
		this.terrorRadius = s.terrorRadiusBlocks();
		this.visualHeart = s.visualHeartbeatEnabled();

		this.scratchSec = s.scratchMarkDurationSeconds();
		this.scratchDocOnly = s.scratchMarksDoctorOnly();
		this.enableChaseAuras = s.enableSurvivorChaseAuras();
		this.chaseAuraRadius = s.survivorChaseAuraRadiusBlocks();
		this.showDefaultHud = s.showDefaultAbilityHud();
		this.enforceAtmosphere = s.enforceHospitalAtmosphere();
		this.survSpeed = s.survivorWalkSpeedMultiplier();
		this.docOverSprint = s.doctorSpeedMultiplierOverSprint();
		this.floorB1F1 = s.basementToFloor1MidpointY();
		this.floorF1F2 = s.floor1ToFloor2MidpointY();
		this.floorF2Roof = s.floor2ToRoofMidpointY();
		this.redStainEnabled = s.redStainEnabled();
		this.redStainLength = s.redStainLengthBlocks();
		this.redStainWidth = s.redStainWidthBlocks();
		this.redStainOpacity = s.redStainOpacity();
		this.redStainVisibleToDoctor = s.redStainVisibleToDoctor();
	}

	private void commitCurrentPageToDraft() {
		if (page == 0) {
			this.dCharge = parseD(this.dChargeBox, this.dCharge);
			this.dRange = parseD(this.dRangeBox, this.dRange);
			this.dWidth = parseD(this.dWidthBox, this.dWidth);
			this.dChargeSlow = parseD(this.dChargeSlowBox, this.dChargeSlow);
			this.dCancelSlow = parseD(this.dCancelSlowBox, this.dCancelSlow);
			this.dPostSlow = parseD(this.dPostSlowBox, this.dPostSlow);
			this.dCd = parseD(this.dCdBox, this.dCd);
			this.dHealthyCd = parseD(this.dHealthyCdBox, this.dHealthyCd);
			this.dInjSlow = parseD(this.dInjSlowBox, this.dInjSlow);
			this.dInjSlowSec = parseD(this.dInjSlowSecBox, this.dInjSlowSec);
		} else if (page == 1) {
			this.sCharge = parseD(this.sChargeBox, this.sCharge);
			this.sChargeSlow = parseD(this.sChargeSlowBox, this.sChargeSlow);
			this.sCd = parseD(this.sCdBox, this.sCd);
			this.sAura = parseD(this.sAuraBox, this.sAura);
			this.sNoise = parseD(this.sNoiseBox, this.sNoise);
			this.terrorRadius = parseD(this.terrorRadiusBox, this.terrorRadius);
		} else if (page == 2) {
			this.scratchSec = parseD(this.scratchSecBox, this.scratchSec);
			this.chaseAuraRadius = parseD(this.chaseAuraRadiusBox, this.chaseAuraRadius);
			this.survSpeed = parseD(this.survSpeedBox, this.survSpeed);
			this.docOverSprint = parseD(this.docOverSprintBox, this.docOverSprint);
			this.floorB1F1 = parseD(this.floorB1F1Box, this.floorB1F1);
			this.floorF1F2 = parseD(this.floorF1F2Box, this.floorF1F2);
			this.floorF2Roof = parseD(this.floorF2RoofBox, this.floorF2Roof);
		} else {
			this.redStainLength = parseD(this.redStainLengthBox, this.redStainLength);
			this.redStainWidth = parseD(this.redStainWidthBox, this.redStainWidth);
			this.redStainOpacity = parseD(this.redStainOpacityBox, this.redStainOpacity);
		}
	}

	@Override
	protected void init() {
		this.boxes.clear();
		this.labelKeys.clear();
		int cx = this.width / 2;
		int colL = cx - 155;
		int colR = cx + 10;

		if (page == 0) {
			this.dChargeBox = addField(colL, 38, "hospital.dcfg.d_charge", fmt(this.dCharge));
			this.dRangeBox = addField(colR, 38, "hospital.dcfg.d_range", fmt(this.dRange));
			this.dWidthBox = addField(colL, 74, "hospital.dcfg.d_width", fmt(this.dWidth));
			this.dChargeSlowBox = addField(colR, 74, "hospital.dcfg.d_charge_slow", fmt(this.dChargeSlow));
			this.dCancelSlowBox = addField(colL, 110, "hospital.dcfg.d_cancel_slow", fmt(this.dCancelSlow));
			this.dPostSlowBox = addField(colR, 110, "hospital.dcfg.d_post_slow", fmt(this.dPostSlow));
			this.dCdBox = addField(colL, 146, "hospital.dcfg.d_cd", fmt(this.dCd));
			this.dHealthyCdBox = addField(colR, 146, "hospital.dcfg.d_healthy_cd", fmt(this.dHealthyCd));
			this.dInjSlowBox = addField(colL, 182, "hospital.dcfg.d_inj_slow", fmt(this.dInjSlow));
			this.dInjSlowSecBox = addField(colR, 182, "hospital.dcfg.d_inj_slow_sec", fmt(this.dInjSlowSec));
		} else if (page == 1) {
			this.sChargeBox = addField(colL, 38, "hospital.dcfg.s_charge", fmt(this.sCharge));
			this.sChargeSlowBox = addField(colR, 38, "hospital.dcfg.s_charge_slow", fmt(this.sChargeSlow));
			this.sCdBox = addField(colL, 74, "hospital.dcfg.s_cd", fmt(this.sCd));
			this.sAuraBox = addField(colR, 74, "hospital.dcfg.s_aura", fmt(this.sAura));
			this.sNoiseBox = addField(colL, 110, "hospital.dcfg.s_noise", fmt(this.sNoise));
			this.terrorRadiusBox = addField(colR, 110, "hospital.dcfg.terror_radius", fmt(this.terrorRadius));
			this.addRenderableWidget(Button.builder(toggleLabel("hospital.dcfg.visual_heart", this.visualHeart), btn -> {
				this.visualHeart = !this.visualHeart;
				btn.setMessage(toggleLabel("hospital.dcfg.visual_heart", this.visualHeart));
			}).bounds(colL, 154, 145, 20).build());
			this.addRenderableWidget(Button.builder(toggleLabel("hospital.dcfg.default_hud", this.showDefaultHud), btn -> {
				this.showDefaultHud = !this.showDefaultHud;
				btn.setMessage(toggleLabel("hospital.dcfg.default_hud", this.showDefaultHud));
			}).bounds(colR, 154, 145, 20).build());
		} else if (page == 2) {
			this.scratchSecBox = addField(colL, 38, "hospital.dcfg.scratch_sec", fmt(this.scratchSec));
			this.chaseAuraRadiusBox = addField(colR, 38, "hospital.dcfg.chase_aura_r", fmt(this.chaseAuraRadius));
			this.survSpeedBox = addField(colL, 74, "hospital.dcfg.surv_speed", fmt(this.survSpeed));
			this.docOverSprintBox = addField(colR, 74, "hospital.dcfg.doc_over_sprint", fmt(this.docOverSprint));
			this.floorB1F1Box = addField(colL, 110, "hospital.dcfg.floor_b1_f1", fmt(this.floorB1F1));
			this.floorF1F2Box = addField(colR, 110, "hospital.dcfg.floor_f1_f2", fmt(this.floorF1F2));
			this.floorF2RoofBox = addField(colL, 146, "hospital.dcfg.floor_f2_roof", fmt(this.floorF2Roof));
			this.addRenderableWidget(Button.builder(toggleLabel("hospital.dcfg.scratch_doc_only", this.scratchDocOnly), btn -> {
				this.scratchDocOnly = !this.scratchDocOnly;
				btn.setMessage(toggleLabel("hospital.dcfg.scratch_doc_only", this.scratchDocOnly));
			}).bounds(colL, 190, 145, 20).build());
			this.addRenderableWidget(Button.builder(toggleLabel("hospital.dcfg.chase_auras", this.enableChaseAuras), btn -> {
				this.enableChaseAuras = !this.enableChaseAuras;
				btn.setMessage(toggleLabel("hospital.dcfg.chase_auras", this.enableChaseAuras));
			}).bounds(colR, 190, 145, 20).build());
			this.addRenderableWidget(Button.builder(toggleLabel("hospital.dcfg.atmosphere", this.enforceAtmosphere), btn -> {
				this.enforceAtmosphere = !this.enforceAtmosphere;
				btn.setMessage(toggleLabel("hospital.dcfg.atmosphere", this.enforceAtmosphere));
			}).bounds(colR, 154, 145, 20).build());
		} else {
			this.addRenderableWidget(Button.builder(toggleLabel("hospital.dcfg.red_stain_enabled", this.redStainEnabled), btn -> {
				this.redStainEnabled = !this.redStainEnabled;
				btn.setMessage(toggleLabel("hospital.dcfg.red_stain_enabled", this.redStainEnabled));
			}).bounds(colL, 48, 145, 20).build());
			this.addRenderableWidget(Button.builder(toggleLabel("hospital.dcfg.red_stain_self", this.redStainVisibleToDoctor), btn -> {
				this.redStainVisibleToDoctor = !this.redStainVisibleToDoctor;
				btn.setMessage(toggleLabel("hospital.dcfg.red_stain_self", this.redStainVisibleToDoctor));
			}).bounds(colR, 48, 145, 20).build());
			this.redStainLengthBox = addField(colL, 84, "hospital.dcfg.red_stain_length", fmt(this.redStainLength));
			this.redStainWidthBox = addField(colR, 84, "hospital.dcfg.red_stain_width", fmt(this.redStainWidth));
			this.redStainOpacityBox = addField(colL, 120, "hospital.dcfg.red_stain_opacity", fmt(this.redStainOpacity));
		}

		int btnY = this.height - 30;
		this.addRenderableWidget(Button.builder(
				Component.literal((page + 1) + "/4 →"),
				btn -> {
					commitCurrentPageToDraft();
					this.page = (this.page + 1) % 4;
					this.rebuildWidgets();
				}).bounds(cx - 155, btnY, 70, 20).build());
		this.addRenderableWidget(Button.builder(
				Component.translatable("hospital.screen.defaults"),
				btn -> {
					loadDraft(HospitalConfig.DoctorSettings.defaults());
					this.rebuildWidgets();
				}).bounds(cx - 80, btnY, 80, 20).build());
		this.addRenderableWidget(Button.builder(
				Component.translatable("hospital.screen.save"),
				btn -> saveAndClose()).bounds(cx + 5, btnY, 75, 20).build());
		this.addRenderableWidget(Button.builder(
				Component.translatable("hospital.screen.cancel"),
				btn -> this.onClose()).bounds(cx + 85, btnY, 70, 20).build());
	}

	private Component toggleLabel(String key, boolean val) {
		return Component.translatable(key).append(": ").append(
				Component.translatable(val ? "hospital.screen.yes" : "hospital.screen.no"));
	}

	private EditBox addField(int x, int y, String key, String value) {
		EditBox box = new EditBox(this.font, x, y + 11, 145, 17, Component.translatable(key));
		box.setValue(value);
		this.addRenderableWidget(box);
		this.boxes.add(box);
		this.labelKeys.add(key);
		return box;
	}

	private void saveAndClose() {
		commitCurrentPageToDraft();
		HospitalConfig.DoctorSettings next = new HospitalConfig.DoctorSettings(
				this.dCharge, this.dRange, this.dWidth, this.dChargeSlow, this.dCancelSlow, this.dPostSlow,
				this.dCd, this.dHealthyCd, this.dInjSlow, this.dInjSlowSec,
				this.sCharge, this.sChargeSlow, this.sCd, this.sAura, this.sNoise,
				this.terrorRadius, this.visualHeart,
				this.scratchSec, this.scratchDocOnly, this.enableChaseAuras, this.chaseAuraRadius,
				this.showDefaultHud, this.enforceAtmosphere, this.survSpeed, this.docOverSprint,
				this.floorB1F1, this.floorF1F2, this.floorF2Roof,
				this.redStainEnabled, this.redStainLength, this.redStainWidth, this.redStainOpacity, this.redStainVisibleToDoctor
		);
		ClientGameState.applyDoctorConfig(next);
		ClientPlayNetworking.send(new HospitalPayloads.UpdateDoctorConfigPayload(next));
		this.onClose();
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		graphics.drawCenteredString(this.font, this.title, this.width / 2, 14, 0xFF8FB8FF);
		for (int i = 0; i < this.boxes.size(); i++) {
			EditBox box = this.boxes.get(i);
			graphics.drawString(this.font, Component.translatable(this.labelKeys.get(i)), box.getX(), box.getY() - 10, 0xFFDDE3EC, false);
		}
	}

	private static double parseD(EditBox box, double fallback) {
		if (box == null) {
			return fallback;
		}
		try {
			return Double.parseDouble(box.getValue().trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	private static String fmt(double v) {
		return String.format(Locale.ROOT, "%.2f", v);
	}
}
