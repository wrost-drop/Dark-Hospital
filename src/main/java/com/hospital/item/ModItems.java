package com.hospital.item;

import com.hospital.HospitalMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

public final class ModItems {
	public static final Item ADMIN_LINKER = registerItem("admin_linker", new AdminLinkerItem(new Item.Properties()));
	public static final Item SCALPEL = registerItem("scalpel", new ScalpelItem(new Item.Properties().stacksTo(1)));

	// Phase 5 Objective Items (used for flat ground rendering, HUD icons & creative preview)
	public static final Item KEY_BASEMENT = registerItem("key_basement", new Item(new Item.Properties().stacksTo(1)));
	public static final Item KEY_ROOF = registerItem("key_roof", new Item(new Item.Properties().stacksTo(1)));
	public static final Item KEY_ROOM = registerItem("key_room", new Item(new Item.Properties().stacksTo(1)));
	public static final Item KEYCARD_ELEVATOR_WEST = registerItem("keycard_elevator_west", new Item(new Item.Properties().stacksTo(1)));
	public static final Item KEYCARD_ELEVATOR_EAST = registerItem("keycard_elevator_east", new Item(new Item.Properties().stacksTo(1)));
	public static final Item FUSE = registerItem("fuse", new Item(new Item.Properties().stacksTo(1)));
	public static final Item CIRCUIT_BOARD = registerItem("circuit_board", new Item(new Item.Properties().stacksTo(1)));
	public static final Item ROTOR_BLADE = registerItem("rotor_blade", new Item(new Item.Properties().stacksTo(1)));
	public static final Item WINDSHIELD = registerItem("windshield", new Item(new Item.Properties().stacksTo(1)));
	public static final Item DIESEL_FUEL = registerItem("diesel_fuel", new Item(new Item.Properties().stacksTo(1)));
	public static final Item CROWBAR = registerItem("crowbar", new Item(new Item.Properties().stacksTo(1)));
	public static final Item WIRE_CUTTERS = registerItem("wire_cutters", new Item(new Item.Properties().stacksTo(1)));
	public static final Item SCREWDRIVER = registerItem("screwdriver", new Item(new Item.Properties().stacksTo(1)));
	// Special items (Slot 1)
	public static final Item MEDKIT = registerItem("medkit", new Item(new Item.Properties().stacksTo(1)));
	public static final Item PEBBLE = registerItem("pebble", new Item(new Item.Properties().stacksTo(1)));

	private ModItems() {
	}

	private static Item registerItem(String name, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, HospitalMod.id(name), item);
	}

	public static void register() {
		HospitalMod.LOGGER.debug("Registered Hospital items.");
	}
}
