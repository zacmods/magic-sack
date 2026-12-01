package com.magicsack;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;

/** Right-click to open your personal sack. */
public class MagicSackItem extends Item {
	public MagicSackItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			final ItemStack stack = player.getItemInHand(hand);
			final int sackSlot = hand == InteractionHand.MAIN_HAND
					? player.getInventory().getSelectedSlot()
					: Inventory.SLOT_OFFHAND;

			serverPlayer.openMenu(new ExtendedMenuProvider<Integer>() {
				@Override
				public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player menuPlayer) {
					return new SackMenu(containerId, inventory, sackSlot, menuPlayer.getAttachedOrCreate(MagicSack.STORAGE));
				}

				@Override
				public Component getDisplayName() {
					return stack.getHoverName();
				}

				@Override
				public Integer getScreenOpeningData(ServerPlayer target) {
					return sackSlot;
				}
			});
		}

		return InteractionResult.SUCCESS;
	}
}
