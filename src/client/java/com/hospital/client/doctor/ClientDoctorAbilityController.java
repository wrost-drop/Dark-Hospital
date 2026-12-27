package com.hospital.client.doctor;

import com.hospital.client.HospitalModClient;
import com.hospital.client.state.ClientGameState;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import com.hospital.doctor.DoctorAbilityManager;
import com.hospital.item.AdminLinkerItem;
import com.hospital.network.HospitalPayloads;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;

/**
 * Client input controller for Doctor's role-bound abilities:
 * - Discharge: RMB hold (1.0s), respects Lobby BlockItem/AdminLinker & door/button taps.
 * - Wailing Scream: bound Sneak/Crouch key hold (3.0s, auto-fires at 3.0s).
 *   Because wailingScreamKey defaults to UNKNOWN, polls mc.options.keyShift directly
 *   via InputConstants (KeyboardInputMixin already suppresses vanilla Doctor crouching in ACTIVE).
 */
public final class ClientDoctorAbilityController {
	private static boolean dischargeHolding = false;
	private static boolean screamHolding = false;
	private static boolean prevUseDown = false;

	private ClientDoctorAbilityController() {
	}

	public static boolean isDoctorLocalAbilityBlocked() {
		return HospitalModClient.getMatchState() == MatchState.ACTIVE
				&& HospitalModClient.getPlayerRole() == PlayerRole.DOCTOR
				&& ClientGameState.getDoctorAbility().state().isActionBlocked();
	}

	public static void tick(Minecraft mc) {
		ClientGameState.tickLocalTimers();
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null) {
			releaseAllIfHeld();
			return;
		}
		if (HospitalModClient.getMatchState() != MatchState.ACTIVE
				|| HospitalModClient.getPlayerRole() != PlayerRole.DOCTOR) {
			releaseAllIfHeld();
			prevUseDown = false;
			return;
		}

		boolean inGui = mc.screen != null;
		boolean useDown = !inGui && mc.options.keyUse.isDown();
		boolean useJustPressed = useDown && !prevUseDown;
		prevUseDown = useDown;

		// ---- Discharge (RMB hold) ----
		if (useJustPressed && !dischargeHolding && canStartDischargeFromClick(mc, player)) {
			dischargeHolding = true;
			ClientPlayNetworking.send(new HospitalPayloads.DoctorAbilityInputPayload(
					DoctorAbilityManager.ABILITY_DISCHARGE, true
			));
		} else if (!useDown && dischargeHolding) {
			dischargeHolding = false;
			ClientPlayNetworking.send(new HospitalPayloads.DoctorAbilityInputPayload(
					DoctorAbilityManager.ABILITY_DISCHARGE, false
			));
		}

		// ---- Wailing Scream (Left Ctrl / custom key hold) ----
		boolean screamDown = !inGui && isScreamKeyHeld(mc);
		if (screamDown && !screamHolding) {
			screamHolding = true;
			ClientPlayNetworking.send(new HospitalPayloads.DoctorAbilityInputPayload(
					DoctorAbilityManager.ABILITY_WAILING_SCREAM, true
			));
		} else if (!screamDown && screamHolding) {
			screamHolding = false;
			ClientPlayNetworking.send(new HospitalPayloads.DoctorAbilityInputPayload(
					DoctorAbilityManager.ABILITY_WAILING_SCREAM, false
			));
		}
	}

	private static boolean canStartDischargeFromClick(Minecraft mc, LocalPlayer player) {
		// Map-builder safety in LOBBY: do not hijack block placing or Admin Linker
		if (HospitalModClient.getMatchState() != MatchState.ACTIVE) {
			ItemStack main = player.getMainHandItem();
			if (main.getItem() instanceof BlockItem || main.getItem() instanceof AdminLinkerItem) {
				return false;
			}
		}
		// Allow short RMB taps on doors / trapdoors / buttons / levers / Phase 5 interactables
		if (mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK && mc.level != null) {
			Block block = mc.level.getBlockState(bhr.getBlockPos()).getBlock();
			if (block instanceof DoorBlock || block instanceof TrapDoorBlock
					|| block instanceof ButtonBlock || block instanceof LeverBlock
					|| block instanceof com.hospital.block.LockedDoorBlock
					|| block instanceof com.hospital.block.ElevatorButtonBlock
					|| block instanceof com.hospital.block.ElevatorReaderBlock
					|| block instanceof com.hospital.block.ElectricalPanelBlock
					|| block instanceof com.hospital.block.VentHatchBlock
					|| ((block instanceof com.hospital.block.HelicopterBlock
							|| block instanceof com.hospital.block.HelicopterPartBlock)
							&& com.hospital.client.objective.ClientObjectiveController.isDoctorHeliEjectable())) {
				return false;
			}
		}
		return ClientGameState.getDoctorAbility().dischargeCdTicks() <= 0
				&& !ClientGameState.getDoctorAbility().state().isActionBlocked();
	}

	public static String getScreamKeyDisplayName(Minecraft mc) {
		if (!HospitalModClient.wailingScreamKey.isUnbound()) {
			return HospitalModClient.wailingScreamKey.getTranslatedKeyMessage().getString();
		}
		return mc.options.keyShift.getTranslatedKeyMessage().getString();
	}

	private static boolean isScreamKeyHeld(Minecraft mc) {
		long window = mc.getWindow().getWindow();
		InputConstants.Key bound;
		if (!HospitalModClient.wailingScreamKey.isUnbound()) {
			bound = KeyBindingHelper.getBoundKeyOf(HospitalModClient.wailingScreamKey);
		} else {
			// Default fallback: poll the player's bound Sneak/Crouch key (Shift by default)
			// Vanilla sneaking is already suppressed for Doctor in ACTIVE by KeyboardInputMixin.
			bound = KeyBindingHelper.getBoundKeyOf(mc.options.keyShift);
		}
		if (bound == null || bound.getValue() == InputConstants.UNKNOWN.getValue()) {
			return false;
		}
		if (bound.getType() == InputConstants.Type.MOUSE) {
			return GLFW.glfwGetMouseButton(window, bound.getValue()) == GLFW.GLFW_PRESS;
		}
		return InputConstants.isKeyDown(window, bound.getValue());
	}

	private static void releaseAllIfHeld() {
		boolean connected = Minecraft.getInstance().getConnection() != null;
		if (dischargeHolding) {
			dischargeHolding = false;
			if (connected) {
				ClientPlayNetworking.send(new HospitalPayloads.DoctorAbilityInputPayload(
						DoctorAbilityManager.ABILITY_DISCHARGE, false
				));
			}
		}
		if (screamHolding) {
			screamHolding = false;
			if (connected) {
				ClientPlayNetworking.send(new HospitalPayloads.DoctorAbilityInputPayload(
						DoctorAbilityManager.ABILITY_WAILING_SCREAM, false
				));
			}
		}
	}

	public static void resetOnDisconnect() {
		dischargeHolding = false;
		screamHolding = false;
		prevUseDown = false;
	}
}
