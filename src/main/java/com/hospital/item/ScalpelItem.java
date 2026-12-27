package com.hospital.item;

import net.minecraft.world.item.Item;

/**
 * Placeholder surgical scalpel used by the Doctor for the 2-block lunge attack (LMB).
 * Vanilla melee damage is intercepted during matches in favor of CombatManager.
 */
public class ScalpelItem extends Item {
	public ScalpelItem(Properties properties) {
		super(properties);
	}
}
