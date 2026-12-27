package com.hospital.item;

import com.hospital.HospitalMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

public class AdminLinkerItem extends Item {
	private static final String SOURCE_POS_KEY = "HospitalLinkSource";

	public AdminLinkerItem(Properties properties) {
		super(properties.stacksTo(1));
	}

	public static Optional<BlockPos> getStoredSource(ItemStack stack) {
		CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
		if (customData == null) {
			return Optional.empty();
		}
		CompoundTag tag = customData.copyTag();
		if (!tag.contains(SOURCE_POS_KEY)) {
			return Optional.empty();
		}
		CompoundTag posTag = tag.getCompound(SOURCE_POS_KEY);
		return Optional.of(new BlockPos(posTag.getInt("x"), posTag.getInt("y"), posTag.getInt("z")));
	}

	public static void setStoredSource(ItemStack stack, BlockPos pos) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
			CompoundTag posTag = new CompoundTag();
			posTag.putInt("x", pos.getX());
			posTag.putInt("y", pos.getY());
			posTag.putInt("z", pos.getZ());
			tag.put(SOURCE_POS_KEY, posTag);
		});
	}

	public static void clearStoredSource(ItemStack stack) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(SOURCE_POS_KEY));
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		Player player = context.getPlayer();
		ItemStack stack = context.getItemInHand();
		BlockPos clickedPos = context.getClickedPos();

		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}

		if (serverPlayer.isShiftKeyDown()) {
			clearStoredSource(stack);
			serverPlayer.sendSystemMessage(Component.translatable("item.hospital.admin_linker.cleared"));
			return InteractionResult.CONSUME;
		}

		Optional<BlockPos> stored = getStoredSource(stack);
		if (stored.isEmpty()) {
			setStoredSource(stack, clickedPos);
			serverPlayer.sendSystemMessage(Component.translatable(
					"item.hospital.admin_linker.selected",
					clickedPos.getX(), clickedPos.getY(), clickedPos.getZ()
			));
		} else {
			BlockPos sourcePos = stored.get();
			clearStoredSource(stack);
			if (level.getBlockEntity(sourcePos) instanceof com.hospital.block.VentHatchBlockEntity ventBe) {
				String vid = "vent_" + sourcePos.getX() + "_" + sourcePos.getY() + "_" + sourcePos.getZ();
				ventBe.setExit(vid, clickedPos.above(), serverPlayer.getYRot());
				serverPlayer.sendSystemMessage(Component.literal(
						"[Hospital] Linked vent " + sourcePos.toShortString() + " -> " + clickedPos.above().toShortString()));
			}
			HospitalMod.LOGGER.info("Admin {} linked {} -> {}", serverPlayer.getScoreboardName(), sourcePos, clickedPos);
			serverPlayer.sendSystemMessage(Component.translatable(
					"item.hospital.admin_linker.linked",
					sourcePos.getX(), sourcePos.getY(), sourcePos.getZ(),
					clickedPos.getX(), clickedPos.getY(), clickedPos.getZ()
			));
		}
		return InteractionResult.CONSUME;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
		ItemStack stack = player.getItemInHand(usedHand);
		if (!level.isClientSide() && player.isShiftKeyDown()) {
			clearStoredSource(stack);
			player.sendSystemMessage(Component.translatable("item.hospital.admin_linker.cleared"));
			return InteractionResultHolder.consume(stack);
		}
		return InteractionResultHolder.pass(stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.hospital.admin_linker.tooltip_1"));
		tooltip.add(Component.translatable("item.hospital.admin_linker.tooltip_2"));
		getStoredSource(stack).ifPresent(pos ->
				tooltip.add(Component.translatable("item.hospital.admin_linker.tooltip_selected",
						pos.getX(), pos.getY(), pos.getZ())));
	}
}
