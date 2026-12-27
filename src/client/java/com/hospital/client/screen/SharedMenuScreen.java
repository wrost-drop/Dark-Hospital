package com.hospital.client.screen;

import com.hospital.client.HospitalModClient;
import com.hospital.client.doctor.ClientDoctorAbilityController;
import com.hospital.client.render.GroundItemRenderer;
import com.hospital.client.state.ClientGameState;
import com.hospital.client.window.ClientVaultController;
import com.hospital.config.HospitalConfig;
import com.hospital.core.PlayerRole;
import com.hospital.network.HospitalPayloads;
import com.hospital.objective.ObjectiveItemType;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/**
 * Fullscreen dark-glass E menu shown strictly during ACTIVE matches (identical for admins & players!).
 * - Zero admin buttons in ACTIVE
 * - Survivor: 3-slot inventory replica + hover description card (NO drop button) + Open Guide
 * - Doctor: live ability overview cards + Open Guide
 */
public class SharedMenuScreen extends Screen {
	private int hoveredSlot = -1;

	public SharedMenuScreen() {
		super(Component.translatable("hospital.menu.title"));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void init() {
		int rightCenter = (int) (this.width * 0.78);
		int cy = this.height / 2;
		this.addRenderableWidget(Button.builder(
				Component.translatable("hospital.menu.open_guide"),
				btn -> Minecraft.getInstance().setScreen(new GuideScreen(this))
		).bounds(rightCenter - 78, cy - 22, 156, 28).build());

		this.addRenderableWidget(Button.builder(
				Component.translatable("hospital.screen.close"),
				btn -> this.onClose()
		).bounds(rightCenter - 55, cy + 16, 110, 22).build());
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		InputConstants.Key menuKey = KeyBindingHelper.getBoundKeyOf(HospitalModClient.sharedMenuKey);
		InputConstants.Key invKey = KeyBindingHelper.getBoundKeyOf(Minecraft.getInstance().options.keyInventory);
		boolean isMenu = menuKey.getType() == InputConstants.Type.KEYSYM && keyCode == menuKey.getValue();
		boolean isInv = invKey.getType() == InputConstants.Type.KEYSYM && keyCode == invKey.getValue();
		if (isMenu || isInv) {
			this.onClose();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		g.fill(0, 0, this.width, this.height, 0xCC090D12);
		int splitX = (int) (this.width * 0.56);
		g.fill(splitX, 32, splitX + 1, this.height - 32, 0x554E5C6E);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);

		int splitX = (int) (this.width * 0.56);
		PlayerRole role = HospitalModClient.getPlayerRole();
		g.drawCenteredString(this.font,
				Component.translatable(role == PlayerRole.DOCTOR ? "hospital.menu.title_doctor" : "hospital.menu.title_survivor"),
				splitX / 2, 18, role == PlayerRole.DOCTOR ? 0xFFFF7A7A : 0xFF7AD7F0);

		if (role == PlayerRole.DOCTOR) {
			renderDoctorLeftPanel(g, splitX);
		} else {
			renderSurvivorLeftPanel(g, splitX, mouseX, mouseY);
		}

		int rightCenter = (int) (this.width * 0.78);
		g.drawCenteredString(this.font, Component.translatable("hospital.menu.guide_hint"),
				rightCenter, this.height / 2 - 42, 0xFFB8C4D4);
	}

	private void renderSurvivorLeftPanel(GuiGraphics g, int panelW, int mouseX, int mouseY) {
		List<HospitalPayloads.InventorySlotNetEntry> slots = ClientGameState.getInventorySlots();
		int maxStd = Math.max(1, ClientGameState.getEscapeConfig().survivorMaxObjectiveItems);
		int count = Math.max(1 + maxStd, slots.size());
		int slotSize = 40;
		int gap = 8;
		int specialDividerGap = 14;
		int totalW = count * slotSize + Math.max(0, count - 2) * gap + (count > 1 ? specialDividerGap : 0);
		int startX = (panelW - totalW) / 2;
		int slotY = 58;

		this.hoveredSlot = -1;
		for (int i = 0; i < count; i++) {
			int x = (i == 0)
					? startX
					: startX + slotSize + specialDividerGap + (i - 1) * (slotSize + gap);
			boolean hover = mouseX >= x && mouseX <= x + slotSize && mouseY >= slotY && mouseY <= slotY + slotSize;
			if (hover) {
				this.hoveredSlot = i;
			}
			boolean sel = (i == ClientGameState.getSelectedSlot());
			boolean isSpecial = (i == 0);
			int border = hover ? 0xFF7AD7F0 : (sel ? 0xFFF4E4BA : (isSpecial ? 0xFF8C4646 : 0xFF3E4856));
			g.fill(x - 2, slotY - 2, x + slotSize + 2, slotY + slotSize + 2, border);
			g.fill(x, slotY, x + slotSize, slotY + slotSize, hover ? 0xEE222B38 : (isSpecial ? 0xDD1A1115 : 0xDD11161E));

			if (i == 0 && count > 1) {
				int divX = x + slotSize + specialDividerGap / 2;
				g.fill(divX, slotY + 4, divX + 1, slotY + slotSize - 4, 0x88586578);
			}

			if (i < slots.size() && slots.get(i).occupied()) {
				HospitalPayloads.InventorySlotNetEntry entry = slots.get(i);
				ObjectiveItemType type = ObjectiveItemType.fromId(entry.itemTypeId());
				if (type != null) {
					g.pose().pushPose();
					g.pose().translate(x + 4, slotY + 4, 0);
					g.pose().scale(2.0f, 2.0f, 1.0f);
					g.renderItem(GroundItemRenderer.cachedStack(type), 0, 0);
					g.pose().popPose();
					if (type == ObjectiveItemType.MEDKIT && entry.maxCharges() > 0) {
						String cTxt = String.valueOf(entry.charges());
						g.drawString(this.font, cTxt, x + slotSize - this.font.width(cTxt) - 2, slotY + slotSize - 10, 0xFF9DF7B8, true);
					}
				}
			}
			g.drawString(this.font, String.valueOf(i + 1), x + 3, slotY + 3, 0xFF9AA8BC, true);
		}

		// Detail card below the 3 slots (shows hovered slot, or selected slot by default)
		int inspectIdx = this.hoveredSlot >= 0 ? this.hoveredSlot : ClientGameState.getSelectedSlot();
		int cardX = 24;
		int cardW = Math.max(160, panelW - 48);
		int cardY = slotY + slotSize + 20;
		int cardH = Math.max(96, this.height - cardY - 34);

		g.fill(cardX - 1, cardY - 1, cardX + cardW + 1, cardY + cardH + 1, 0xFF3E4856);
		g.fill(cardX, cardY, cardX + cardW, cardY + cardH, 0xDD11161E);

		if (inspectIdx >= 0 && inspectIdx < slots.size() && slots.get(inspectIdx).occupied()) {
			HospitalPayloads.InventorySlotNetEntry entry = slots.get(inspectIdx);
			ObjectiveItemType type = ObjectiveItemType.fromId(entry.itemTypeId());
			Component itemName = entry.displayArg().isEmpty()
					? Component.translatable(entry.displayKey())
					: Component.translatable(entry.displayKey(), Component.translatable(entry.displayArg()));

			int ty = cardY + 10;
			g.drawString(this.font, itemName, cardX + 10, ty, 0xFFFDF0A6, true);
			ty += 16;
			if (type != null) {
				String id = type.getId();
				Component typeLbl = Component.translatable("hospital.item.meta.type_prefix")
						.append(": ")
						.append(Component.translatable("hospital.item.type." + id));
				g.drawString(this.font, typeLbl, cardX + 10, ty, 0xFF7AD7F0, false);
				ty += 14;

				boolean consumable = isConsumable(type);
				Component useLbl = Component.translatable(consumable ? "hospital.item.meta.consumed" : "hospital.item.meta.reusable");
				g.drawString(this.font, useLbl, cardX + 10, ty, consumable ? 0xFFFFB4B4 : 0xFF8EF5A8, false);
				ty += 14;

				if (type == ObjectiveItemType.MEDKIT && entry.maxCharges() > 0) {
					Component chargesLbl = Component.translatable("hospital.item.meta.charges", entry.charges(), entry.maxCharges());
					g.drawString(this.font, chargesLbl, cardX + 10, ty, 0xFF9DF7B8, false);
					ty += 14;
				} else if (type == ObjectiveItemType.PEBBLE) {
					Component singleLbl = Component.translatable("hospital.item.meta.single_use");
					g.drawString(this.font, singleLbl, cardX + 10, ty, 0xFFFFD166, false);
					ty += 14;
				}
				ty += 2;

				Component desc = Component.translatable("hospital.item.desc." + id);
				for (var line : this.font.split(desc, cardW - 20)) {
					g.drawString(this.font, line, cardX + 10, ty, 0xFFDDE3EC, false);
					ty += 11;
				}
			}
		} else {
			g.drawCenteredString(this.font, Component.translatable("hospital.menu.empty_slot"),
					cardX + cardW / 2, cardY + cardH / 2 - 4, 0xFF7D8590);
		}
	}

	private void renderDoctorLeftPanel(GuiGraphics g, int panelW) {
		HospitalConfig dCfg = ClientGameState.getDoctorConfig();
		HospitalConfig cCfg = com.hospital.client.camera.ClientCameraController.getClientConfig();
		Minecraft mc = Minecraft.getInstance();
		String screamKey = ClientDoctorAbilityController.getScreamKeyDisplayName(mc);

		int cardX = 20;
		int cardW = Math.max(180, panelW - 40);
		int y = 44;

		y = drawDoctorCard(g, cardX, y, cardW, 0xFFE63946,
				Component.translatable("hospital.menu.doc.scalpel_title"),
				Component.translatable("hospital.menu.doc.scalpel_desc",
						String.format(Locale.ROOT, "%.1f", cCfg.lungeDistanceBlocks),
						String.format(Locale.ROOT, "%.1f", cCfg.doctorHitLockSeconds)));
		y = drawDoctorCard(g, cardX, y, cardW, 0xFF2FA8D8,
				Component.translatable("hospital.menu.doc.discharge_title"),
				Component.translatable("hospital.menu.doc.discharge_desc",
						String.format(Locale.ROOT, "%.1f", dCfg.dischargeChargeSeconds),
						String.format(Locale.ROOT, "%.1f", dCfg.dischargeRangeBlocks),
						String.format(Locale.ROOT, "%.1f", dCfg.dischargeBlockInteractSeconds),
						String.format(Locale.ROOT, "%.1f", dCfg.dischargeCooldownSeconds)));
		y = drawDoctorCard(g, cardX, y, cardW, 0xFFC038D8,
				Component.translatable("hospital.menu.doc.scream_title", screamKey),
				Component.translatable("hospital.menu.doc.scream_desc",
						String.format(Locale.ROOT, "%.1f", dCfg.wailingScreamChargeSeconds),
						String.format(Locale.ROOT, "%.0f", dCfg.wailingScreamCooldownSeconds),
						String.format(Locale.ROOT, "%.1f", dCfg.wailingScreamAuraSeconds)));
		drawDoctorCard(g, cardX, y, cardW, 0xFFF4A261,
				Component.translatable("hospital.menu.doc.terror_title"),
				Component.translatable("hospital.menu.doc.terror_desc",
						String.format(Locale.ROOT, "%.0f", dCfg.terrorRadiusBlocks),
						String.format(Locale.ROOT, "%.1f", dCfg.redStainLengthBlocks),
						String.format(Locale.ROOT, "%.1f", dCfg.redStainWidthBlocks)));
	}

	private int drawDoctorCard(GuiGraphics g, int x, int y, int w, int accent, Component title, Component body) {
		var lines = this.font.split(body, w - 18);
		int h = 22 + lines.size() * 10;
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF3E4856);
		g.fill(x, y, x + w, y + h, 0xDD11161E);
		g.fill(x, y, x + 3, y + h, accent);
		g.drawString(this.font, title, x + 9, y + 6, 0xFFF0F4FA, true);
		int ly = y + 18;
		for (var line : lines) {
			g.drawString(this.font, line, x + 9, ly, 0xFFC9D4E2, false);
			ly += 10;
		}
		return y + h + 8;
	}

	public static boolean isConsumable(ObjectiveItemType type) {
		return switch (type) {
			case KEY_BASEMENT, KEY_ROOF, KEY_ROOM, KEYCARD_ELEVATOR_WEST, KEYCARD_ELEVATOR_EAST ->
					ClientGameState.getEscapeConfig().consumeKeysOnUnlock;
			case FUSE, CIRCUIT_BOARD, ROTOR_BLADE, WINDSHIELD, DIESEL_FUEL, MEDKIT, PEBBLE -> true;
			case CROWBAR, WIRE_CUTTERS, SCREWDRIVER -> false;
		};
	}
}
