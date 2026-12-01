package com.magicsack.client;

import net.minecraft.client.gui.screens.MenuScreens;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import com.magicsack.MagicSack;
import com.magicsack.SackMenu;
import com.magicsack.network.SackSyncPayload;

public class MagicSackClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		MenuScreens.register(MagicSack.SACK_MENU, SackScreen::new);

		ClientPlayNetworking.registerGlobalReceiver(SackSyncPayload.TYPE, (payload, context) -> {
			if (context.player() != null && context.player().containerMenu instanceof SackMenu menu) {
				menu.applySync(payload);
			}
		});
	}
}
