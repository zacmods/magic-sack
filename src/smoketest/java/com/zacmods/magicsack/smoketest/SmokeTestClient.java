package com.zacmods.magicsack.smoketest;

import java.util.function.BooleanSupplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;

import com.zacmods.magicsack.MagicSack;
import com.zacmods.magicsack.SackMenu;
import com.zacmods.magicsack.SackStorage;
import com.zacmods.magicsack.client.SackScreen;
import com.zacmods.magicsack.network.SackActionPayload;
import com.zacmods.magicsack.network.SackNetwork;

/**
 * Development only: joins a world, opens a Magic Sack and uses it, checking each step, then quits.
 * The "Boot test" workflow looks for SMOKE-TEST PASSED in the log. It starts the game a second time with
 * SACK_TEST_SESSION=second, which only checks that the stash from the first session was saved.
 */
final class SmokeTestClient {
	private static final Logger LOGGER = LoggerFactory.getLogger(SmokeTest.MOD_ID);
	private static final int STEP_TIMEOUT = 1200;

	private static final boolean SECOND_SESSION = "second".equals(System.getenv("SACK_TEST_SESSION"));

	private static int step = SECOND_SESSION ? 10 : 0;
	private static int ticks = 0;
	private static int framesDrawn = 0;
	private static boolean finished = false;
	/** Forge's "back up this world?" prompt, once it opens. */
	private static Object backupPrompt = null;

	private SmokeTestClient() {
	}

	static void init() {
		ScreenEvent.Render.Post.BUS.addListener(SmokeTestClient::onRender);
		ScreenEvent.Opening.BUS.addListener(SmokeTestClient::onScreen);
		TickEvent.ClientTickEvent.Post.BUS.addListener(SmokeTestClient::onTick);
	}

	static void onRender(ScreenEvent.Render.Post event) {
		if (event.getScreen() instanceof SackScreen) {
			framesDrawn++;
		}
	}

	static void onScreen(ScreenEvent.Opening event) {
		LOGGER.info("SMOKE-TEST screen: {}", event.getNewScreen() == null ? "none" : event.getNewScreen().getClass().getSimpleName());
		if (event.getNewScreen() != null && event.getNewScreen().getClass().getSimpleName().equals("BackupConfirmScreen")) {
			backupPrompt = event.getNewScreen();
		}
	}

	static void onTick(TickEvent.ClientTickEvent.Post event) {
		Minecraft mc = Minecraft.getInstance();
		if (!finished && backupPrompt != null) {
			Object prompt = backupPrompt;
			backupPrompt = null;
			answerBackupPrompt(mc, prompt);
			return;
		}
		if (finished || mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) {
			return;
		}
		ticks++;
		if (ticks > STEP_TIMEOUT) {
			LOGGER.error("SMOKE-TEST FAILED at step {}: {}", step, describe(mc));
			finished = true;
			mc.stop();
			return;
		}

		switch (step) {
			case 0 -> {
				if (ticks == 100) {
					onServer(mc, player -> {
						Inventory inventory = player.getInventory();
						inventory.clearContent();
						inventory.setItem(0, new ItemStack(MagicSack.MAGIC_SACK.get()));
						inventory.setItem(9, new ItemStack(Items.COBBLESTONE, 64));
						inventory.setItem(10, new ItemStack(Items.DIAMOND, 10));
						inventory.setItem(11, new ItemStack(Items.ENDER_PEARL, 2));
					});
				}
				next(() -> ticks > 100 && count(mc, Items.COBBLESTONE) == 64 && mc.player.getInventory().getItem(0).is(MagicSack.MAGIC_SACK.get()), "joined the world and got a sack");
			}
			case 1 -> openThen(mc, () -> framesDrawn > 5, "opened the sack and drew its screen");
			case 2 -> {
				if (ticks == 1) {
					send(SackMenu.ACTION_DEPOSIT_INVENTORY, -1);
				}
				// 64 + 10, and 2 ender pearls at 4 each.
				next(() -> menu(mc) != null && menu(mc).clientEntries.size() == 3 && menu(mc).clientUsed == 82
						&& menu(mc).clientCapacity == SackStorage.BASE_CAPACITY && count(mc, Items.COBBLESTONE) == 0, "put the inventory in the sack");
			}
			case 3 -> {
				if (ticks == 1) {
					menu(mc).clientEntries.values().stream().filter(e -> e.stack.is(Items.DIAMOND)).findFirst()
							.ifPresent(e -> send(SackMenu.ACTION_TAKE_TO_INVENTORY, e.id));
				}
				next(() -> menu(mc) != null && menu(mc).clientEntries.size() == 2 && count(mc, Items.DIAMOND) == 10, "took the diamonds back out");
			}
			case 4 -> {
				if (ticks == 1) {
					onServer(mc, player -> player.getInventory().getItem(0).enchant(
							player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(MagicSack.BOTTOMLESS), 1));
				}
				next(() -> menu(mc) != null && menu(mc).clientCapacity == SackStorage.UNLIMITED, "Bottomless removed the limit");
			}
			case 5 -> {
				if (ticks == 1) {
					mc.player.closeContainer();
				}
				next(() -> ticks > 20 && menu(mc) == null, "closed the sack");
			}
			case 6 -> openThen(mc, () -> menu(mc).clientEntries.size() == 2 && menu(mc).clientUsed == 72, "reopened it and everything was still there");
			case 10 -> openThen(mc, () -> ticks > 100 && menu(mc).clientEntries.size() == 2 && menu(mc).clientUsed == 72
					&& menu(mc).clientCapacity == SackStorage.UNLIMITED && count(mc, Items.DIAMOND) == 10, "the stash survived restarting the game");
			default -> {
				LOGGER.info("SMOKE-TEST PASSED");
				finished = true;
				mc.stop();
			}
		}
	}

