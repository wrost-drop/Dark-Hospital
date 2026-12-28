package com.hospital.client.hud;

import com.hospital.HospitalMod;
import com.hospital.aura.ExitStatus;
import com.hospital.aura.ExitType;
import com.hospital.client.HospitalModClient;
import com.hospital.client.chair.ClientChairController;
import com.hospital.client.combat.ClientCombatController;
import com.hospital.client.combat.ClientHealthController;
import com.hospital.client.doctor.ClientDoctorAbilityController;
import com.hospital.client.objective.ClientObjectiveController;
import com.hospital.client.pallet.ClientPalletController;
import com.hospital.client.render.GroundItemRenderer;
import com.hospital.client.render.PlayerHead3DRenderer;
import com.hospital.client.state.ClientGameState;
import com.hospital.combat.DoctorAttackState;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.doctor.DoctorAbilityState;
import com.hospital.network.HospitalPayloads;
import com.hospital.objective.ObjectiveItemType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;
import java.util.Locale;

/**
 * Stylized dark-medical horror HUD inspired by Dead by Daylight:
 * - Static isometric 3D voxel heads (real player skins, fallback survivor_default.png) for 2..6 Survivors
 * - Doctor head is NEVER shown in HUD
 * - Survivors see per-player 0/3 chair-stage pips; Doctor sees DbD-style circular total chair-stages ring
 * - Clean top-left 4-exit strip, bottom-right Doctor ability cards, bottom-center 3-slot bar
 * - Contextual prompts above 3-slot bar, subtle [E] Menu pill, and Lobby 3-2-1 countdown overlay
 */
public final class HospitalHudRenderer {
	private static final ResourceLocation STATUS_DEAD_ICON = HospitalMod.id("textures/gui/status_dead.png");
	private static final ResourceLocation STATUS_ESCAPED_ICON = HospitalMod.id("textures/gui/status_escaped.png");
	private static final ResourceLocation EXIT_HELI_ICON = HospitalMod.id("textures/gui/icon_heli.png");
	private static final ResourceLocation EXIT_ELEVATOR_WEST_ICON = HospitalMod.id("textures/gui/icon_elevator_west.png");
	private static final ResourceLocation EXIT_ELEVATOR_EAST_ICON = HospitalMod.id("textures/gui/icon_elevator_east.png");
	private static final ResourceLocation EXIT_SEWER_ICON = HospitalMod.id("textures/gui/icon_sewer.png");

	private static final ResourceLocation[] EXIT_ICONS = {
			EXIT_HELI_ICON, EXIT_ELEVATOR_WEST_ICON, EXIT_ELEVATOR_EAST_ICON, EXIT_SEWER_ICON
	};
	private static final ExitType[] EXIT_TYPES = {
			ExitType.HELICOPTER, ExitType.ELEVATOR_WEST, ExitType.ELEVATOR_EAST, ExitType.SEWER
	};

	private HospitalHudRenderer() {
	}

	public static void render(GuiGraphics g, DeltaTracker deltaTracker, Component bannerText, int bannerTicksRemaining) {
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		int w = g.guiWidth();
		int h = g.guiHeight();
		MatchState matchState = HospitalModClient.getMatchState();
		PlayerRole role = HospitalModClient.getPlayerRole();
		float pt = deltaTracker.getGameTimeDeltaPartialTick(false);

		if (matchState == MatchState.LOBBY) {
			renderLobbyCountdownOverlay(g, font, w, h, pt);
		} else if (matchState == MatchState.ACTIVE) {
			renderActiveHud(g, font, mc, w, h, role, pt);
		}

		// Always render fullscreen eyelid transition (covers MATCH_START and LOBBY_RETURN!)
		EyeTransitionOverlay.render(g, pt);

		// Role / global notification banner
		if (bannerText != null && bannerTicksRemaining > 0) {
			renderBanner(g, font, w, bannerText, bannerTicksRemaining);
		}
	}

	private static void renderLobbyCountdownOverlay(GuiGraphics g, Font font, int w, int h, float pt) {
		int cdTicks = ClientGameState.getLobbyState().countdownTicks();
		if (cdTicks <= 0) {
			return;
		}
		int num = Math.max(1, Math.min(3, (int) Math.ceil(cdTicks / 20.0)));
		float fracInSec = ((cdTicks - 1) % 20 + (1.0f - pt)) / 20.0f;
		float scale = 3.2f + fracInSec * 1.1f;
		int alpha = Math.max(40, Math.min(255, Math.round((0.35f + 0.65f * fracInSec) * 255.0f)));
		int rgb = (num == 1) ? 0xFF6B6B : (num == 2) ? 0xFFD166 : 0x7BF1A8;

		g.pose().pushPose();
		g.pose().translate(w / 2.0f, h / 2.0f - 18, 0);
		g.pose().scale(scale, scale, 1.0f);
		g.drawCenteredString(font, String.valueOf(num), 0, -font.lineHeight / 2, (alpha << 24) | rgb);
		g.pose().popPose();
	}

