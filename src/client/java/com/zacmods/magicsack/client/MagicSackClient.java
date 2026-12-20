package com.zacmods.magicsack.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;

import com.zacmods.magicsack.MagicSack;
import com.zacmods.magicsack.SackMenu;
import com.zacmods.magicsack.network.SackSyncPayload;

/** Client-only setup. Never loaded on a dedicated server. */
@Mod(value = MagicSack.MOD_ID, dist = Dist.CLIENT)
public class MagicSackClient {
	public MagicSackClient(IEventBus modBus) {
		// Since 26.4, menu screens live in a registry.
		DependentDeferredRegister.MenuScreen screens = DependentDeferredRegister.createMenuScreens(MagicSack.MOD_ID);
		screens.registerScreen(MagicSack.SACK_MENU, SackScreen::new);
		screens.register(modBus);
		modBus.addListener(MagicSackClient::registerPayloadHandlers);
	}

	private static void registerPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
		event.register(SackSyncPayload.TYPE, (payload, context) -> {
			if (context.player().containerMenu instanceof SackMenu menu) {
				menu.applySync(payload);
			}
		});
	}
}
