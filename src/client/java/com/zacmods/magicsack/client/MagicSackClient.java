package com.zacmods.magicsack.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

import com.zacmods.magicsack.MagicSack;
import com.zacmods.magicsack.SackMenu;
import com.zacmods.magicsack.network.SackSyncPayload;

/** Client-only setup. Never loaded on a dedicated server. */
@Mod(value = MagicSack.MOD_ID, dist = Dist.CLIENT)
public class MagicSackClient {
	public MagicSackClient(IEventBus modBus) {
		modBus.addListener(MagicSackClient::registerScreens);
		modBus.addListener(MagicSackClient::registerPayloadHandlers);
	}

	private static void registerScreens(RegisterMenuScreensEvent event) {
		event.register(MagicSack.SACK_MENU.get(), SackScreen::new);
	}

	private static void registerPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
		event.register(SackSyncPayload.TYPE, (payload, context) -> {
			if (context.player().containerMenu instanceof SackMenu menu) {
				menu.applySync(payload);
			}
		});
	}
}
