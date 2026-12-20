package com.zacmods.magicsack;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import com.zacmods.magicsack.network.SackActionPayload;
import com.zacmods.magicsack.network.SackSyncPayload;

/**
 * Magic Sack: a bundle linked to a personal, per-player storage.
 *
 * <ul>
 *   <li>Craft a bundle with an Eye of Ender to get a Magic Sack (holds 27 stacks' worth).</li>
 *   <li>Apply the rare "Bottomless" enchantment with an anvil to remove the limit.</li>
 *   <li>The stored items belong to the player (like an ender chest), not to the sack item.</li>
 *   <li>Stashes are saved in their own world file ({@link StashData}), so they survive the mod being removed.</li>
 * </ul>
 */
@Mod(MagicSack.MOD_ID)
public class MagicSack {
	public static final String MOD_ID = "magicsack";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
	private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MOD_ID);

	public static final DeferredItem<MagicSackItem> MAGIC_SACK =
			ITEMS.registerItem("magic_sack", MagicSackItem::new, properties -> properties.stacksTo(1));

	/** The data-driven enchantment defined in data/magicsack/enchantment/bottomless.json. */
	public static final ResourceKey<Enchantment> BOTTOMLESS = ResourceKey.create(Registries.ENCHANTMENT, id("bottomless"));

	/** The sack screen. The extra data sent to the client is the inventory slot the sack is in. */
	public static final DeferredHolder<MenuType<?>, MenuType<SackMenu>> SACK_MENU = MENUS.register("sack",
			() -> IMenuTypeExtension.create((containerId, inventory, data) -> new SackMenu(containerId, inventory, data.readVarInt())));

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	public MagicSack(IEventBus modBus) {
		ITEMS.register(modBus);
		MENUS.register(modBus);
		modBus.addListener(MagicSack::registerPayloads);
		modBus.addListener(MagicSack::addToCreativeTab);

		LOGGER.info("Magic Sack loaded");
	}

	private static void registerPayloads(RegisterPayloadHandlersEvent event) {
		PayloadRegistrar registrar = event.registrar("1");
		// Server -> client: sack contents. Handled in MagicSackClient. NeoForge splits oversized packets itself.
		registrar.playToClient(SackSyncPayload.TYPE, SackSyncPayload.CODEC);
		// Client -> server: clicks in the sack panel. Runs on the server's main thread.
		registrar.playToServer(SackActionPayload.TYPE, SackActionPayload.CODEC, (payload, context) -> {
			if (context.player().containerMenu instanceof SackMenu menu) {
				menu.handleAction(payload.action(), payload.entryId());
			}
		});
	}

	private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
			event.accept(MAGIC_SACK.get());
		}
	}

	/** True if this sack has the Bottomless enchantment. */
	public static boolean isBottomless(ItemStack stack) {
		ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		for (Holder<Enchantment> enchantment : enchantments.keySet()) {
			if (enchantment.is(BOTTOMLESS)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Whether an item is allowed into the sack at all. Filled shulker boxes and bundles are fine:
	 * they weigh what's inside them (see {@link SackStorage#unitWeight}), so they can't be used to
	 * squeeze more into a sack than its limit.
	 */
	public static boolean canStore(ItemStack stack) {
		return !stack.isEmpty() && !stack.is(MAGIC_SACK.get());
	}
}
