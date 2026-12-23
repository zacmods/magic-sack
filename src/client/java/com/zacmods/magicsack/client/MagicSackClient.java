package com.zacmods.magicsack.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;

import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;

import com.zacmods.magicsack.MagicSack;
import com.zacmods.magicsack.SackMenu;
import com.zacmods.magicsack.network.SackSyncPayload;

/** Client-only setup. Never loaded on a dedicated server. */
public final class MagicSackClient {
	// Since 26.4, menu screens live in a registry, under the same name as their menu.
	private static final DeferredRegister<MenuScreens.ScreenConstructor<?, ?>> SCREENS =
			DeferredRegister.create(ClientRegistries.MENU_SCREEN, MagicSack.MOD_ID);

	static {
		SCREENS.register("sack", () -> (MenuScreens.ScreenConstructor<SackMenu, SackScreen>) SackScreen::new);
	}

	private MagicSackClient() {
	}

	public static void init(BusGroup modBus) {
		SCREENS.register(modBus);
	}

	/** Sack contents arrived from the server. */
	public static void onSync(SackSyncPayload payload) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player != null && minecraft.player.containerMenu instanceof SackMenu menu) {
			menu.applySync(payload);
		}
	}
}
