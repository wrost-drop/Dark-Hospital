package com.hospital.combat;

import com.hospital.HospitalMod;
import com.hospital.config.HospitalConfig;
import com.hospital.core.MatchState;
import com.hospital.core.PlayerMatchData;
import com.hospital.core.PlayerRole;
import com.hospital.doctor.DoctorAbilityManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Authoritative movement speed modifiers:
 * - ACTIVE match baseline (-30% global scaling):
 *   - Survivor: 0.70x vanilla walk/sprint
 *   - Doctor: no sprint, constant 1.0465x vanilla walk (1.15x faster than 70% Survivor sprint)
 * - Temporary buffs/debuffs (applied cleanly in ACTIVE & LOBBY testing):
 *   - Doctor miss recovery: -80% slow
 *   - Doctor ability charge / cancel / post-fire slow: -15% (Discharge) / -30% (Scream)
 *   - Survivor post-hit boost: +50% speed for 3.0s
 *   - Survivor Discharge slow (when INJURED): -30% slow for 2.0s
 */
public final class MovementSpeedManager {
	private static final ResourceLocation DOCTOR_BASE_ID = HospitalMod.id("doctor_base_speed");
	private static final ResourceLocation DOCTOR_MISS_SLOW_ID = HospitalMod.id("doctor_miss_slow");
	private static final ResourceLocation DOCTOR_ABILITY_SLOW_ID = HospitalMod.id("doctor_ability_slow");
	private static final ResourceLocation SURVIVOR_BASE_ID = HospitalMod.id("survivor_base_speed");
	private static final ResourceLocation SURVIVOR_HIT_BOOST_ID = HospitalMod.id("survivor_hit_boost");
	private static final ResourceLocation SURVIVOR_DISCHARGE_SLOW_ID = HospitalMod.id("survivor_discharge_slow");

	private MovementSpeedManager() {
	}

	public static void tick(MinecraftServer server) {
		MatchState matchState = HospitalMod.getMatchManager().getState();
		HospitalConfig cfg = HospitalMod.getConfig();
		boolean active = matchState == MatchState.ACTIVE;

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			AttributeInstance speedAttr = player.getAttribute(Attributes.MOVEMENT_SPEED);
			if (speedAttr == null) {
				continue;
			}
			PlayerRole role = HospitalMod.getMatchManager().getRoleManager().getRole(player.getUUID());
			PlayerMatchData data = HospitalMod.getMatchManager().getRoleManager().getData(player.getUUID());

			if (role == PlayerRole.DOCTOR) {
				removeIfPresent(speedAttr, SURVIVOR_BASE_ID);
				removeIfPresent(speedAttr, SURVIVOR_HIT_BOOST_ID);
				removeIfPresent(speedAttr, SURVIVOR_DISCHARGE_SLOW_ID);

				if (active && player.isSprinting()) {
					player.setSprinting(false);
				}
				syncModifier(
						speedAttr,
						DOCTOR_BASE_ID,
						active,
						cfg.getDoctorWalkSpeedMultiplier() - 1.0,
						AttributeModifier.Operation.ADD_MULTIPLIED_BASE
				);
				syncModifier(
						speedAttr,
						DOCTOR_MISS_SLOW_ID,
						CombatManager.getAttackState(player.getUUID()) == DoctorAttackState.MISS_RECOVERY,
						-cfg.doctorMissSlowFraction,
						AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
				);
				double abilitySlow = DoctorAbilityManager.getMovementSlowFraction(player.getUUID());
				syncModifier(
						speedAttr,
						DOCTOR_ABILITY_SLOW_ID,
						abilitySlow > 0.0,
						-abilitySlow,
						AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
				);
			} else if (role == PlayerRole.SURVIVOR) {
				removeIfPresent(speedAttr, DOCTOR_BASE_ID);
				removeIfPresent(speedAttr, DOCTOR_MISS_SLOW_ID);
				removeIfPresent(speedAttr, DOCTOR_ABILITY_SLOW_ID);

				syncModifier(
						speedAttr,
						SURVIVOR_BASE_ID,
						active,
						cfg.survivorWalkSpeedMultiplier - 1.0,
						AttributeModifier.Operation.ADD_MULTIPLIED_BASE
				);
				syncModifier(
						speedAttr,
						SURVIVOR_HIT_BOOST_ID,
						data.getPostHitBoostTicks() > 0,
						Math.max(0.0, cfg.survivorHitBoostMultiplier - 1.0),
						AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
				);
				syncModifier(
						speedAttr,
						SURVIVOR_DISCHARGE_SLOW_ID,
						data.getDischargeSlowTicks() > 0,
						-cfg.dischargeInjuredSlowFraction,
						AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
				);
			} else {
				clearAll(player);
			}
		}
	}

	private static void syncModifier(
			AttributeInstance attr,
			ResourceLocation id,
			boolean enabled,
			double amount,
			AttributeModifier.Operation op
	) {
		AttributeModifier existing = attr.getModifier(id);
		if (!enabled) {
			if (existing != null) {
				attr.removeModifier(id);
			}
			return;
		}
		if (existing == null || Math.abs(existing.amount() - amount) > 1e-9 || existing.operation() != op) {
			attr.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
		}
	}

	private static void removeIfPresent(AttributeInstance attr, ResourceLocation id) {
		if (attr.getModifier(id) != null) {
			attr.removeModifier(id);
		}
	}

	public static void clearAll(ServerPlayer player) {
		if (player == null) {
			return;
		}
		AttributeInstance speedAttr = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speedAttr == null) {
			return;
		}
		removeIfPresent(speedAttr, DOCTOR_BASE_ID);
		removeIfPresent(speedAttr, DOCTOR_MISS_SLOW_ID);
		removeIfPresent(speedAttr, DOCTOR_ABILITY_SLOW_ID);
		removeIfPresent(speedAttr, SURVIVOR_BASE_ID);
		removeIfPresent(speedAttr, SURVIVOR_HIT_BOOST_ID);
		removeIfPresent(speedAttr, SURVIVOR_DISCHARGE_SLOW_ID);
	}

	public static void resetAll(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			clearAll(player);
		}
	}
}
