package com.hospital.block;

import com.hospital.HospitalMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {
	public static final BlockEntityType<WindowBlockEntity> WINDOW_BLOCK_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			HospitalMod.id("vault_window"),
			BlockEntityType.Builder.of(WindowBlockEntity::new, ModBlocks.VAULT_WINDOW).build(null)
	);

	public static final BlockEntityType<PalletBlockEntity> PALLET_BLOCK_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			HospitalMod.id("pallet"),
			BlockEntityType.Builder.of(PalletBlockEntity::new, ModBlocks.PALLET).build(null)
	);

	public static final BlockEntityType<ElectricChairBlockEntity> ELECTRIC_CHAIR_BLOCK_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			HospitalMod.id("electric_chair"),
			BlockEntityType.Builder.of(ElectricChairBlockEntity::new, ModBlocks.ELECTRIC_CHAIR).build(null)
	);

	public static final BlockEntityType<ExitAuraMarkerBlockEntity> EXIT_AURA_MARKER_BLOCK_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			HospitalMod.id("exit_aura_marker"),
			BlockEntityType.Builder.of(ExitAuraMarkerBlockEntity::new, ModBlocks.EXIT_AURA_MARKER).build(null)
	);

	public static final BlockEntityType<LockedDoorBlockEntity> LOCKED_DOOR_BLOCK_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			HospitalMod.id("locked_door"),
			BlockEntityType.Builder.of(LockedDoorBlockEntity::new, ModBlocks.LOCKED_DOOR).build(null)
	);

	public static final BlockEntityType<VentHatchBlockEntity> VENT_HATCH_BLOCK_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			HospitalMod.id("vent_hatch"),
			BlockEntityType.Builder.of(VentHatchBlockEntity::new, ModBlocks.VENT_HATCH).build(null)
	);

	public static final BlockEntityType<HelicopterBlockEntity> HELICOPTER_BLOCK_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			HospitalMod.id("helicopter"),
			BlockEntityType.Builder.of(HelicopterBlockEntity::new, ModBlocks.HELICOPTER).build(null)
	);

	public static final BlockEntityType<LobbyPlayButtonBlockEntity> LOBBY_PLAY_BUTTON_BLOCK_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			HospitalMod.id("lobby_play_button"),
			BlockEntityType.Builder.of(LobbyPlayButtonBlockEntity::new, ModBlocks.LOBBY_PLAY_BUTTON).build(null)
	);

	public static final BlockEntityType<LobbySelectorBlockEntity> LOBBY_SELECTOR_BLOCK_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			HospitalMod.id("lobby_selector"),
			BlockEntityType.Builder.of(LobbySelectorBlockEntity::new,
					ModBlocks.LOBBY_KILLER_SELECTOR, ModBlocks.LOBBY_SURVIVOR_COUNT).build(null)
	);

	public static final BlockEntityType<LobbyConfigButtonBlockEntity> LOBBY_CONFIG_BUTTON_BLOCK_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			HospitalMod.id("lobby_config_button"),
			BlockEntityType.Builder.of(LobbyConfigButtonBlockEntity::new, ModBlocks.LOBBY_CONFIG_BUTTON).build(null)
	);

	private ModBlockEntities() {
	}

	public static void register() {
		HospitalMod.LOGGER.debug("Registered Hospital block entities.");
	}
}
