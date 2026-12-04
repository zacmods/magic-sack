package com.magicsack;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.magicsack.network.SackActionPayload;
import com.magicsack.network.SackSyncPayload;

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
public class MagicSack implements ModInitializer {
	public static final String MOD_ID = "magicsack";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static final ResourceKey<Item> MAGIC_SACK_KEY = ResourceKey.create(Registries.ITEM, id("magic_sack"));
	public static final Item MAGIC_SACK = new MagicSackItem(new Item.Properties().stacksTo(1).setId(MAGIC_SACK_KEY));

	/** The data-driven enchantment defined in data/magicsack/enchantment/bottomless.json. */
	public static final ResourceKey<Enchantment> BOTTOMLESS = ResourceKey.create(Registries.ENCHANTMENT, id("bottomless"));

	/** Items in this tag may only go into the sack while empty (shulker boxes, bundles). */
	public static final TagKey<Item> NOT_STORABLE_WHEN_FILLED = TagKey.create(Registries.ITEM, id("not_storable_when_filled"));

	/** The sack screen. The extra data sent to the client is the inventory slot the sack is in. */
	public static final ExtendedMenuType<SackMenu, Integer> SACK_MENU =
			new ExtendedMenuType<>((containerId, inventory, sackSlot) -> new SackMenu(containerId, inventory, sackSlot), ByteBufCodecs.VAR_INT);

	/**
	 * Where stashes were kept before 1.0.0 was released: inside the player data. Stashes now live in
	 * {@link StashData}. This is only kept so an old stash can be read and moved over; see
	 * {@link StashData#stashOf}.
	 */
	public static final AttachmentType<SackStorage> LEGACY_STORAGE = AttachmentRegistry.create(
			id("storage"),
			builder -> builder
					.initializer(SackStorage::new)
					.persistent(SackStorage.CODEC)
					.copyOnDeath()
	);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		Registry.register(BuiltInRegistries.ITEM, MAGIC_SACK_KEY, MAGIC_SACK);
		Registry.register(BuiltInRegistries.MENU, id("sack"), SACK_MENU);

		// Server -> client: sack contents. Registered as "large" so huge stashes still sync.
		PayloadTypeRegistry.clientboundPlay().registerLarge(SackSyncPayload.TYPE, SackSyncPayload.CODEC, 16 * 1024 * 1024);
		// Client -> server: clicks in the sack panel.
		PayloadTypeRegistry.serverboundPlay().register(SackActionPayload.TYPE, SackActionPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(SackActionPayload.TYPE, (payload, context) -> {
			if (context.player().containerMenu instanceof SackMenu menu) {
				menu.handleAction(payload.action(), payload.entryId());
			}
		});

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> output.accept(MAGIC_SACK));

		LOGGER.info("Magic Sack loaded");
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

	/** Whether an item is allowed into the sack at all. */
	public static boolean canStore(ItemStack stack) {
		if (stack.isEmpty() || stack.is(MAGIC_SACK)) {
			return false;
		}
		// A shulker box or bundle with anything in it (or any other changes) stays out,
		// so storage can't be nested inside storage.
		if (stack.is(NOT_STORABLE_WHEN_FILLED) && !ItemStack.isSameItemSameComponents(stack, new ItemStack(stack.getItem()))) {
			return false;
		}
		return true;
	}
}
