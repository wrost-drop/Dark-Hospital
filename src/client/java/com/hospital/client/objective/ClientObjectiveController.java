package com.hospital.client.objective;

import com.hospital.block.ElectricChairBlock;
import com.hospital.block.ElectricalPanelBlock;
import com.hospital.block.ElevatorButtonBlock;
import com.hospital.block.ElevatorReaderBlock;
import com.hospital.block.HelicopterBlock;
import com.hospital.block.HelicopterPartBlock;
import com.hospital.block.LockedDoorBlock;
import com.hospital.block.SewerBarrierBlock;
import com.hospital.block.SoloEscapeWindowBlock;
import com.hospital.block.SoloHatchBlock;
import com.hospital.block.VentHatchBlock;
import com.hospital.client.HospitalModClient;
import com.hospital.client.chair.ClientChairController;
import com.hospital.client.state.ClientGameState;
import com.hospital.client.window.ClientVaultController;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.client.combat.ClientHealthController;
import com.hospital.network.HospitalPayloads;
import com.hospital.objective.ObjectiveItemType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side input controller for Phase 5 objective gameplay:
 * - Crosshair raycast against flat ground items (within groundItemPickupReachBlocks)
 * - Pickup via pickupKey (F) — Survivors ONLY
 * - Dynamic Drop via MinecraftKeybindMixin (Q by default, respects user rebinds!)
 * - Slot selection via MinecraftKeybindMixin (1-3 hotbar keys, respects user rebinds!)
 * - RMB hold for Helicopter install (1.0s), Doctor Helicopter eject (2.0s), Sewer barriers (2.0s)
 * - Helicopter Pilot Start Engine (Space) / Exit (Shift) prompts
 */
public final class ClientObjectiveController {
	private static HospitalPayloads.GroundItemNetEntry hoveredItem = null;
	private static boolean prevPickupDown = false;
	private static boolean prevStartDown = false;
	private static boolean prevExitDown = false;
	private static boolean prevUseDown = false;
	private static String activeHoldKind = "";
	private static BlockPos activeHoldPos = BlockPos.ZERO;
	private static boolean doctorEjectHolding = false;
	private static boolean specialUseHolding = false;

	private ClientObjectiveController() {
	}

	public static boolean shouldInterceptMatchKeys(MatchState matchState, PlayerRole role, boolean isSpectator) {
		return matchState == MatchState.ACTIVE
				&& !isSpectator
				&& (role == PlayerRole.SURVIVOR || role == PlayerRole.DOCTOR);
	}

	public static void handleInterceptedDrop(Minecraft mc) {
		if (mc == null || mc.player == null || mc.screen != null) {
			return;
		}
		if (!shouldInterceptMatchKeys(HospitalModClient.getMatchState(), HospitalModClient.getPlayerRole(), mc.player.isSpectator())) {
			return;
		}
		if (HospitalModClient.getPlayerRole() != PlayerRole.SURVIVOR || ClientGameState.isPlayerInVent(mc.player.getUUID())) {
			return;
		}
		SurvivorHealthState hs = ClientHealthController.getInfo(mc.player.getUUID()).state;
		if (hs == SurvivorHealthState.HEALTHY || hs == SurvivorHealthState.INJURED) {
			ClientPlayNetworking.send(new HospitalPayloads.DropObjectiveItemPayload(ClientGameState.getSelectedSlot()));
		}
	}

	public static void handleInterceptedSlotKey(int slotIndex) {
		int totalSlots = 1 + Math.max(1, ClientGameState.getEscapeConfig().survivorMaxObjectiveItems);
		if (slotIndex < 0 || slotIndex >= totalSlots) {
			return;
		}
		if (HospitalModClient.getMatchState() != MatchState.ACTIVE || HospitalModClient.getPlayerRole() != PlayerRole.SURVIVOR) {
			return;
		}
		if (ClientGameState.getSelectedSlot() != slotIndex) {
			if (specialUseHolding && slotIndex != 0) {
				specialUseHolding = false;
				ClientPlayNetworking.send(new HospitalPayloads.SpecialItemUsePayload(false));
			}
			ClientPlayNetworking.send(new HospitalPayloads.SelectInventorySlotPayload(slotIndex));
		}
	}

