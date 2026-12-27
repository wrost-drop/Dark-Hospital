package com.hospital.client.screen;

import com.hospital.client.camera.ClientCameraController;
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
 * Live admin configuration GUI for Phase 3 parameters (/hospital combatconfig).
 * Preserves unsaved edits across all 3 pages via a mutable draft snapshot.
 */
public class CombatConfigScreen extends Screen {
	private final List<EditBox> boxes = new ArrayList<>();
	private final List<String> labelKeys = new ArrayList<>();
	private int page = 0;

	// Draft values persisted across page switches
	private double lungeDist, lungeReach, lungeHalfW, hitLock, missSlowSec, missSlowFrac;
	private int lungeTicks;
	private double hitBoostSec, hitBoostMult, camDist, bloodSec, bloodRange, groanMin, groanMax;
	private boolean enforceCamera;
	private double healSec, healReach, chairStageSec, chairRescueSec, chairRescueReach, chairExecSec, invulnSec;
	private double skillMinSec, skillMaxSec, skillPenalty, skillSweepSec, skillZoneW, skillGrace, corpseSec, dissolveSec;

	private EditBox lungeDistBox, lungeTicksBox, lungeReachBox, lungeHalfWBox;
	private EditBox hitLockBox, missSlowSecBox, missSlowFracBox, hitBoostSecBox, hitBoostMultBox;
	private EditBox camDistBox, bloodSecBox, bloodRangeBox, groanMinBox, groanMaxBox;
	private EditBox healSecBox, healReachBox, chairStageSecBox, chairRescueSecBox, chairRescueReachBox, chairExecSecBox, invulnSecBox;
	private EditBox skillMinSecBox, skillMaxSecBox, skillPenaltyBox, skillSweepBox, skillZoneBox, skillGraceBox, corpseSecBox, dissolveSecBox;

	public CombatConfigScreen() {
		super(Component.translatable("hospital.combat.config.title"));
		loadDraft(ClientCameraController.getClientConfig().snapshotCombatSettings());
	}

	private void loadDraft(HospitalConfig.CombatSettings s) {
		this.lungeDist = s.lungeDistanceBlocks();
		this.lungeTicks = s.lungeDurationTicks();
		this.lungeReach = s.lungeForwardReachBlocks();
		this.lungeHalfW = s.lungeHalfWidthBlocks();
		this.hitLock = s.doctorHitLockSeconds();
		this.missSlowSec = s.doctorMissSlowSeconds();
		this.missSlowFrac = s.doctorMissSlowFraction();
		this.hitBoostSec = s.survivorHitBoostSeconds();
		this.hitBoostMult = s.survivorHitBoostMultiplier();
		this.enforceCamera = s.enforceRoleCameraInMatch();
		this.camDist = s.survivorCameraDistanceBlocks();
		this.bloodSec = s.bloodTrailDurationSeconds();
		this.bloodRange = s.bloodTrailBroadcastRangeBlocks();
		this.groanMin = s.groanIntervalMinSeconds();
		this.groanMax = s.groanIntervalMaxSeconds();
		this.healSec = s.healDurationSeconds();
		this.healReach = s.healReachBlocks();
		this.chairStageSec = s.chairStageSeconds();
		this.chairRescueSec = s.chairRescueSeconds();
		this.chairRescueReach = s.chairRescueReachBlocks();
		this.chairExecSec = s.chairExecutionSeconds();
		this.invulnSec = s.postRescueInvulnerabilitySeconds();
		this.skillMinSec = s.chairSkillCheckIntervalMinSeconds();
		this.skillMaxSec = s.chairSkillCheckIntervalMaxSeconds();
		this.skillPenalty = s.chairSkillCheckFailPenaltySeconds();
		this.skillSweepSec = s.skillCheckSweepSeconds();
		this.skillZoneW = s.skillCheckZoneWidth();
		this.skillGrace = s.skillCheckLatencyGrace();
		this.corpseSec = s.chairCorpseDurationSeconds();
		this.dissolveSec = s.chairDissolveSeconds();
	}

