package com.zacmods.magicsack;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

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

			serverPlayer.openMenu(new MenuProvider() {
				@Override
				public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player menuPlayer) {
					return new SackMenu(containerId, inventory, sackSlot, StashData.stashOf(serverPlayer));
				}

				@Override
				public Component getDisplayName() {
					return stack.getHoverName();
				}

				/** Tells the client which inventory slot the sack is in. */
				@Override
				public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
					buffer.writeVarInt(sackSlot);
				}
			});
		}

		return InteractionResult.SUCCESS;
	}
}