	private static void renderActiveHud(GuiGraphics g, Font font, Minecraft mc, int w, int h, PlayerRole role, float pt) {
		// Pallet stun peripheral vignette
		if (ClientPalletController.isStunned()) {
			int alpha = Math.min(130, 60 + (int) (Math.sin(ClientPalletController.getStunTicks() * 0.45) * 20));
			g.fill(0, 0, w, h, (alpha << 24) | 0x1A0606);
		}

		// Progress bars (break / heal / rescue / objective) — stacked cleanly above prompts & actionbar
		if (ClientPalletController.isBreaking()) {
			drawProgressBar(g, font, w, h - 94,
					ClientPalletController.getBreakProgress(), "hospital.pallet.breaking", 0xFFD9534F, 0xFFFFE6A0);
		}
		if (ClientHealthController.isLocalHealingActive()) {
			String key = ClientHealthController.isLocalSelfHealing()
					? "hospital.heal.progress_self"
					: (ClientHealthController.isLocalHealer()
							? "hospital.heal.progress_healing"
							: "hospital.heal.progress_receiving");
			drawProgressBar(g, font, w, h - 110,
					ClientHealthController.getHealProgress(), key, 0xFF38C96B, 0xFFD6FFE3);
		}
		if (ClientChairController.isRescueActive()) {
			drawProgressBar(g, font, w, h - 126,
					ClientChairController.getRescueProgress(), "hospital.chair.rescuing", 0xFFF4A261, 0xFFFFEAC2);
		}
		if (mc.player != null && ClientGameState.isObjectiveProgressActive()) {
			drawProgressBar(g, font, w, h - 142,
					ClientGameState.getObjectiveProgressFraction(),
					ClientGameState.getObjectiveProgressLabelKey(), 0xFF4CC9F0, 0xFFE6FAFF);
		}

		// Doctor attack recovery readout
		DoctorAttackState atkState = ClientCombatController.getAttackState();
		if (atkState == DoctorAttackState.HIT_LOCK || atkState == DoctorAttackState.MISS_RECOVERY) {
			float secs = ClientCombatController.getRemainingTicks() / 20.0f;
			String key = atkState == DoctorAttackState.HIT_LOCK
					? "hospital.combat.hit_lock"
					: "hospital.combat.miss_recovery";
			g.drawCenteredString(font,
					Component.translatable(key, String.format(Locale.ROOT, "%.1f", secs)),
					w / 2, h - 46, atkState == DoctorAttackState.HIT_LOCK ? 0xFFFF8888 : 0xFFFFD166);
		}

		// Chair countdown for seated Survivor
		if (mc.player != null) {
			ClientHealthController.HealthInfo selfInfo = ClientHealthController.getInfo(mc.player.getUUID());
			if (selfInfo.state == SurvivorHealthState.ON_CHAIR && selfInfo.chairStages <= 2) {
				int secs = Math.max(0, (int) Math.ceil(selfInfo.stageTimerTicks / 20.0));
				g.drawCenteredString(font,
						Component.translatable("hospital.chair.stage_timer", selfInfo.chairStages, secs),
						w / 2, 42, 0xFFFF6B6B);
			}
		}

		boolean showHud = ClientGameState.getDoctorConfig().showDefaultAbilityHud;
		if (showHud && mc.player != null) {
			renderExitStrip(g);
			renderSurvivorRoster(g, font, h, role);

			if (role == PlayerRole.DOCTOR) {
				renderDoctorAbilityCards(g, font, mc, w, h);
				renderContextualPrompt(g, font, mc, w, h, role);
				renderMenuHintPill(g, font, 10, h - 22, false);
			} else if (role == PlayerRole.SURVIVOR) {
				ClientGameState.PlayerHudSnapshot selfSnap = ClientGameState.getLocalEntry(mc.player.getUUID());
				if (selfSnap != null && selfSnap.dischargeSlowTicks() > 0) {
					g.drawCenteredString(font,
							Component.translatable("hospital.hud.discharge_shocked"),
							w / 2, h - 66, 0xFF66E0FF);
				}
				renderContextualPrompt(g, font, mc, w, h, role);
				renderSurvivorSlotBar(g, font, mc, w, h);
				renderMenuHintPill(g, font, w - 10, h - 22, true);
			}
		}

		// Helicopter passenger status HUD
		if (mc.player != null && role == PlayerRole.SURVIVOR) {
			HospitalPayloads.HelicopterStatePayload heli = ClientGameState.getHelicopterState();
			if (heli != null && heli.passengers().contains(mc.player.getUUID())) {
				boolean isPilot = heli.passengers().get(0).equals(mc.player.getUUID());
				if ("COUNTDOWN".equals(heli.phase())) {
					g.drawCenteredString(font,
							Component.translatable("hospital.heli.countdown_hud",
									String.format(Locale.ROOT, "%.1f", heli.countdownTicks() / 20.0)),
							w / 2, h - 104, 0xFF7BF1A8);
				} else if (heli.screamBlockTicks() > 0) {
					g.drawCenteredString(font,
							Component.translatable("hospital.heli.scream_blocked",
									String.format(Locale.ROOT, "%.1f", heli.screamBlockTicks() / 20.0)),
							w / 2, h - 104, 0xFFE879F9);
				} else if (isPilot) {
					g.drawCenteredString(font,
							Component.translatable("hospital.heli.pilot_prompt"),
							w / 2, h - 104, 0xFF7BF1A8);
				}
				g.drawCenteredString(font,
						Component.translatable("hospital.heli.exit_prompt"),
						w / 2, h - 92, 0xFFDADADA);
			}
		}

		SkillCheckOverlay.render(g, font, pt);
	}

