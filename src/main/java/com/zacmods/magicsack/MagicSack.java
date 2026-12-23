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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import com.zacmods.magicsack.client.MagicSackClient;
import com.zacmods.magicsack.network.SackNetwork;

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

	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
	private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, MOD_ID);

	public static final RegistryObject<MagicSackItem> MAGIC_SACK = ITEMS.register("magic_sack",
			() -> new MagicSackItem(new Item.Properties().stacksTo(1).setId(ITEMS.key("magic_sack"))));

	/** The data-driven enchantment defined in data/magicsack/enchantment/bottomless.json. */
	public static final ResourceKey<Enchantment> BOTTOMLESS = ResourceKey.create(Registries.ENCHANTMENT, id("bottomless"));

	/** The sack screen. The extra data sent to the client is the inventory slot the sack is in. */
	public static final RegistryObject<MenuType<SackMenu>> SACK_MENU = MENUS.register("sack",
			() -> IForgeMenuType.create((containerId, inventory, data) -> new SackMenu(containerId, inventory, data == null ? 0 : data.readVarInt())));

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	public MagicSack(FMLJavaModLoadingContext context) {
		BusGroup modBus = context.getModBusGroup();
		ITEMS.register(modBus);
		MENUS.register(modBus);
		SackNetwork.init();
		BuildCreativeModeTabContentsEvent.BUS.addListener(MagicSack::addToCreativeTab);

		// Client-only setup. The client classes are never loaded on a dedicated server.
		if (FMLEnvironment.dist == Dist.CLIENT) {
			MagicSackClient.init(modBus);
		}

		LOGGER.info("Magic Sack loaded");
	}

	private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
			event.accept(MAGIC_SACK);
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
