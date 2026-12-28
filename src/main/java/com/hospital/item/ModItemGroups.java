package com.hospital.item;

import com.hospital.HospitalMod;
import com.hospital.block.ModBlocks;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public final class ModItemGroups {
	public static final CreativeModeTab HOSPITAL_TAB = Registry.register(
			BuiltInRegistries.CREATIVE_MODE_TAB,
			HospitalMod.id("hospital_tab"),
			FabricItemGroup.builder()
					.title(Component.translatable("itemGroup.hospital.hospital_tab"))
					.icon(() -> new ItemStack(ModItems.ADMIN_LINKER))
					.displayItems((parameters, output) -> {
						output.accept(ModItems.ADMIN_LINKER);
						output.accept(ModItems.SCALPEL);
						output.accept(ModBlocks.VAULT_WINDOW);
						output.accept(ModBlocks.PALLET);
						output.accept(ModBlocks.ELECTRIC_CHAIR);
						output.accept(ModBlocks.EXIT_AURA_MARKER);
						output.accept(ModBlocks.HOSPITAL_WALL_TILE);
						output.accept(ModBlocks.HOSPITAL_WALL_PLASTER);
						output.accept(ModBlocks.HOSPITAL_WALL_PLASTER_MOLD);
						output.accept(ModBlocks.HOSPITAL_WALL_WAINSCOT);
						output.accept(ModBlocks.HOSPITAL_FLOOR_TILE);
						output.accept(ModBlocks.HOSPITAL_CEILING_LAMP);
						output.accept(ModBlocks.HOSPITAL_CEILING_LAMP_WARM);
						output.accept(ModBlocks.ROOF_WARNING_BEACON);
						output.accept(ModBlocks.OR_SURGICAL_LAMP);
						output.accept(ModBlocks.HELIPAD_FLOODLIGHT);
						output.accept(ModBlocks.HOSPITAL_VENT_DUCT);
						output.accept(ModBlocks.HOSPITAL_CEILING_PIPE);
						output.accept(ModBlocks.HOSPITAL_CEILING_GRATE);
						output.accept(ModBlocks.LOCKED_DOOR);
						output.accept(ModBlocks.ELECTRICAL_PANEL);
						output.accept(ModBlocks.ELEVATOR_READER);
						output.accept(ModBlocks.ELEVATOR_BUTTON);
						output.accept(ModBlocks.ELEVATOR_DOOR);
						output.accept(ModBlocks.GARAGE_GATE);
						output.accept(ModBlocks.HELICOPTER);
						output.accept(ModBlocks.SEWER_BARRIER);
						output.accept(ModBlocks.SOLO_HATCH);
						output.accept(ModBlocks.SOLO_ESCAPE_WINDOW);
						output.accept(ModBlocks.VENT_HATCH);
						output.accept(ModBlocks.ITEM_SPAWN_MARKER);
						output.accept(ModBlocks.LOBBY_PLAY_BUTTON);
						output.accept(ModBlocks.LOBBY_KILLER_SELECTOR);
						output.accept(ModBlocks.LOBBY_SURVIVOR_COUNT);
						output.accept(ModBlocks.LOBBY_CONFIG_BUTTON);
						output.accept(ModBlocks.LOBBY_SPAWN_MARKER);
						output.accept(ModBlocks.GAME_SPAWN_MARKER);
						output.accept(ModBlocks.RUSTY_LADDER);
						output.accept(ModBlocks.HOSPITAL_BED);
						output.accept(ModBlocks.HOSPITAL_GURNEY);
						output.accept(ModBlocks.HOSPITAL_DESK);
						output.accept(ModBlocks.HOSPITAL_CABINET);
						output.accept(ModBlocks.METAL_SHELF);
						output.accept(ModBlocks.OPERATING_TABLE);
						output.accept(ModBlocks.LAB_BENCH);
						output.accept(ModBlocks.KITCHEN_COUNTER);
						output.accept(ModBlocks.HOSPITAL_CHAIR);
						output.accept(ModBlocks.LOCKER_UNIT);
						output.accept(ModBlocks.CREMATORIUM_FURNACE);
						output.accept(ModBlocks.ELECTRICAL_GENERATOR);
						output.accept(ModBlocks.HOSPITAL_BENCH);
						output.accept(ModBlocks.RECEPTION_DESK);
						output.accept(ModBlocks.CHAIR_PILE);
						output.accept(ModBlocks.HOSPITAL_WALL_TILE_SH);
						output.accept(ModBlocks.HOSPITAL_WALL_WAINSCOT_SH);
						output.accept(ModBlocks.HOSPITAL_WALL_PLASTER_SH);
						output.accept(ModBlocks.HOSPITAL_WALL_PLASTER_MOLD_SH);
						output.accept(ModBlocks.HOSPITAL_FLOOR_TILE_SH);
						output.accept(ModBlocks.HOSPITAL_WALL_PAINT_TEAL);
						output.accept(ModBlocks.HOSPITAL_WALL_PAINT_TEAL_HEAVY);
						output.accept(ModBlocks.HOSPITAL_FLOOR_LINOLEUM_GREEN);
						output.accept(ModBlocks.HOSPITAL_FLOOR_LINOLEUM_ASH);
						output.accept(ModBlocks.BASEMENT_CONCRETE);
						output.accept(ModBlocks.BASEMENT_CONCRETE_MOLD);
						output.accept(ModBlocks.BASEMENT_BRICK_RED);
						output.accept(ModBlocks.BASEMENT_BRICK_GRAY);
						output.accept(ModBlocks.CEILING_ARMSTRONG);
						output.accept(ModBlocks.CEILING_ARMSTRONG_BROKEN);
						output.accept(ModBlocks.ROOF_ASPHALT);
						output.accept(ModBlocks.ROOF_ASPHALT_LINE);
						output.accept(ModBlocks.ROOF_HELIPAD_H);
						output.accept(ModBlocks.FLOOR_HAZARD_STRIPE);
						output.accept(ModBlocks.HOSPITAL_WALL_TILE_BLOOD);
						output.accept(ModBlocks.SIGN_EXIT);
						output.accept(ModBlocks.SIGN_OR);
						output.accept(ModBlocks.SIGN_MORGUE);
						output.accept(ModBlocks.SIGN_B1);
						output.accept(ModBlocks.SIGN_ROOF);
						output.accept(ModBlocks.POSTER_NOTICE);
						output.accept(ModBlocks.DECAL_BLOOD_SPLATTER);
						output.accept(ModBlocks.DECAL_BLOOD_DRAG);
						output.accept(ModBlocks.DECAL_WATER_PUDDLE);
						output.accept(ModBlocks.DECAL_FLOOR_CRACKS);
						output.accept(ModBlocks.DECAL_BLOOD_HANDPRINT);
						output.accept(ModBlocks.DECAL_WALL_MOLD);
						output.accept(ModBlocks.WINDOW_WARD_CRACKED);
						output.accept(ModBlocks.WINDOW_WARD_SHATTERED);
						output.accept(ModBlocks.WINDOW_ASYLUM_BARS_VERT);
						output.accept(ModBlocks.WINDOW_ASYLUM_BARS_GRID);
						output.accept(ModBlocks.PARTITION_FROSTED_GLASS);
						output.accept(ModBlocks.FENCE_CHAINLINK);
						output.accept(ModBlocks.FENCE_CHAINLINK_TORN);
						output.accept(ModItems.KEY_BASEMENT);
						output.accept(ModItems.KEY_ROOF);
						output.accept(ModItems.KEY_ROOM);
						output.accept(ModItems.KEYCARD_ELEVATOR_WEST);
						output.accept(ModItems.KEYCARD_ELEVATOR_EAST);
						output.accept(ModItems.FUSE);
						output.accept(ModItems.CIRCUIT_BOARD);
						output.accept(ModItems.ROTOR_BLADE);
						output.accept(ModItems.WINDSHIELD);
						output.accept(ModItems.DIESEL_FUEL);
						output.accept(ModItems.CROWBAR);
						output.accept(ModItems.WIRE_CUTTERS);
						output.accept(ModItems.SCREWDRIVER);
						output.accept(ModItems.MEDKIT);
						output.accept(ModItems.PEBBLE);
					})
					.build()
	);

	private ModItemGroups() {
	}

	public static void register() {
		HospitalMod.LOGGER.debug("Registered Hospital creative tab.");
	}
}
