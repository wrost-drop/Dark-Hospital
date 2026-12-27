package com.hospital.client.combat;

import com.hospital.client.HospitalModClient;
import com.hospital.client.doctor.ClientDoctorAbilityController;
import com.hospital.client.pallet.ClientPalletController;
import com.hospital.client.window.ClientVaultController;
import com.hospital.combat.DoctorAttackState;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerRole;
import com.hospital.network.HospitalPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side controller for Doctor's Scalpel lunge attack, hit-lock immobilization,
 * miss recovery slowdown indicator, and Doctor sprint suppression.
 */
public final class ClientCombatController {
	private static DoctorAttackState attackState = DoctorAttackState.IDLE;
	private static int remainingTicks = 0;

	private ClientCombatController() {
	}

	public static DoctorAttackState getAttackState() {
		return attackState;
	}

	public static int getRemainingTicks() {
		return remainingTicks;
	}

	public static boolean isDoctorHitLocked() {
		return attackState == DoctorAttackState.HIT_LOCK && remainingTicks > 0;
	}

	public static void onAttackState(HospitalPayloads.DoctorAttackStatePayload payload) {
		try {
			attackState = DoctorAttackState.valueOf(payload.state());
		} catch (IllegalArgumentException e) {
			attackState = DoctorAttackState.IDLE;
		}
		remainingTicks = Math.max(0, payload.durationTicks());
	}

	public static boolean tryInterceptLeftClick(Minecraft mc) {
		if (mc == null || mc.player == null || mc.screen != null) {
			return false;
		}
		MatchState matchState = HospitalModClient.getMatchState();
		if (matchState != MatchState.ACTIVE) {
			return false;
		}
		LocalPlayer player = mc.player;
		PlayerRole role = HospitalModClient.getPlayerRole();
		if (player.isSpectator()
				|| role == PlayerRole.SPECTATOR
				|| ClientHealthController.getLocalHealthState() == com.hospital.core.SurvivorHealthState.DEAD) {
			return true;
		}
		if (role == PlayerRole.DOCTOR) {
			if (attackState == DoctorAttackState.IDLE
					&& !ClientDoctorAbilityController.isDoctorLocalAbilityBlocked()
					&& !ClientPalletController.isLocalPlayerLocked()
					&& !ClientVaultController.isLocalVaulting()) {
				ClientPlayNetworking.send(new HospitalPayloads.DoctorAttackRequestPayload());
			}
			return true;
		}
		return role == PlayerRole.SURVIVOR;
	}

	public static void tick(Minecraft mc) {
		if (remainingTicks > 0) {
			remainingTicks--;
			if (remainingTicks == 0) {
				attackState = DoctorAttackState.IDLE;
			}
		}
		LocalPlayer player = mc.player;
		if (player == null) {
			return;
		}
		// Doctor has NO sprint in ACTIVE matches
		if (HospitalModClient.getMatchState() == MatchState.ACTIVE
				&& HospitalModClient.getPlayerRole() == PlayerRole.DOCTOR) {
			mc.options.keySprint.setDown(false);
			player.setSprinting(false);
		}
		// Pin horizontal movement locally during HIT_LOCK
		if (isDoctorHitLocked()) {
			Vec3 v = player.getDeltaMovement();
			player.setDeltaMovement(0.0, Math.min(0.0, v.y), 0.0);
			player.input.forwardImpulse = 0.0f;
			player.input.leftImpulse = 0.0f;
		}
	}

	public static void resetOnDisconnect() {
		attackState = DoctorAttackState.IDLE;
		remainingTicks = 0;
	}
}