	public static HospitalPayloads.GroundItemNetEntry getHoveredItem() {
		return hoveredItem;
	}

	public static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null || HospitalModClient.getMatchState() != MatchState.ACTIVE) {
			releaseHolds();
			hoveredItem = null;
			return;
		}
		if (mc.screen != null) {
			releaseHolds();
			return;
		}

		PlayerRole role = HospitalModClient.getPlayerRole();
		boolean inVent = ClientGameState.isPlayerInVent(player.getUUID());
		if (inVent || player.isSpectator()) {
			releaseHolds();
			hoveredItem = null;
			return;
		}

		// 1. Update hovered ground item (Survivors see pickup prompt; Doctor sees glow/no prompt)
		if (role == PlayerRole.SURVIVOR) {
			hoveredItem = raycastGroundItem(player, ClientGameState.getEscapeConfig().groundItemPickupReachBlocks);
		} else {
			hoveredItem = null;
		}

		// 2. Survivor pickup (F); Q drop & 1-3 slot selection are intercepted at handleKeybinds HEAD
		boolean pickupDown = HospitalModClient.pickupKey.isDown();
		boolean pickupJust = pickupDown && !prevPickupDown;
		prevPickupDown = pickupDown;

		if (role == PlayerRole.SURVIVOR) {
			SurvivorHealthState hs = ClientHealthController.getInfo(player.getUUID()).state;
			boolean canAct = (hs == SurvivorHealthState.HEALTHY || hs == SurvivorHealthState.INJURED);

			if (canAct && pickupJust && hoveredItem != null) {
				ClientPlayNetworking.send(new HospitalPayloads.PickupObjectiveItemPayload(hoveredItem.instanceId()));
			}

			// Helicopter passenger controls (Start Engine = Space, Exit = Shift)
			HospitalPayloads.HelicopterStatePayload heli = ClientGameState.getHelicopterState();
			if (heli != null && heli.passengers().contains(player.getUUID())) {
				boolean startDown = mc.options.keyJump.isDown();
				if (startDown && !prevStartDown && heli.passengers().get(0).equals(player.getUUID())) {
					ClientPlayNetworking.send(new HospitalPayloads.HelicopterActionPayload("START_ENGINE"));
				}
				prevStartDown = startDown;

				boolean exitDown = mc.options.keyShift.isDown();
				if (exitDown && !prevExitDown) {
					ClientPlayNetworking.send(new HospitalPayloads.HelicopterActionPayload("EXIT"));
				}
				prevExitDown = exitDown;
			} else {
				prevStartDown = false;
				prevExitDown = false;
			}
		}

		// 3. RMB hold interactions (Helicopter install/board, Doctor Helicopter eject, Sewer barriers)
		boolean useDown = mc.options.keyUse.isDown();
		boolean useJust = useDown && !prevUseDown;
		prevUseDown = useDown;

		if (useJust && mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
			BlockPos pos = bhr.getBlockPos();
			var blockState = mc.level.getBlockState(pos);
			var block = blockState.getBlock();
			boolean isOpenSoloEscape = (block instanceof SoloHatchBlock && blockState.getValue(SoloHatchBlock.OPEN))
					|| (block instanceof SoloEscapeWindowBlock && !blockState.getValue(SoloEscapeWindowBlock.BOARDED));
			if (isOpenSoloEscape && (role == PlayerRole.SURVIVOR || role == PlayerRole.DOCTOR)) {
				activeHoldKind = "SOLO_ESCAPE";
				activeHoldPos = pos;
				ClientPlayNetworking.send(new HospitalPayloads.ObjectiveHoldPayload("SOLO_ESCAPE", pos, true));
			} else if (role == PlayerRole.SURVIVOR) {
				if (block instanceof HelicopterBlock || block instanceof HelicopterPartBlock) {
					HospitalPayloads.HelicopterStatePayload hState = ClientGameState.getHelicopterState();
					BlockPos targetHeliPos = (hState != null) ? hState.pos() : pos;
					activeHoldKind = "HELI";
					activeHoldPos = targetHeliPos;
					ClientPlayNetworking.send(new HospitalPayloads.ObjectiveHoldPayload("HELI", targetHeliPos, true));
				} else if (block instanceof SewerBarrierBlock) {
					activeHoldKind = "SEWER";
					activeHoldPos = pos;
					ClientPlayNetworking.send(new HospitalPayloads.ObjectiveHoldPayload("SEWER", pos, true));
				}
			} else if (role == PlayerRole.DOCTOR
					&& (block instanceof HelicopterBlock || block instanceof HelicopterPartBlock)
					&& isDoctorHeliEjectable()) {
				doctorEjectHolding = true;
				ClientPlayNetworking.send(new HospitalPayloads.HelicopterEjectHoldPayload(true));
			}
		} else if (!useDown) {
			releaseHolds();
		}

		// 4. Special item use (Slot 1 / index 0): Medkit RMB hold self-heal, Pebble RMB throw
		tickSpecialItemUse(mc, player, role, useDown, useJust);
	}

	private static void tickSpecialItemUse(Minecraft mc, LocalPlayer player, PlayerRole role, boolean useDown, boolean useJust) {
		if (role != PlayerRole.SURVIVOR || ClientGameState.getSelectedSlot() != 0 || ClientVaultController.isLocalVaulting()) {
			releaseSpecialUse();
			return;
		}
		var slots = ClientGameState.getInventorySlots();
		if (slots.isEmpty() || !slots.get(0).occupied()) {
			releaseSpecialUse();
			return;
		}
		HospitalPayloads.InventorySlotNetEntry special = slots.get(0);
		ObjectiveItemType type = ObjectiveItemType.fromId(special.itemTypeId());
		if (type == null || !type.isSpecial() || special.charges() <= 0) {
			releaseSpecialUse();
			return;
		}
		SurvivorHealthState selfHs = ClientHealthController.getInfo(player.getUUID()).state;
		if (selfHs != SurvivorHealthState.HEALTHY && selfHs != SurvivorHealthState.INJURED) {
			releaseSpecialUse();
			return;
		}
		HospitalPayloads.HelicopterStatePayload heli = ClientGameState.getHelicopterState();
		if (heli != null && heli.passengers().contains(player.getUUID())) {
			releaseSpecialUse();
			return;
		}
		if (isAimingAtInteractiveTarget(mc) || ClientChairController.isRescueActive() || !activeHoldKind.isEmpty()) {
			releaseSpecialUse();
			return;
		}

		if (type == ObjectiveItemType.MEDKIT) {
			if (selfHs == SurvivorHealthState.INJURED && useDown) {
				if (!specialUseHolding) {
					specialUseHolding = true;
					ClientPlayNetworking.send(new HospitalPayloads.SpecialItemUsePayload(true));
				}
			} else {
				releaseSpecialUse();
			}
		} else if (type == ObjectiveItemType.PEBBLE) {
			releaseSpecialUse();
			if (useJust) {
				ClientPlayNetworking.send(new HospitalPayloads.SpecialItemUsePayload(true));
			}
		}
	}

	private static boolean isAimingAtInteractiveTarget(Minecraft mc) {
		if (mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK && mc.level != null) {
			var state = mc.level.getBlockState(bhr.getBlockPos());
			var block = state.getBlock();
			if (block instanceof ElectricChairBlock
					|| block instanceof LockedDoorBlock
					|| block instanceof ElectricalPanelBlock
					|| block instanceof ElevatorReaderBlock
					|| block instanceof ElevatorButtonBlock
					|| block instanceof SewerBarrierBlock
					|| block instanceof VentHatchBlock
					|| block instanceof HelicopterBlock
					|| block instanceof HelicopterPartBlock
					|| (block instanceof SoloHatchBlock && state.getValue(SoloHatchBlock.OPEN))
					|| (block instanceof SoloEscapeWindowBlock && !state.getValue(SoloEscapeWindowBlock.BOARDED))) {
				return true;
			}
		} else if (mc.hitResult instanceof EntityHitResult ehr && ehr.getEntity() instanceof Player target) {
			if (ClientChairController.isOccupantAliveOnChair(target.getUUID())) {
				return true;
			}
			if (ClientHealthController.getInfo(target.getUUID()).state == SurvivorHealthState.INJURED) {
				return true;
			}
		}
		return false;
	}

	private static void releaseSpecialUse() {
		if (specialUseHolding) {
			specialUseHolding = false;
			if (Minecraft.getInstance().getConnection() != null) {
				ClientPlayNetworking.send(new HospitalPayloads.SpecialItemUsePayload(false));
			}
		}
	}

	public static boolean isDoctorHeliEjectable() {
		HospitalPayloads.HelicopterStatePayload h = ClientGameState.getHelicopterState();
		return h != null && "BOARDING".equals(h.phase()) && !h.passengers().isEmpty();
	}

	private static HospitalPayloads.GroundItemNetEntry raycastGroundItem(LocalPlayer player, double maxReach) {
		Vec3 eye = player.getEyePosition(1.0f);
		Vec3 look = player.getViewVector(1.0f);
		Vec3 end = eye.add(look.scale(maxReach));

		// Block-occlusion distance ceiling so items behind locked doors / walls cannot be hovered or picked up
		double blockLimitDistSq = maxReach * maxReach;
		var blockClip = player.level().clip(new net.minecraft.world.level.ClipContext(
				eye, end,
				net.minecraft.world.level.ClipContext.Block.COLLIDER,
				net.minecraft.world.level.ClipContext.Fluid.NONE,
				player
		));
		if (blockClip.getType() == HitResult.Type.BLOCK) {
			blockLimitDistSq = eye.distanceToSqr(blockClip.getLocation()) + 0.04;
		}

		HospitalPayloads.GroundItemNetEntry best = null;
		double bestDistSq = Math.min(maxReach * maxReach, blockLimitDistSq);
		for (HospitalPayloads.GroundItemNetEntry item : ClientGameState.getGroundItems()) {
			AABB box = new AABB(
					item.x() - 0.38, item.y() - 0.12, item.z() - 0.38,
					item.x() + 0.38, item.y() + 0.38, item.z() + 0.38
			);
			var hit = box.clip(eye, end);
			if (hit.isPresent()) {
				double d2 = eye.distanceToSqr(hit.get());
				if (d2 < bestDistSq) {
					bestDistSq = d2;
					best = item;
				}
			}
		}
		return best;
	}

	private static void releaseHolds() {
		boolean connected = Minecraft.getInstance().getConnection() != null;
		if (!activeHoldKind.isEmpty()) {
			String kind = activeHoldKind;
			BlockPos pos = activeHoldPos;
			activeHoldKind = "";
			activeHoldPos = BlockPos.ZERO;
			if (connected) {
				ClientPlayNetworking.send(new HospitalPayloads.ObjectiveHoldPayload(kind, pos, false));
			}
		}
		if (doctorEjectHolding) {
			doctorEjectHolding = false;
			if (connected) {
				ClientPlayNetworking.send(new HospitalPayloads.HelicopterEjectHoldPayload(false));
			}
		}
		releaseSpecialUse();
	}

	public static void resetOnDisconnect() {
		hoveredItem = null;
		prevPickupDown = false;
		prevStartDown = false;
		prevExitDown = false;
		prevUseDown = false;
		activeHoldKind = "";
		activeHoldPos = BlockPos.ZERO;
		doctorEjectHolding = false;
		specialUseHolding = false;
	}
}