	private void commitCurrentPageToDraft() {
		if (page == 0) {
			this.lungeDist = parseD(this.lungeDistBox, this.lungeDist);
			this.lungeTicks = parseI(this.lungeTicksBox, this.lungeTicks);
			this.lungeReach = parseD(this.lungeReachBox, this.lungeReach);
			this.lungeHalfW = parseD(this.lungeHalfWBox, this.lungeHalfW);
			this.hitLock = parseD(this.hitLockBox, this.hitLock);
			this.missSlowSec = parseD(this.missSlowSecBox, this.missSlowSec);
			this.missSlowFrac = parseD(this.missSlowFracBox, this.missSlowFrac);
			this.hitBoostSec = parseD(this.hitBoostSecBox, this.hitBoostSec);
			this.hitBoostMult = parseD(this.hitBoostMultBox, this.hitBoostMult);
			this.camDist = parseD(this.camDistBox, this.camDist);
		} else if (page == 1) {
			this.bloodSec = parseD(this.bloodSecBox, this.bloodSec);
			this.bloodRange = parseD(this.bloodRangeBox, this.bloodRange);
			this.groanMin = parseD(this.groanMinBox, this.groanMin);
			this.groanMax = parseD(this.groanMaxBox, this.groanMax);
			this.healSec = parseD(this.healSecBox, this.healSec);
			this.healReach = parseD(this.healReachBox, this.healReach);
			this.chairStageSec = parseD(this.chairStageSecBox, this.chairStageSec);
			this.chairRescueSec = parseD(this.chairRescueSecBox, this.chairRescueSec);
			this.chairRescueReach = parseD(this.chairRescueReachBox, this.chairRescueReach);
			this.chairExecSec = parseD(this.chairExecSecBox, this.chairExecSec);
		} else {
			this.invulnSec = parseD(this.invulnSecBox, this.invulnSec);
			this.skillMinSec = parseD(this.skillMinSecBox, this.skillMinSec);
			this.skillMaxSec = parseD(this.skillMaxSecBox, this.skillMaxSec);
			this.skillPenalty = parseD(this.skillPenaltyBox, this.skillPenalty);
			this.skillSweepSec = parseD(this.skillSweepBox, this.skillSweepSec);
			this.skillZoneW = parseD(this.skillZoneBox, this.skillZoneW);
			this.skillGrace = parseD(this.skillGraceBox, this.skillGrace);
			this.corpseSec = parseD(this.corpseSecBox, this.corpseSec);
			this.dissolveSec = parseD(this.dissolveSecBox, this.dissolveSec);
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
			this.lungeDistBox = addField(colL, 38, "hospital.combat.cfg.lunge_dist", fmt(this.lungeDist));
			this.lungeTicksBox = addField(colR, 38, "hospital.combat.cfg.lunge_ticks", String.valueOf(this.lungeTicks));
			this.lungeReachBox = addField(colL, 74, "hospital.combat.cfg.lunge_reach", fmt(this.lungeReach));
			this.lungeHalfWBox = addField(colR, 74, "hospital.combat.cfg.lunge_half_width", fmt(this.lungeHalfW));
			this.hitLockBox = addField(colL, 110, "hospital.combat.cfg.hit_lock", fmt(this.hitLock));
			this.missSlowSecBox = addField(colR, 110, "hospital.combat.cfg.miss_slow_sec", fmt(this.missSlowSec));
			this.missSlowFracBox = addField(colL, 146, "hospital.combat.cfg.miss_slow_frac", fmt(this.missSlowFrac));
			this.hitBoostSecBox = addField(colR, 146, "hospital.combat.cfg.hit_boost_sec", fmt(this.hitBoostSec));
			this.hitBoostMultBox = addField(colL, 182, "hospital.combat.cfg.hit_boost_mult", fmt(this.hitBoostMult));
			this.camDistBox = addField(colR, 182, "hospital.combat.cfg.cam_dist", fmt(this.camDist));
			this.addRenderableWidget(Button.builder(cameraLabel(), btn -> {
				this.enforceCamera = !this.enforceCamera;
				btn.setMessage(cameraLabel());
			}).bounds(colL, 218, 145, 20).build());
		} else if (page == 1) {
			this.bloodSecBox = addField(colL, 38, "hospital.combat.cfg.blood_sec", fmt(this.bloodSec));
			this.bloodRangeBox = addField(colR, 38, "hospital.combat.cfg.blood_range", fmt(this.bloodRange));
			this.groanMinBox = addField(colL, 74, "hospital.combat.cfg.groan_min", fmt(this.groanMin));
			this.groanMaxBox = addField(colR, 74, "hospital.combat.cfg.groan_max", fmt(this.groanMax));
			this.healSecBox = addField(colL, 110, "hospital.combat.cfg.heal_sec", fmt(this.healSec));
			this.healReachBox = addField(colR, 110, "hospital.combat.cfg.heal_reach", fmt(this.healReach));
			this.chairStageSecBox = addField(colL, 146, "hospital.combat.cfg.chair_stage_sec", fmt(this.chairStageSec));
			this.chairRescueSecBox = addField(colR, 146, "hospital.combat.cfg.chair_rescue_sec", fmt(this.chairRescueSec));
			this.chairRescueReachBox = addField(colL, 182, "hospital.combat.cfg.chair_rescue_reach", fmt(this.chairRescueReach));
			this.chairExecSecBox = addField(colR, 182, "hospital.combat.cfg.chair_exec_sec", fmt(this.chairExecSec));
		} else {
			this.invulnSecBox = addField(colL, 38, "hospital.combat.cfg.invuln_sec", fmt(this.invulnSec));
			this.skillMinSecBox = addField(colR, 38, "hospital.combat.cfg.skill_min_sec", fmt(this.skillMinSec));
			this.skillMaxSecBox = addField(colL, 74, "hospital.combat.cfg.skill_max_sec", fmt(this.skillMaxSec));
			this.skillPenaltyBox = addField(colR, 74, "hospital.combat.cfg.skill_penalty_sec", fmt(this.skillPenalty));
			this.skillSweepBox = addField(colL, 110, "hospital.combat.cfg.skill_sweep_sec", fmt(this.skillSweepSec));
			this.skillZoneBox = addField(colR, 110, "hospital.combat.cfg.skill_zone_width", fmt(this.skillZoneW));
			this.skillGraceBox = addField(colL, 146, "hospital.combat.cfg.skill_grace", fmt(this.skillGrace));
			this.corpseSecBox = addField(colR, 146, "hospital.combat.cfg.corpse_sec", fmt(this.corpseSec));
			this.dissolveSecBox = addField(colL, 182, "hospital.combat.cfg.dissolve_sec", fmt(this.dissolveSec));
		}

		int btnY = this.height - 30;
		this.addRenderableWidget(Button.builder(
				Component.literal((page + 1) + "/3 →"),
				btn -> {
					commitCurrentPageToDraft();
					this.page = (this.page + 1) % 3;
					this.rebuildWidgets();
				}).bounds(cx - 155, btnY, 70, 20).build());
		this.addRenderableWidget(Button.builder(
				Component.translatable("hospital.screen.defaults"),
				btn -> {
					loadDraft(HospitalConfig.CombatSettings.defaults());
					this.rebuildWidgets();
				}).bounds(cx - 80, btnY, 80, 20).build());
		this.addRenderableWidget(Button.builder(
				Component.translatable("hospital.screen.save"),
				btn -> saveAndClose()).bounds(cx + 5, btnY, 75, 20).build());
		this.addRenderableWidget(Button.builder(
				Component.translatable("hospital.screen.cancel"),
				btn -> this.onClose()).bounds(cx + 85, btnY, 70, 20).build());
	}

