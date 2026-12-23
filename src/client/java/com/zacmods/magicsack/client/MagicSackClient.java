package com.zacmods.magicsack.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;

import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import com.zacmods.magicsack.MagicSack;
import com.zacmods.magicsack.SackMenu;
import com.zacmods.magicsack.network.SackSyncPayload;

/** Client-only setup. Never loaded on a dedicated server. */
public final class MagicSackClient {
	private MagicSackClient() {
	}

	public static void init(BusGroup modBus) {
		FMLClientSetupEvent.getBus(modBus).addListener(event -> event.enqueueWork(
				() -> MenuScreens.register(MagicSack.SACK_MENU.get(), SackScreen::new)));
	}

	/** Sack contents arrived from the server. */
	public static void onSync(SackSyncPayload payload) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player != null && minecraft.player.containerMenu instanceof SackMenu menu) {
			menu.applySync(payload);
		}
	}
}
