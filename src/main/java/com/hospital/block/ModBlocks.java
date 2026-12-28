package com.hospital.block;

import com.hospital.HospitalMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class ModBlocks {
	public static final Block VAULT_WINDOW = register("vault_window",
			new WindowBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_YELLOW)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.STONE)
					.noOcclusion()));

	public static final Block PALLET = register("pallet",
			new PalletBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.WOOD)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.WOOD)
					.noOcclusion()));

	public static final Block ELECTRIC_CHAIR = register("electric_chair",
			new ElectricChairBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_BROWN)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion()));

	public static final Block EXIT_AURA_MARKER = register("exit_aura_marker",
			new ExitAuraMarkerBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_RED)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noCollission()
					.noOcclusion()));

	// Photo-matched hospital wall & floor blocks (100% static baked chunk meshes)
	public static final Block HOSPITAL_WALL_TILE = register("hospital_wall_tile",
			new Block(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_LIGHT_GRAY)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.STONE)));

	public static final Block HOSPITAL_WALL_PLASTER = register("hospital_wall_plaster",
			new Block(BlockBehaviour.Properties.of()
					.mapColor(MapColor.TERRACOTTA_WHITE)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.STONE)));

	public static final Block HOSPITAL_WALL_PLASTER_MOLD = register("hospital_wall_plaster_mold",
			new Block(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_BROWN)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.STONE)));

	public static final Block HOSPITAL_WALL_WAINSCOT = register("hospital_wall_wainscot",
			new Block(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_GRAY)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.STONE)));

	public static final Block HOSPITAL_FLOOR_TILE = register("hospital_floor_tile",
			new Block(BlockBehaviour.Properties.of()
					.mapColor(MapColor.STONE)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.STONE)));

	// Directional 3D Blockbench decor props (zero BlockEntities, zero ticks)
	public static final Block HOSPITAL_CEILING_LAMP = register("hospital_ceiling_lamp",
			new HospitalDecorPropBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_CYAN)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.GLASS)
					.noOcclusion()
					.lightLevel(state -> 11),
					Block.box(2, 13.4, 1, 14, 16, 15)));

	// Wave 6 — Multi-source static emissive lights (0 BlockEntities)
	public static final Block HOSPITAL_CEILING_LAMP_WARM = register("hospital_ceiling_lamp_warm",
			new HospitalDecorPropBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_ORANGE)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.GLASS)
					.noOcclusion()
					.lightLevel(state -> 12),
					Block.box(2, 13.4, 1, 14, 16, 15)));

	public static final Block ROOF_WARNING_BEACON = register("roof_warning_beacon",
			new HospitalDecorPropBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_RED)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion()
					.lightLevel(state -> 11),
					Block.box(4.5, 0, 4.5, 11.5, 11, 11.5)));

	public static final Block OR_SURGICAL_LAMP = register("or_surgical_lamp",
			new HospitalDecorPropBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_LIGHT_BLUE)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noCollission()
					.noOcclusion()
					.lightLevel(state -> 15),
					Block.box(1, 6, 1, 15, 16, 15)));

	public static final Block HELIPAD_FLOODLIGHT = register("helipad_floodlight",
			new HospitalDecorPropBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.METAL)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion()
					.lightLevel(state -> 15),
					Block.box(2, 0, 2, 14, 14, 14)));

	public static final Block HOSPITAL_VENT_DUCT = register("hospital_vent_duct",
			new HospitalDecorPropBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.METAL)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion(),
					Block.box(0, 9, 0, 16, 15, 9.5)));

	public static final Block HOSPITAL_CEILING_PIPE = register("hospital_ceiling_pipe",
			new HospitalDecorPropBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_BROWN)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion(),
					Block.box(0, 11.5, 5, 16, 16, 12)));

	public static final Block HOSPITAL_CEILING_GRATE = register("hospital_ceiling_grate",
			new HospitalDecorPropBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_GRAY)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion(),
					Block.box(0, 14.2, 0, 16, 16, 16)));

	// Phase 5 Escape Gameplay blocks
	public static final Block LOCKED_DOOR = register("locked_door",
			new LockedDoorBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.METAL)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion()));

	public static final Block ELECTRICAL_PANEL = register("electrical_panel",
			new ElectricalPanelBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_GRAY)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion()));

	public static final Block ELEVATOR_READER = register("elevator_reader",
			new ElevatorReaderBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_BLUE)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion()));

	public static final Block ELEVATOR_BUTTON = register("elevator_button",
			new ElevatorButtonBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_LIGHT_GRAY)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion()));

	public static final Block ELEVATOR_DOOR = register("elevator_door",
			new ElevatorDoorBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.METAL)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion()));

	public static final Block GARAGE_GATE = register("garage_gate",
			new GarageGateBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_GRAY)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion()));

	public static final Block HELICOPTER = register("helicopter",
			new HelicopterBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_GREEN)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion()
					.isSuffocating((s, l, p) -> false)
					.isViewBlocking((s, l, p) -> false)));

	public static final Block HELICOPTER_PART = register("helicopter_part",
			new HelicopterPartBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_GREEN)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion()
					.isSuffocating((s, l, p) -> false)
					.isViewBlocking((s, l, p) -> false)));

	public static final Block SEWER_BARRIER = register("sewer_barrier",
			new SewerBarrierBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_BROWN)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.WOOD)
					.noOcclusion()
					.isSuffocating((s, l, p) -> false)
					.isViewBlocking((s, l, p) -> false)));

	public static final Block SOLO_HATCH = register("solo_hatch",
			new SoloHatchBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.METAL)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion()
					.isSuffocating((s, l, p) -> false)
					.isViewBlocking((s, l, p) -> false)));

	public static final Block SOLO_ESCAPE_WINDOW = register("solo_escape_window",
			new SoloEscapeWindowBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_BROWN)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.WOOD)
					.noOcclusion()
					.isSuffocating((s, l, p) -> false)
					.isViewBlocking((s, l, p) -> false)));

	public static final Block VENT_HATCH = register("vent_hatch",
			new VentHatchBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.METAL)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion()));

	public static final Block ITEM_SPAWN_MARKER = register("item_spawn_marker",
			new ItemSpawnMarkerBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_YELLOW)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.STONE)
					.noCollission()
					.noOcclusion()));

	public static final Block RUSTY_LADDER = register("rusty_ladder",
			new net.minecraft.world.level.block.LadderBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.METAL)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion()));

	// Wave 4a — 12 Static Hospital Furniture Props (zero BlockEntity, zero ticks)
	public static final Block HOSPITAL_BED = registerDecor("hospital_bed",
			MapColor.COLOR_LIGHT_GRAY, SoundType.METAL, false, Block.box(1, 0, 0, 15, 16, 16));
	public static final Block HOSPITAL_GURNEY = registerDecor("hospital_gurney",
			MapColor.METAL, SoundType.METAL, false, Block.box(2, 0, 0, 14, 15, 16));
	public static final Block HOSPITAL_DESK = registerDecor("hospital_desk",
			MapColor.WOOD, SoundType.WOOD, false, Block.box(0, 0, 1, 16, 14, 15));
	public static final Block HOSPITAL_CABINET = registerDecor("hospital_cabinet",
			MapColor.COLOR_LIGHT_GRAY, SoundType.METAL, false, Block.box(1, 0, 2, 15, 16, 15));
	public static final Block METAL_SHELF = registerDecor("metal_shelf",
			MapColor.METAL, SoundType.METAL, false, Block.box(0, 0, 2, 16, 16, 14));
	public static final Block OPERATING_TABLE = registerDecor("operating_table",
			MapColor.METAL, SoundType.METAL, false, Block.box(2, 0, 1, 14, 15, 16));
	public static final Block LAB_BENCH = registerDecor("lab_bench",
			MapColor.COLOR_LIGHT_GRAY, SoundType.STONE, false, Block.box(0, 0, 1, 16, 16, 15));
	public static final Block KITCHEN_COUNTER = registerDecor("kitchen_counter",
			MapColor.METAL, SoundType.METAL, false, Block.box(0, 0, 0, 16, 16, 16));
	public static final Block HOSPITAL_CHAIR = registerDecor("hospital_chair",
			MapColor.COLOR_GRAY, SoundType.METAL, false, Block.box(3, 0, 3, 13, 16, 13));
	public static final Block LOCKER_UNIT = registerDecor("locker_unit",
			MapColor.COLOR_GRAY, SoundType.METAL, false, Block.box(1, 0, 2, 15, 16, 15));
	public static final Block CREMATORIUM_FURNACE = registerDecor("crematorium_furnace",
			MapColor.COLOR_BLACK, SoundType.METAL, false, Block.box(0, 0, 0, 16, 16, 16));
	public static final Block ELECTRICAL_GENERATOR = registerDecor("electrical_generator",
			MapColor.COLOR_YELLOW, SoundType.METAL, false, Block.box(0, 0, 2, 16, 16, 16));

	// Wave 6 — Silent Hill Corridor & Reception Furniture Props (0 BlockEntities)
	public static final Block HOSPITAL_BENCH = registerDecor("hospital_bench",
			MapColor.COLOR_GRAY, SoundType.METAL, false, Block.box(0, 0, 2, 16, 15, 14));
	public static final Block RECEPTION_DESK = registerDecor("reception_desk",
			MapColor.COLOR_LIGHT_BLUE, SoundType.WOOD, false, Block.box(0, 0, 1, 16, 16, 15.5));
	public static final Block CHAIR_PILE = register("chair_pile",
			new HospitalDecorPropBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_GRAY)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion(),
					Block.box(0.5, 0, 0.5, 15.5, 16, 15.5),
					Block.box(0.5, 0, 0.5, 15.5, 24, 15.5)));

	// Wave 5 §7.1 — 5 Standalone Silent Hill (_sh) Variant Blocks
	public static final Block HOSPITAL_WALL_TILE_SH = registerStaticCube("hospital_wall_tile_sh", MapColor.COLOR_GRAY);
	public static final Block HOSPITAL_WALL_WAINSCOT_SH = registerStaticCube("hospital_wall_wainscot_sh", MapColor.COLOR_BROWN);
	public static final Block HOSPITAL_WALL_PLASTER_SH = registerStaticCube("hospital_wall_plaster_sh", MapColor.TERRACOTTA_GRAY);
	public static final Block HOSPITAL_WALL_PLASTER_MOLD_SH = registerStaticCube("hospital_wall_plaster_mold_sh", MapColor.COLOR_BROWN);
	public static final Block HOSPITAL_FLOOR_TILE_SH = registerStaticCube("hospital_floor_tile_sh", MapColor.DEEPSLATE);

	// Wave 5 §7.2 — 15 Zone Walls, Floors & Ceilings (static zero-tick)
	public static final Block HOSPITAL_WALL_PAINT_TEAL = registerStaticCube("hospital_wall_paint_teal", MapColor.COLOR_CYAN);
	public static final Block HOSPITAL_WALL_PAINT_TEAL_HEAVY = registerStaticCube("hospital_wall_paint_teal_heavy", MapColor.COLOR_CYAN);
	public static final Block HOSPITAL_FLOOR_LINOLEUM_GREEN = registerStaticCube("hospital_floor_linoleum_green", MapColor.COLOR_GREEN);
	public static final Block HOSPITAL_FLOOR_LINOLEUM_ASH = registerStaticCube("hospital_floor_linoleum_ash", MapColor.COLOR_LIGHT_GRAY);
	public static final Block BASEMENT_CONCRETE = registerStaticCube("basement_concrete", MapColor.STONE);
	public static final Block BASEMENT_CONCRETE_MOLD = registerStaticCube("basement_concrete_mold", MapColor.COLOR_BROWN);
	public static final Block BASEMENT_BRICK_RED = registerStaticCube("basement_brick_red", MapColor.COLOR_RED);
	public static final Block BASEMENT_BRICK_GRAY = registerStaticCube("basement_brick_gray", MapColor.COLOR_GRAY);
	public static final Block CEILING_ARMSTRONG = registerStaticCube("ceiling_armstrong", MapColor.TERRACOTTA_WHITE);
	public static final Block CEILING_ARMSTRONG_BROKEN = registerStaticCube("ceiling_armstrong_broken", MapColor.COLOR_GRAY);
	public static final Block ROOF_ASPHALT = registerStaticCube("roof_asphalt", MapColor.COLOR_BLACK);
	public static final Block ROOF_ASPHALT_LINE = registerStaticCube("roof_asphalt_line", MapColor.COLOR_YELLOW);
	public static final Block ROOF_HELIPAD_H = registerStaticCube("roof_helipad_h", MapColor.COLOR_YELLOW);
	public static final Block FLOOR_HAZARD_STRIPE = registerStaticCube("floor_hazard_stripe", MapColor.COLOR_YELLOW);
	public static final Block HOSPITAL_WALL_TILE_BLOOD = registerStaticCube("hospital_wall_tile_blood", MapColor.COLOR_RED);

	// Wave 5 §7.3 — 6 Wall Signs (noCollission + noOcclusion; SIGN_EXIT backlit emissive lightLevel 9)
	public static final Block SIGN_EXIT = register("sign_exit",
			new HospitalDecorPropBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_GREEN)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noCollission()
					.noOcclusion()
					.lightLevel(state -> 9),
					Block.box(1.0, 4.0, 14.3, 15.0, 12.0, 16.0)));
	public static final Block SIGN_OR = registerDecor("sign_or",
			MapColor.COLOR_LIGHT_GRAY, SoundType.METAL, true, Block.box(0, 0, 15.4, 16, 16, 16.0));
	public static final Block SIGN_MORGUE = registerDecor("sign_morgue",
			MapColor.COLOR_GRAY, SoundType.METAL, true, Block.box(0, 0, 15.4, 16, 16, 16.0));
	public static final Block SIGN_B1 = registerDecor("sign_b1",
			MapColor.COLOR_YELLOW, SoundType.METAL, true, Block.box(0, 0, 15.4, 16, 16, 16.0));
	public static final Block SIGN_ROOF = registerDecor("sign_roof",
			MapColor.COLOR_LIGHT_BLUE, SoundType.METAL, true, Block.box(0, 0, 15.4, 16, 16, 16.0));
	public static final Block POSTER_NOTICE = registerDecor("poster_notice",
			MapColor.TERRACOTTA_WHITE, SoundType.METAL, true, Block.box(0, 0, 15.4, 16, 16, 16.0));

	// Wave 5 §7.3 — 4 Floor Decals (noCollission + noOcclusion)
	public static final Block DECAL_BLOOD_SPLATTER = registerDecor("decal_blood_splatter",
			MapColor.COLOR_RED, SoundType.STONE, true, Block.box(0, 0.05, 0, 16, 0.35, 16));
	public static final Block DECAL_BLOOD_DRAG = registerDecor("decal_blood_drag",
			MapColor.COLOR_RED, SoundType.STONE, true, Block.box(0, 0.05, 0, 16, 0.35, 16));
	public static final Block DECAL_WATER_PUDDLE = registerDecor("decal_water_puddle",
			MapColor.WATER, SoundType.STONE, true, Block.box(0, 0.05, 0, 16, 0.35, 16));
	public static final Block DECAL_FLOOR_CRACKS = registerDecor("decal_floor_cracks",
			MapColor.STONE, SoundType.STONE, true, Block.box(0, 0.05, 0, 16, 0.35, 16));

	// Wave 5 §7.3 — 2 Wall Decals (noCollission + noOcclusion)
	public static final Block DECAL_BLOOD_HANDPRINT = registerDecor("decal_blood_handprint",
			MapColor.COLOR_RED, SoundType.STONE, true, Block.box(0, 0, 15.65, 16, 16, 15.95));
	public static final Block DECAL_WALL_MOLD = registerDecor("decal_wall_mold",
			MapColor.COLOR_BROWN, SoundType.STONE, true, Block.box(0, 0, 15.65, 16, 16, 15.95));

	// Wave 5 §7.3 — 7 Windows, Bars & Fences (noOcclusion, solid collision)
	public static final Block WINDOW_WARD_CRACKED = registerDecor("window_ward_cracked",
			MapColor.NONE, SoundType.GLASS, false, Block.box(0, 0, 7.0, 16, 16, 9.0));
	public static final Block WINDOW_WARD_SHATTERED = registerDecor("window_ward_shattered",
			MapColor.NONE, SoundType.GLASS, false, Block.box(0, 0, 7.0, 16, 16, 9.0));
	public static final Block PARTITION_FROSTED_GLASS = registerDecor("partition_frosted_glass",
			MapColor.COLOR_LIGHT_GRAY, SoundType.GLASS, false, Block.box(0, 0, 7.0, 16, 16, 9.0));
	public static final Block WINDOW_ASYLUM_BARS_VERT = registerDecor("window_asylum_bars_vert",
			MapColor.METAL, SoundType.METAL, false, Block.box(0, 0, 7.0, 16, 16, 9.0));
	public static final Block WINDOW_ASYLUM_BARS_GRID = registerDecor("window_asylum_bars_grid",
			MapColor.METAL, SoundType.METAL, false, Block.box(0, 0, 7.0, 16, 16, 9.0));
	public static final Block FENCE_CHAINLINK = registerDecor("fence_chainlink",
			MapColor.METAL, SoundType.METAL, false, Block.box(0, 0, 7.0, 16, 16, 9.0));
	public static final Block FENCE_CHAINLINK_TORN = registerDecor("fence_chainlink_torn",
			MapColor.METAL, SoundType.METAL, false, Block.box(0, 0, 7.0, 16, 16, 9.0));

	// Phase 6 — Lobby World UI & Spawn Marker Blocks
	public static final Block LOBBY_PLAY_BUTTON = register("lobby_play_button",
			new LobbyPlayButtonBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_GREEN)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion()));

	public static final Block LOBBY_KILLER_SELECTOR = register("lobby_killer_selector",
			new LobbySelectorBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.NONE)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.STONE)
					.noCollission()
					.noOcclusion(),
					LobbySelectorBlock.Mode.KILLER));

	public static final Block LOBBY_SURVIVOR_COUNT = register("lobby_survivor_count",
			new LobbySelectorBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.NONE)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.STONE)
					.noCollission()
					.noOcclusion(),
					LobbySelectorBlock.Mode.SURVIVOR_COUNT));

	public static final Block LOBBY_CONFIG_BUTTON = register("lobby_config_button",
			new LobbyConfigButtonBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_GRAY)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.METAL)
					.noOcclusion()));

	public static final Block LOBBY_SPAWN_MARKER = register("lobby_spawn_marker",
			new PlayerSpawnMarkerBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_LIGHT_BLUE)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.STONE)
					.noCollission()
					.noOcclusion(),
					PlayerSpawnMarkerBlock.MarkerKind.LOBBY));

	public static final Block GAME_SPAWN_MARKER = register("game_spawn_marker",
			new PlayerSpawnMarkerBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_ORANGE)
					.strength(-1.0f, 3600000.0f)
					.sound(SoundType.STONE)
					.noCollission()
					.noOcclusion(),
					PlayerSpawnMarkerBlock.MarkerKind.GAME));

	private ModBlocks() {
	}

	private static Block registerStaticCube(String name, MapColor color) {
		return register(name, new Block(BlockBehaviour.Properties.of()
				.mapColor(color)
				.strength(-1.0f, 3600000.0f)
				.sound(SoundType.STONE)));
	}

	private static Block registerDecor(
			String name,
			MapColor color,
			SoundType sound,
			boolean noCollision,
			net.minecraft.world.phys.shapes.VoxelShape northShape
	) {
		BlockBehaviour.Properties props = BlockBehaviour.Properties.of()
				.mapColor(color)
				.strength(-1.0f, 3600000.0f)
				.sound(sound)
				.noOcclusion();
		if (noCollision) {
			props = props.noCollission();
		}
		return register(name, new HospitalDecorPropBlock(props, northShape));
	}

	private static Block register(String name, Block block) {
		Block registered = Registry.register(BuiltInRegistries.BLOCK, HospitalMod.id(name), block);
		Registry.register(BuiltInRegistries.ITEM, HospitalMod.id(name), new BlockItem(registered, new Item.Properties()));
		return registered;
	}

	public static void register() {
		HospitalMod.LOGGER.debug("Registered Hospital blocks.");
	}
}