	/**
	 * Mods that add data (like the Bottomless enchantment) make Minecraft call a world "experimental". Forge then asks,
	 * once per world, whether to back it up before loading it. Answer the way a player would: load it without a backup.
	 */
	private static void answerBackupPrompt(Minecraft mc, Object prompt) {
		LOGGER.info("SMOKE-TEST answering the experimental-world prompt: load without a backup");
		try {
			for (Class<?> type = prompt.getClass(); type != null; type = type.getSuperclass()) {
				for (java.lang.reflect.Field field : type.getDeclaredFields()) {
					if (field.getType().isInterface() && field.getType().getSimpleName().equals("Listener")) {
						field.setAccessible(true);
						Object listener = field.get(prompt);
						java.lang.reflect.Method proceed = field.getType().getMethod("proceed", boolean.class, boolean.class);
						proceed.invoke(listener, false, false);
						return;
					}
				}
			}
			throw new IllegalStateException("no Listener field");
		} catch (ReflectiveOperationException | RuntimeException e) {
			LOGGER.error("SMOKE-TEST FAILED: couldn't answer the backup prompt", e);
			finished = true;
			mc.stop();
		}
	}

	private static void openThen(Minecraft mc, BooleanSupplier done, String what) {
		// Retried, because the server ignores clicks until the player has finished loading in.
		if (menu(mc) == null && ticks % 40 == 1) {
			mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
		}
		next(() -> menu(mc) != null && done.getAsBoolean(), what);
	}

	private static void next(BooleanSupplier done, String what) {
		if (done.getAsBoolean()) {
			LOGGER.info("SMOKE-TEST ok: {}", what);
			step++;
			ticks = 0;
		}
	}

	private static SackMenu menu(Minecraft mc) {
		return mc.player.containerMenu instanceof SackMenu menu ? menu : null;
	}

	private static int count(Minecraft mc, Item item) {
		int total = 0;
		Inventory inventory = mc.player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	private static void send(int action, int entryId) {
		SackNetwork.sendToServer(new SackActionPayload(action, entryId));
	}

	private static void onServer(Minecraft mc, java.util.function.Consumer<ServerPlayer> work) {
		MinecraftServer server = mc.getSingleplayerServer();
		java.util.UUID id = mc.player.getUUID();
		server.execute(() -> work.accept(server.getPlayerList().getPlayer(id)));
	}

	private static String describe(Minecraft mc) {
		SackMenu menu = menu(mc);
		return "menu=" + mc.player.containerMenu.getClass().getSimpleName() + " frames=" + framesDrawn
				+ (menu == null ? "" : " entries=" + menu.clientEntries.size() + " used=" + menu.clientUsed + " capacity=" + menu.clientCapacity);
	}
}