	private static void renderExitStrip(GuiGraphics g) {
		int x = 8;
		int y = 8;
		int iconSize = 16;
		int gap = 4;
		int pad = 4;
		int totalW = pad * 2 + 4 * iconSize + 3 * gap;
		int totalH = iconSize + pad * 2;
		// Dark-slate beveled medical frame
		g.fill(x - 1, y - 1, x + totalW + 1, y + totalH + 1, 0xFF3E4856);
		g.fill(x, y, x + totalW, y + totalH, 0xD80D1117);
		g.fill(x, y, x + totalW, y + 1, 0x668EA0B5);

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		for (int i = 0; i < EXIT_ICONS.length; i++) {
			ExitStatus st = resolveExitStatus(EXIT_TYPES[i]);
			switch (st) {
				case READY -> RenderSystem.setShaderColor(0.45f, 1.0f, 0.65f, 1.0f);
				case DEPARTED -> RenderSystem.setShaderColor(0.95f, 0.28f, 0.28f, 0.90f);
				default -> RenderSystem.setShaderColor(0.50f, 0.54f, 0.60f, 0.72f);
			}
			g.blit(EXIT_ICONS[i], x + pad + i * (iconSize + gap), y + pad, iconSize, iconSize, 0.0f, 0.0f, 32, 32, 32, 32);
		}
		RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
		RenderSystem.disableBlend();
	}

