package com.hospital.client.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Linear horizontal Stage 2 Electric Chair skill check overlay.
 */
public final class SkillCheckOverlay {
	private static boolean active = false;
	private static boolean resolved = false;
	private static boolean lastSuccess = false;
	private static int checkId = -1;
	private static int warningTicks = 0;
	private static int sweepTicks = 22;
	private static int sweepElapsed = 0;
	private static int flashTicks = 0;
	private static float zoneStart = 0.4f;
	private static float zoneWidth = 0.16f;

	private SkillCheckOverlay() {
	}

	public static void start(int id, int warn, int sweep, float zStart, float zWidth) {
		checkId = id;
		warningTicks = Math.max(0, warn);
		sweepTicks = Math.max(1, sweep);
		sweepElapsed = 0;
		zoneStart = zStart;
		zoneWidth = zWidth;
		active = true;
		resolved = false;
		flashTicks = 0;
	}

	public static void resolve(boolean success) {
		resolved = true;
		lastSuccess = success;
		flashTicks = 10;
	}

	public static void markInputSent() {
		resolved = true;
	}

	public static boolean isAcceptingInput() {
		return active && !resolved;
	}

	public static int getActiveCheckId() {
		return checkId;
	}

	public static float getCursorProgress() {
		if (warningTicks > 0) {
			return 0.0f;
		}
		return Math.max(0.0f, Math.min(1.0f, sweepElapsed / (float) sweepTicks));
	}

	public static void clear() {
		active = false;
		resolved = false;
		flashTicks = 0;
	}

	public static void tick() {
		if (flashTicks > 0) {
			flashTicks--;
			if (flashTicks == 0) {
				active = false;
			}
			return;
		}
		if (!active) {
			return;
		}
		if (warningTicks > 0) {
			warningTicks--;
			return;
		}
		sweepElapsed++;
		if (sweepElapsed > sweepTicks + 4) {
			active = false;
		}
	}

	public static void render(GuiGraphics graphics, Font font, float partialTick) {
		if (!active) {
			return;
		}
		int sw = graphics.guiWidth();
		int sh = graphics.guiHeight();
		int barW = 180;
		int barH = 12;
		int x = (sw - barW) / 2;
		int y = sh / 2 + 34;

		int borderColor = flashTicks > 0
				? (lastSuccess ? 0xFF38C96B : 0xFFE63946)
				: (warningTicks > 0 ? 0xFFFFD166 : 0xCC22262E);
		graphics.fill(x - 2, y - 2, x + barW + 2, y + barH + 2, borderColor);
		graphics.fill(x, y, x + barW, y + barH, 0xE6101216);

		// Target success zone
		int zx0 = x + Math.round(barW * zoneStart);
		int zx1 = x + Math.round(barW * (zoneStart + zoneWidth));
		graphics.fill(zx0, y, zx1, y + barH, 0xFF2ECC71);

		// Moving white cursor
		float prog = warningTicks > 0
				? 0.0f
				: Math.max(0.0f, Math.min(1.0f, (sweepElapsed + partialTick) / (float) sweepTicks));
		int cx = x + Math.round(barW * prog);
		graphics.fill(cx - 1, y - 3, cx + 2, y + barH + 3, 0xFFFFFFFF);

		Component hint = Component.translatable("hospital.chair.skillcheck_prompt");
		graphics.drawCenteredString(font, hint, sw / 2, y - 13, 0xFFF2F2F2);
	}
}
