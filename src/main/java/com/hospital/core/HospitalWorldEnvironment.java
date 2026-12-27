package com.hospital.core;

import com.hospital.HospitalMod;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;

import java.util.ArrayList;
import java.util.List;

/**
 * Enforces the default horror hospital atmosphere across all server levels:
 * - Always midnight (18000)
 * - Always clear weather (no rain/thunder)
 * - Zero vanilla mob spawning (and optional purge of existing Mob entities)
 */
public final class HospitalWorldEnvironment {
	private static final long MIDNIGHT_TIME = 18000L;

	private HospitalWorldEnvironment() {
	}

	public static void enforce(MinecraftServer server, boolean purgeMobs) {
		if (server == null || !HospitalMod.getConfig().enforceHospitalAtmosphere) {
			return;
		}
		GameRules rules = server.getGameRules();
		disableRuleIfEnabled(rules, GameRules.RULE_DAYLIGHT, server);
		disableRuleIfEnabled(rules, GameRules.RULE_WEATHER_CYCLE, server);
		disableRuleIfEnabled(rules, GameRules.RULE_DOMOBSPAWNING, server);
		disableRuleIfEnabled(rules, GameRules.RULE_DOINSOMNIA, server);
		disableRuleIfEnabled(rules, GameRules.RULE_DO_PATROL_SPAWNING, server);
		disableRuleIfEnabled(rules, GameRules.RULE_DO_TRADER_SPAWNING, server);
		disableRuleIfEnabled(rules, GameRules.RULE_DO_WARDEN_SPAWNING, server);
		disableRuleIfEnabled(rules, GameRules.RULE_MOBGRIEFING, server);

		for (ServerLevel level : server.getAllLevels()) {
			if (level.getDayTime() != MIDNIGHT_TIME) {
				level.setDayTime(MIDNIGHT_TIME);
			}
			if (level.isRaining() || level.isThundering()) {
				level.setWeatherParameters(1000000, 0, false, false);
			}
			if (purgeMobs) {
				List<Mob> toDiscard = new ArrayList<>();
				for (Entity e : level.getAllEntities()) {
					if (e instanceof Mob mob) {
						toDiscard.add(mob);
					}
				}
				for (Mob mob : toDiscard) {
					mob.discard();
				}
			}
		}
	}

	private static void disableRuleIfEnabled(
			GameRules rules,
			GameRules.Key<GameRules.BooleanValue> key,
			MinecraftServer server
	) {
		GameRules.BooleanValue rule = rules.getRule(key);
		if (rule.get()) {
			rule.set(false, server);
		}
	}
}
