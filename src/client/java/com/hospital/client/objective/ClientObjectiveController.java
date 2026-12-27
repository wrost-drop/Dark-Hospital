package com.hospital.client.objective;

import com.hospital.block.HelicopterBlock;
import com.hospital.block.HelicopterPartBlock;
import com.hospital.block.SewerBarrierBlock;
import com.hospital.client.HospitalModClient;
import com.hospital.client.state.ClientGameState;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import com.hospital.core.SurvivorHealthState;
import com.hospital.client.combat.ClientHealthController;
import com.hospital.network.HospitalPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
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
		if (slotIndex < 0 || slotIndex >= 3) {
			return;
		}
		if (HospitalModClient.getMatchState() != MatchState.ACTIVE || HospitalModClient.getPlayerRole() != PlayerRole.SURVIVOR) {
			return;
		}
		if (ClientGameState.getSelectedSlot() != slotIndex) {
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
			var block = mc.level.getBlockState(pos).getBlock();
			if (role == PlayerRole.SURVIVOR) {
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
	}

	public static boolean isDoctorHeliEjectable() {
		HospitalPayloads.HelicopterStatePayload h = ClientGameState.getHelicopterState();
		return h != null && "BOARDING".equals(h.phase()) && !h.passengers().isEmpty();
	}

	private static HospitalPayloads.GroundItemNetEntry raycastGroundItem(LocalPlayer player, double maxReach) {
		Vec3 eye = player.getEyePosition(1.0f);
		Vec3 look = player.getViewVector(1.0f);
		Vec3 end = eye.add(look.scale(maxReach));

		HospitalPayloads.GroundItemNetEntry best = null;
		double bestDistSq = maxReach * maxReach;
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
		if (!activeHoldKind.isEmpty()) {
			ClientPlayNetworking.send(new HospitalPayloads.ObjectiveHoldPayload(activeHoldKind, activeHoldPos, false));
			activeHoldKind = "";
			activeHoldPos = BlockPos.ZERO;
		}
		if (doctorEjectHolding) {
			doctorEjectHolding = false;
			ClientPlayNetworking.send(new HospitalPayloads.HelicopterEjectHoldPayload(false));
		}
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
	}
}