	private static void renderSurvivorRoster(GuiGraphics g, Font font, int screenH, PlayerRole viewerRole) {
		List<ClientGameState.PlayerHudSnapshot> survs = ClientGameState.getSurvivors();
		int x = 8;
		int topY = 38;

		// Doctor sees DbD-style circular total chair-stages ring (NO per-player stage pips!)
		if (viewerRole == PlayerRole.DOCTOR && !survs.isEmpty()) {
			int total = ClientGameState.getTotalChairStages();
			int max = Math.max(1, ClientGameState.getMaxChairStages());
			renderTotalChairRing(g, font, x + 2, topY, total, max);
			topY += 34;
		}
		if (survs.isEmpty()) {
			return;
		}

		boolean compact = survs.size() >= 5;
		int rowH = compact ? 22 : 27;
		int headSize = compact ? 18 : 22;
		int gap = compact ? 3 : 4;
		int cardW = viewerRole == PlayerRole.DOCTOR ? 108 : 118;

		// Clamp start so 6 rows never overlap bottom bars on small screens
		int maxStackH = Math.max(60, screenH - topY - 40);
		int neededH = survs.size() * (rowH + gap);
		int y = neededH <= maxStackH ? topY + (maxStackH - neededH) / 4 : topY;

		for (ClientGameState.PlayerHudSnapshot s : survs) {
			SurvivorHealthState hs = s.healthState();
			int borderColor = switch (hs) {
				case INJURED -> 0xFFC93434;
				case ON_CHAIR -> 0xFF3FD5FF;
				case DEAD -> 0xFF353840;
				case ESCAPED -> 0xFF38B86A;
				default -> 0xFF424D5C;
			};
			int bgColor = (hs == SurvivorHealthState.DEAD) ? 0xBB0C0D10 : 0xCC11161E;

			g.fill(x - 1, y - 1, x + cardW + 1, y + rowH + 1, borderColor);
			g.fill(x, y, x + cardW, y + rowH, bgColor);
			if (hs == SurvivorHealthState.INJURED) {
				// Subtle crimson corner accent
				g.fill(x, y, x + 2, y + rowH, 0xFFE63946);
			} else if (hs == SurvivorHealthState.ON_CHAIR) {
				g.fill(x, y, x + 2, y + rowH, 0xFF4AD5FF);
			}

			// Static isometric 3D voxel player head (tint reflects health state)
			float tr = 1.0f, tg = 1.0f, tb = 1.0f, ta = 1.0f;
			if (hs == SurvivorHealthState.DEAD) {
				tr = 0.35f; tg = 0.35f; tb = 0.38f; ta = 0.85f;
			} else if (hs == SurvivorHealthState.ESCAPED) {
				tr = 0.65f; tg = 0.90f; tb = 0.72f; ta = 0.90f;
			} else if (hs == SurvivorHealthState.ON_CHAIR) {
				tr = 0.85f; tg = 0.95f; tb = 1.0f; ta = 1.0f;
			} else if (hs == SurvivorHealthState.INJURED) {
				tr = 1.0f; tg = 0.78f; tb = 0.78f; ta = 1.0f;
			}
			int headY = y + (rowH - headSize) / 2;
			PlayerHead3DRenderer.render(g, s.id(), x + 3, headY, headSize, tr, tg, tb, ta);

			// Small badge overlay for DEAD / ESCAPED
			if (hs == SurvivorHealthState.DEAD || hs == SurvivorHealthState.ESCAPED) {
				RenderSystem.enableBlend();
				RenderSystem.defaultBlendFunc();
				ResourceLocation badge = hs == SurvivorHealthState.DEAD ? STATUS_DEAD_ICON : STATUS_ESCAPED_ICON;
				g.blit(badge, x + 3 + headSize - 8, headY + headSize - 8, 9, 9, 0.0f, 0.0f, 32, 32, 32, 32);
				RenderSystem.disableBlend();
			}

			// Player name
			String name = s.name().length() > 11 ? s.name().substring(0, 10) + "…" : s.name();
			int nameColor = (hs == SurvivorHealthState.DEAD) ? 0xFF7D8590 : 0xFFEDF2F7;
			int textX = x + headSize + 6;
			g.drawString(font, name, textX, y + (compact ? 3 : 4), nameColor, false);

			// Bottom status line
			if (hs == SurvivorHealthState.ON_CHAIR && s.chairStages() <= 2) {
				int secs = Math.max(0, (int) Math.ceil(s.stageTimerTicks() / 20.0));
				g.drawString(font, secs + "s", textX, y + rowH - 9, 0xFF66E0FF, false);
			} else if (hs == SurvivorHealthState.ESCAPED) {
				g.drawString(font, Component.translatable("hospital.hud.escaped_short"), textX, y + rowH - 9, 0xFF6CE59A, false);
			} else if (hs == SurvivorHealthState.DEAD) {
				g.drawString(font, Component.translatable("hospital.hud.dead_short"), textX, y + rowH - 9, 0xFFE06C75, false);
			}

			// Role asymmetry (#18): Survivors see per-player 0/3 chair-stage pips; Doctor does NOT!
			if (viewerRole != PlayerRole.DOCTOR) {
				int pipX = x + cardW - 18;
				int pipY = y + rowH - 7;
				for (int p = 0; p < 3; p++) {
					boolean filled = p < s.chairStages();
					g.fill(pipX + p * 5, pipY, pipX + p * 5 + 3, pipY + 4,
							filled ? 0xFFE63946 : 0xFF333A46);
				}
			}

			y += rowH + gap;
		}
	}

	/**
	 * DbD-style circular total chair-stage counter shown exclusively to the Doctor.
	 */
	private static void renderTotalChairRing(GuiGraphics g, Font font, int x, int y, int total, int max) {
		int size = 28;
		float cx = x + size * 0.5f;
		float cy = y + size * 0.5f;
		float frac = Math.max(0.0f, Math.min(1.0f, total / (float) Math.max(1, max)));

		g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF3E4856);
		g.fill(x, y, x + size, y + size, 0xD80D1117);

		// Draw 12 crisp ring segments around the perimeter
		int segs = 12;
		int lit = Math.round(frac * segs);
		for (int i = 0; i < segs; i++) {
			double ang = -Math.PI / 2.0 + (i / (double) segs) * Math.PI * 2.0;
			int px = Math.round(cx + (float) Math.cos(ang) * 10.5f);
			int py = Math.round(cy + (float) Math.sin(ang) * 10.5f);
			g.fill(px - 1, py - 1, px + 2, py + 2, i < lit ? 0xFFE63946 : 0xFF2B323D);
		}

