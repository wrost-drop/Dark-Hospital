package com.hospital.client.hud;

import net.minecraft.client.gui.GuiGraphics;

/**
 * Smooth fullscreen fade-to-black -> solid-black hold -> fade-in transition
 * played when a Survivor is captured and teleported onto an Electric Chair
 * or executed into Spectator mode, so they never see the teleport itself.
 */
public final class EyeTransitionOverlay {
	private static boolean active = false;
	private static int closeTicks = 8;
	private static int holdTicks = 12;
	private static int openTicks = 12;
	private static int elapsedTicks = 0;

	private EyeTransitionOverlay() {
	}

	public static float computeBlackoutAlpha(float elapsed, int closeTicks, int holdTicks, int openTicks) {
		int safeClose = Math.max(1, closeTicks);
		int safeHold = Math.max(0, holdTicks);
		int safeOpen = Math.max(1, openTicks);
		if (elapsed <= 0.0f) {
			return 0.0f;
		}
		if (elapsed < safeClose) {
			float p = Math.min(1.0f, elapsed / safeClose);
			return p * p; // easeInQuad -> solid black
		}
		if (elapsed < safeClose + safeHold) {
			return 1.0f; // 100% solid opaque black hides teleport completely
		}
		if (elapsed < safeClose + safeHold + safeOpen) {
			float p = Math.min(1.0f, (elapsed - safeClose - safeHold) / safeOpen);
			float inv = 1.0f - p;
			return inv * inv; // easeOutQuad -> normal chair camera
		}
		return 0.0f;
	}

	public static void trigger(int close, int hold, int open) {
		closeTicks = Math.max(1, close);
		holdTicks = Math.max(0, hold);
		openTicks = Math.max(1, open);
		elapsedTicks = 0;
		active = true;
	}

	public static void clear() {
		active = false;
		elapsedTicks = 0;
	}

	public static void tick() {
		if (!active) {
			return;
		}
		elapsedTicks++;
		if (elapsedTicks >= closeTicks + holdTicks + openTicks) {
			active = false;
		}
	}

	public static void render(GuiGraphics graphics, float partialTick) {
		if (!active) {
			return;
		}
		float alpha = computeBlackoutAlpha(elapsedTicks + partialTick, closeTicks, holdTicks, openTicks);
		if (alpha <= 0.005f) {
			return;
		}
		int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0f)));
		int w = graphics.guiWidth();
		int h = graphics.guiHeight();
		graphics.fill(0, 0, w, h, a << 24);
	}
}