	private Component cameraLabel() {
		return Component.translatable(this.enforceCamera
				? "hospital.combat.cfg.cam_lock_on"
				: "hospital.combat.cfg.cam_lock_off");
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
		HospitalConfig.CombatSettings next = new HospitalConfig.CombatSettings(
				this.lungeDist, this.lungeTicks, this.lungeReach, this.lungeHalfW,
				this.hitLock, this.missSlowSec, this.missSlowFrac,
				this.hitBoostSec, this.hitBoostMult, this.enforceCamera, this.camDist,
				this.bloodSec, this.bloodRange, this.groanMin, this.groanMax,
				this.healSec, this.healReach,
				this.chairStageSec, this.chairRescueSec, this.chairRescueReach, this.chairExecSec,
				this.invulnSec, this.skillMinSec, this.skillMaxSec, this.skillPenalty,
				this.skillSweepSec, this.skillZoneW, this.skillGrace,
				this.corpseSec, this.dissolveSec
		);
		ClientCameraController.getClientConfig().applyCombatSettings(next);
		ClientPlayNetworking.send(new HospitalPayloads.UpdateCombatConfigPayload(next));
		this.onClose();
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		graphics.drawCenteredString(this.font, this.title, this.width / 2, 14, 0xFFE6A0);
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

	private static int parseI(EditBox box, int fallback) {
		if (box == null) {
			return fallback;
		}
		try {
			return Integer.parseInt(box.getValue().trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	private static String fmt(double v) {
		return String.format(Locale.ROOT, "%.2f", v);
	}
}