		String txt = total + "/" + max;
		g.pose().pushPose();
		g.pose().translate(cx, cy - 2.5f, 0);
		g.pose().scale(0.65f, 0.65f, 1.0f);
		g.drawCenteredString(font, txt, 0, 0, total >= max ? 0xFFFF6B6B : 0xFFF2F6FA);
		g.pose().popPose();

		g.drawString(font, Component.translatable("hospital.hud.chair_stages_label"), x + size + 5, y + 10, 0xFFB8C4D4, false);
	}

	private static void renderDoctorAbilityCards(GuiGraphics g, Font font, Minecraft mc, int w, int h) {
		ClientGameState.DoctorAbilitySnapshot ab = ClientGameState.getDoctorAbility();
		if (ab.state() == DoctorAbilityState.CHARGING_DISCHARGE) {
			drawProgressBar(g, font, w, h - 58,
					ab.chargeProgress(), "hospital.ability.discharge_charging", 0xFF4AD5FF, 0xFFD9F7FF);
		} else if (ab.state() == DoctorAbilityState.CHARGING_SCREAM) {
			drawProgressBar(g, font, w, h - 58,
					ab.chargeProgress(), "hospital.ability.scream_charging", 0xFFD946EF, 0xFFFAD6FF);
		} else if (ab.state() == DoctorAbilityState.DISCHARGE_CANCEL_SLOW
				|| ab.state() == DoctorAbilityState.DISCHARGE_POST_SLOW) {
			float secs = ab.slowRecoveryTicks() / 20.0f;
			g.drawCenteredString(font,
					Component.translatable("hospital.ability.discharge_slow",
							String.format(Locale.ROOT, "%.1f", secs)),
					w / 2, h - 58, 0xFF8BE9FD);
		}

		int cardW = 122;
		int cardH = 30;
		int x = w - cardW - 10;
		int y2 = h - cardH - 10;
		int y1 = y2 - cardH - 6;

		String rmbKey = mc.options.keyUse.getTranslatedKeyMessage().getString();
		String screamKey = ClientDoctorAbilityController.getScreamKeyDisplayName(mc);

		drawAbilityCard(g, font, x, y1, cardW, cardH,
				"hospital.ability.discharge_short", rmbKey, ab.dischargeCdTicks(), ab.dischargeCooldownProgress(), 0xFF2FA8D8);
		drawAbilityCard(g, font, x, y2, cardW, cardH,
				"hospital.ability.scream_short", screamKey, ab.screamCdTicks(), ab.screamCooldownProgress(), 0xFFC038D8);
	}

	private static void drawAbilityCard(
			GuiGraphics g, Font font, int x, int y, int w, int h,
			String nameKey, String keyHint, int cdTicks, float cdFrac, int accent
	) {
		int border = cdTicks > 0 ? 0xFF3A414E : accent;
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, border);
		g.fill(x, y, x + w, y + h, cdTicks > 0 ? 0xCC12141A : 0xDD151C26);
		g.fill(x, y, x + 3, y + h, cdTicks > 0 ? 0xFF4B5260 : accent);
		if (cdTicks > 0) {
			g.fill(x, y + h - 3, x + Math.round(w * (1.0f - cdFrac)), y + h, accent);
		}
		g.drawString(font, Component.translatable(nameKey), x + 7, y + 5, 0xFFF0F4FA, false);

		String pill = "[" + keyHint + "]";
		int pw = font.width(pill);
		g.drawString(font, pill, x + w - pw - 5, y + 5, 0xFF9AA8BC, false);

		Component status = cdTicks > 0
				? Component.translatable("hospital.ability.cd_fmt", String.format(Locale.ROOT, "%.1f", cdTicks / 20.0f))
				: Component.translatable("hospital.ability.ready");
		g.drawString(font, status, x + 7, y + 17, cdTicks > 0 ? 0xFFFFB4B4 : 0xFF8EF5A8, false);
	}

	private static void renderSurvivorSlotBar(GuiGraphics g, Font font, Minecraft mc, int w, int h) {
		List<HospitalPayloads.InventorySlotNetEntry> slots = ClientGameState.getInventorySlots();
		int maxStd = Math.max(1, ClientGameState.getEscapeConfig().survivorMaxObjectiveItems);
		int count = Math.max(1 + maxStd, slots.size());
		int slotSize = 32;
		int gap = 5;
		int specialDividerGap = 12;
		int totalW = count * slotSize + Math.max(0, count - 2) * gap + (count > 1 ? specialDividerGap : 0);
		int startX = (w - totalW) / 2;
		int y = h - slotSize - 10;
		int sel = Math.max(0, Math.min(count - 1, ClientGameState.getSelectedSlot()));

		for (int i = 0; i < count; i++) {
			int x = (i == 0)
					? startX
					: startX + slotSize + specialDividerGap + (i - 1) * (slotSize + gap);
			boolean selected = (i == sel);
			boolean isSpecial = (i == 0);
			int borderColor = selected ? 0xFFF4E4BA : (isSpecial ? 0xFF8C4646 : 0xFF3E4856);
			int bgColor = selected ? 0xEE1B222D : (isSpecial ? 0xCC181014 : 0xCC0F141B);
			g.fill(x - 1, y - 1, x + slotSize + 1, y + slotSize + 1, borderColor);
			g.fill(x, y, x + slotSize, y + slotSize, bgColor);

			if (i == 0 && count > 1) {
				// Subtle vertical divider line separating Special slot (1) from Objective slots (2..4)
				int divX = x + slotSize + specialDividerGap / 2;
				g.fill(divX, y + 3, divX + 1, y + slotSize - 3, 0x88586578);
			}

			if (i < slots.size() && slots.get(i).occupied()) {
				HospitalPayloads.InventorySlotNetEntry entry = slots.get(i);
				ObjectiveItemType type = ObjectiveItemType.fromId(entry.itemTypeId());
				if (type != null) {
					g.renderItem(GroundItemRenderer.cachedStack(type), x + 8, y + 7);
					if (type == ObjectiveItemType.MEDKIT && entry.maxCharges() > 0) {
						float frac = Math.max(0.0f, Math.min(1.0f, entry.charges() / (float) entry.maxCharges()));
						int barW = slotSize - 6;
						int bx = x + 3;
						int by = y + slotSize - 5;
						g.fill(bx, by, bx + barW, by + 3, 0xCC1A1E26);
						g.fill(bx, by, bx + Math.round(barW * frac), by + 3, 0xFF38C96B);

						String cTxt = String.valueOf(entry.charges());
						g.pose().pushPose();
						g.pose().translate(x + slotSize - 2, y + 2, 200);
						g.pose().scale(0.62f, 0.62f, 1.0f);
						g.drawString(font, cTxt, -font.width(cTxt), 0, 0xFF9DF7B8, true);
						g.pose().popPose();
					}
				}
			}

			g.pose().pushPose();
			g.pose().translate(x + 2, y + 2, 200);
			g.pose().scale(0.65f, 0.65f, 1.0f);
			g.drawString(font, String.valueOf(i + 1), 0, 0, selected ? 0xFFF5D061 : 0xFF9AA3B0, true);
			g.pose().popPose();
		}

		if (sel < slots.size() && slots.get(sel).occupied()) {
			HospitalPayloads.InventorySlotNetEntry e = slots.get(sel);
			Component lbl = e.displayArg().isEmpty()
					? Component.translatable(e.displayKey())
					: Component.translatable(e.displayKey(), Component.translatable(e.displayArg()));
			if (ObjectiveItemType.MEDKIT.getId().equals(e.itemTypeId()) && e.maxCharges() > 0) {
				lbl = lbl.copy().append(" (" + e.charges() + "/" + e.maxCharges() + ")");
			}
			String dropKeyName = mc.options.keyDrop.getTranslatedKeyMessage().getString();
			g.pose().pushPose();
			g.pose().translate(w / 2.0f, y - 11, 0);
			g.pose().scale(0.82f, 0.82f, 1.0f);
			g.drawCenteredString(font, lbl, 0, 0, 0xFFF4F8FC);
			g.pose().popPose();

			g.pose().pushPose();
			g.pose().translate(w / 2.0f, y + slotSize + 2, 0);
			g.pose().scale(0.62f, 0.62f, 1.0f);
			g.drawCenteredString(font, Component.literal("[" + dropKeyName + "]"), 0, 0, 0xFFAEB8C4);
			g.pose().popPose();
		}
	}

	private static void renderContextualPrompt(GuiGraphics g, Font font, Minecraft mc, int w, int h, PlayerRole role) {
		if (mc.level == null) {
			return;
		}
		if (role == PlayerRole.DOCTOR) {
			if (mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
				var state = mc.level.getBlockState(bhr.getBlockPos());
				var block = state.getBlock();
				String rmb = mc.options.keyUse.getTranslatedKeyMessage().getString();
				if (block instanceof com.hospital.block.SoloHatchBlock && state.getValue(com.hospital.block.SoloHatchBlock.OPEN)) {
					drawPromptChip(g, font, w / 2, h - 80, Component.translatable("hospital.hud.prompt_solo_hatch_doctor", rmb), 0xFFFFB4A2);
				} else if (block instanceof com.hospital.block.SoloEscapeWindowBlock && !state.getValue(com.hospital.block.SoloEscapeWindowBlock.BOARDED)) {
					drawPromptChip(g, font, w / 2, h - 80, Component.translatable("hospital.hud.prompt_solo_window_doctor", rmb), 0xFFFFB4A2);
				}
			}
			return;
		}
		if (role != PlayerRole.SURVIVOR) {
			return;
		}
		// Ground item hover prompt takes priority (cleanly above 3-slot bar)
		HospitalPayloads.GroundItemNetEntry hov = ClientObjectiveController.getHoveredItem();
		if (hov != null) {
			Component name = hov.displayArg().isEmpty()
					? Component.translatable(hov.displayKey())
					: Component.translatable(hov.displayKey(), Component.translatable(hov.displayArg()));
			String pickupKeyName = HospitalModClient.pickupKey.getTranslatedKeyMessage().getString();
			Component line = Component.translatable("hospital.hud.prompt_pickup", pickupKeyName, name);
			drawPromptChip(g, font, w / 2, h - 80, line, 0xFFFDF0A6);
			return;
		}

		// Fast crosshair block prompt (zero alloc)
		if (mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
			var state = mc.level.getBlockState(bhr.getBlockPos());
			var block = state.getBlock();
			String rmb = mc.options.keyUse.getTranslatedKeyMessage().getString();
			Component prompt = null;
			if (block instanceof com.hospital.block.SoloHatchBlock && state.getValue(com.hospital.block.SoloHatchBlock.OPEN)) {
				prompt = Component.translatable("hospital.hud.prompt_solo_hatch_survivor", rmb);
			} else if (block instanceof com.hospital.block.SoloEscapeWindowBlock && !state.getValue(com.hospital.block.SoloEscapeWindowBlock.BOARDED)) {
				prompt = Component.translatable("hospital.hud.prompt_solo_window_survivor", rmb);
			} else if (block instanceof com.hospital.block.ElectricChairBlock) {
				prompt = Component.translatable("hospital.hud.prompt_chair_rescue", rmb);
			} else if (block instanceof com.hospital.block.LockedDoorBlock) {
				prompt = Component.translatable("hospital.hud.prompt_locked_door", rmb);
			} else if (block instanceof com.hospital.block.ElectricalPanelBlock) {
				prompt = Component.translatable("hospital.hud.prompt_panel", rmb);
			} else if (block instanceof com.hospital.block.ElevatorReaderBlock) {
				prompt = Component.translatable("hospital.hud.prompt_reader", rmb);
			} else if (block instanceof com.hospital.block.ElevatorButtonBlock) {
				prompt = Component.translatable("hospital.hud.prompt_elevator_btn", rmb);
			} else if (block instanceof com.hospital.block.SewerBarrierBlock) {
				prompt = Component.translatable("hospital.hud.prompt_sewer", rmb);
			} else if (block instanceof com.hospital.block.VentHatchBlock) {
				prompt = Component.translatable("hospital.hud.prompt_vent", rmb);
			} else if (block instanceof com.hospital.block.HelicopterBlock
					|| block instanceof com.hospital.block.HelicopterPartBlock) {
				prompt = Component.translatable("hospital.hud.prompt_heli", rmb);
			}
			if (prompt != null) {
				drawPromptChip(g, font, w / 2, h - 80, prompt, 0xFFD9ECFF);
				return;
			}
		} else if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult ehr
				&& ehr.getEntity() instanceof net.minecraft.world.entity.player.Player target) {
			String rmb = mc.options.keyUse.getTranslatedKeyMessage().getString();
			if (ClientChairController.isOccupantAliveOnChair(target.getUUID())) {
				drawPromptChip(g, font, w / 2, h - 80, Component.translatable("hospital.hud.prompt_chair_rescue", rmb), 0xFFFFEAC2);
				return;
			}
		}

		// Contextual Special Slot (Slot 1) usage prompt
		if (mc.player != null && ClientGameState.getSelectedSlot() == 0) {
			List<HospitalPayloads.InventorySlotNetEntry> slots = ClientGameState.getInventorySlots();
			if (!slots.isEmpty() && slots.get(0).occupied()) {
				HospitalPayloads.InventorySlotNetEntry e = slots.get(0);
				ObjectiveItemType type = ObjectiveItemType.fromId(e.itemTypeId());
				String rmb = mc.options.keyUse.getTranslatedKeyMessage().getString();
				if (type == ObjectiveItemType.MEDKIT && e.charges() > 0) {
					SurvivorHealthState hs = ClientHealthController.getInfo(mc.player.getUUID()).state;
					if (hs == SurvivorHealthState.INJURED) {
						drawPromptChip(g, font, w / 2, h - 80,
								Component.translatable("hospital.hud.prompt_medkit_heal", rmb, e.charges(), e.maxCharges()),
								0xFF9DF7B8);
					}
				} else if (type == ObjectiveItemType.PEBBLE && e.charges() > 0) {
					drawPromptChip(g, font, w / 2, h - 80,
							Component.translatable("hospital.hud.prompt_pebble_throw", rmb),
							0xFFE0E6EE);
				}
			}
		}
	}

	private static void drawPromptChip(GuiGraphics g, Font font, int cx, int y, Component text, int color) {
		int tw = font.width(text);
		int x = cx - tw / 2;
		g.fill(x - 6, y - 3, x + tw + 6, y + font.lineHeight + 2, 0xBB0D1117);
		g.drawString(font, text, x, y, color, false);
	}

	private static void renderMenuHintPill(GuiGraphics g, Font font, int anchorX, int y, boolean rightAligned) {
		String menuKey = HospitalModClient.sharedMenuKey.getTranslatedKeyMessage().getString();
		Component text = Component.translatable("hospital.hud.menu_hint", menuKey);
		int tw = font.width(text);
		int x = rightAligned ? (anchorX - tw - 8) : anchorX;
		g.fill(x - 1, y - 1, x + tw + 9, y + font.lineHeight + 5, 0xFF3A4452);
		g.fill(x, y, x + tw + 8, y + font.lineHeight + 4, 0xBB0D1117);
		g.drawString(font, text, x + 4, y + 2, 0xFFB8C4D4, false);
	}

	private static void drawProgressBar(
			GuiGraphics g, Font font, int screenWidth, int by,
			float progress, String labelKey, int fillColor, int textColor
	) {
		int barW = 146;
		int barH = 8;
		int bx = (screenWidth - barW) / 2;
		g.fill(bx - 2, by - 2, bx + barW + 2, by + barH + 2, 0xCC0D1117);
		g.fill(bx, by, bx + Math.round(barW * Math.max(0.0f, Math.min(1.0f, progress))), by + barH, fillColor);
		g.drawCenteredString(font, Component.translatable(labelKey), screenWidth / 2, by - 11, textColor);
	}

	private static void renderBanner(GuiGraphics g, Font font, int screenWidth, Component bannerText, int ticksRemaining) {
		int fadeTicks = 20;
		float alpha = ticksRemaining < fadeTicks ? ticksRemaining / (float) fadeTicks : 1.0f;
		int textAlpha = Math.max(4, Math.min(255, Math.round(alpha * 255.0f)));
		int bgAlpha = Math.max(0, Math.min(190, Math.round(alpha * 190.0f)));

		int textWidth = font.width(bannerText);
		int x = (screenWidth - textWidth) / 2;
		int y = 18;
		g.fill(x - 10, y - 5, x + textWidth + 10, y + font.lineHeight + 5, (bgAlpha << 24) | 0x0D1117);
		g.drawString(font, bannerText, x, y, (textAlpha << 24) | 0xE6F2FF, true);
	}

	private static ExitStatus resolveExitStatus(ExitType type) {
		switch (type) {
			case HELICOPTER -> {
				HospitalPayloads.HelicopterStatePayload h = ClientGameState.getHelicopterState();
				if (h != null) {
					if ("DEPARTED".equals(h.phase())) return ExitStatus.DEPARTED;
					if (!"INCOMPLETE".equals(h.phase())) return ExitStatus.READY;
					return ExitStatus.INACTIVE;
				}
			}
			case ELEVATOR_WEST -> {
				HospitalPayloads.ElevatorStatePayload e = ClientGameState.getElevatorState();
				if (e != null) return (e.powerRestored() && e.westUnlocked()) ? ExitStatus.READY : ExitStatus.INACTIVE;
			}
			case ELEVATOR_EAST -> {
				HospitalPayloads.ElevatorStatePayload e = ClientGameState.getElevatorState();
				if (e != null) return (e.powerRestored() && e.eastUnlocked()) ? ExitStatus.READY : ExitStatus.INACTIVE;
			}
			case SEWER -> {
				HospitalPayloads.SewerStatePayload s = ClientGameState.getSewerState();
				if (s != null) return (s.boardsCleared() && s.barCleared() && s.hatchCleared()) ? ExitStatus.READY : ExitStatus.INACTIVE;
			}
		}
		for (ClientGameState.ExitMarkerSnapshot m : ClientGameState.getExitMarkers()) {
			if (m.exitType() == type) {
				return m.status();
			}
		}
		return ExitStatus.INACTIVE;
	}
}
