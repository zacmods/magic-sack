package com.zacmods.magicsack.client;

import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.WritableRegistry;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import com.zacmods.magicsack.MagicSack;
import com.zacmods.magicsack.SackMenu;
import com.zacmods.magicsack.network.SackSyncPayload;

public class MagicSackClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		MenuScreens.register((WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN, MagicSack.SACK_MENU, SackScreen::new);

		ClientPlayNetworking.registerGlobalReceiver(SackSyncPayload.TYPE, (payload, context) -> {
			if (context.player() != null && context.player().containerMenu instanceof SackMenu menu) {
				menu.applySync(payload);
			}
		});
	}
}
