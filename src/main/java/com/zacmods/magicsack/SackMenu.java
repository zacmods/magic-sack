package com.zacmods.magicsack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.netty.buffer.Unpooled;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.zacmods.magicsack.network.SackSyncPayload;

/**
 * The open sack: your normal inventory slots, plus the sack contents (which aren't
 * slots, just a synced list shown in the panel on the right).
 */
public class SackMenu extends AbstractContainerMenu {
	public static final int ACTION_TAKE_STACK = 0;
	public static final int ACTION_TAKE_HALF = 1;
	public static final int ACTION_TAKE_TO_INVENTORY = 2;
	public static final int ACTION_DEPOSIT_CARRIED = 3;
	public static final int ACTION_DEPOSIT_ONE = 4;
	public static final int ACTION_DEPOSIT_INVENTORY = 5;

	/** Where the player inventory is drawn, relative to the screen's top-left. */
	public static final int INV_X = 8;
	public static final int INV_Y = 94;
	public static final int HOTBAR_Y = INV_Y + 58;

	/** Updates per packet when syncing; keeps each packet a sensible size. */
	private static final int SYNC_CHUNK = 256;
	/** Rough bytes per packet when syncing; far below the 16 MB limit the packet is registered with. */
	private static final long SYNC_BYTES = 1024L * 1024L;

	private final Inventory playerInventory;
	private final int sackSlot;

	// ---- Server side only ----
	private final SackStorage storage;
	private final Map<Integer, Long> lastSent = new HashMap<>();
	private long lastRevision = -1;
	private long lastCapacity = Long.MIN_VALUE;

	// ---- Client side only ----
	public static final class ClientEntry {
		public final int id;
		public final ItemStack stack;
		public long count;

		ClientEntry(int id, ItemStack stack, long count) {
			this.id = id;
			this.stack = stack;
			this.count = count;
		}
	}

	public final Map<Integer, ClientEntry> clientEntries = new LinkedHashMap<>();
	public long clientUsed = 0;
	public long clientCapacity = SackStorage.BASE_CAPACITY;
	public int clientVersion = 0;

	/** Client-side constructor (from the menu type). */
	public SackMenu(int containerId, Inventory inventory, int sackSlot) {
		this(containerId, inventory, sackSlot, null);
	}

	/** Server-side constructor. */
	public SackMenu(int containerId, Inventory inventory, int sackSlot, SackStorage storage) {
		super(MagicSack.SACK_MENU, containerId);
		this.playerInventory = inventory;
		this.sackSlot = sackSlot;
		this.storage = storage;

		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(inventory, 9 + row * 9 + col, INV_X + col * 18, INV_Y + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(inventory, col, INV_X + col * 18, HOTBAR_Y));
		}
	}

	public int getSackSlot() {
		return sackSlot;
	}

	/** Menu slots 0-26 are inventory slots 9-35; menu slots 27-35 are the hotbar (0-8). */
	private boolean isSackSlot(int menuSlot) {
		int inventoryIndex = menuSlot < 27 ? menuSlot + 9 : menuSlot - 27;
		return inventoryIndex == sackSlot;
	}

	@Override
	public boolean stillValid(Player player) {
		// Closes if the sack leaves its slot.
		return playerInventory.getItem(sackSlot).is(MagicSack.MAGIC_SACK);
	}

	@Override
	public void clicked(int slotId, int button, ContainerInput input, Player player) {
		// The sack you opened can't be picked up or moved while it's open.
		if (slotId >= 0 && slotId < slots.size() && isSackSlot(slotId)) {
			return;
		}
		super.clicked(slotId, button, input, player);
	}

	/** Shift-click an inventory slot: put that stack in the sack. */
	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		if (storage == null || index < 0 || index >= slots.size()) {
			return ItemStack.EMPTY;
		}
		Slot slot = slots.get(index);
		if (!slot.hasItem() || isSackSlot(index)) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		deposit(stack, stack.getCount());
		slot.set(stack.isEmpty() ? ItemStack.EMPTY : stack);
		slot.setChanged();
		return ItemStack.EMPTY;
	}

	private long currentCapacity() {
		return MagicSack.isBottomless(playerInventory.getItem(sackSlot)) ? SackStorage.UNLIMITED : SackStorage.BASE_CAPACITY;
	}

	/** Moves up to {@code max} from {@code stack} into the sack, shrinking the stack. */
	private void deposit(ItemStack stack, int max) {
		long added = storage.insert(stack, max, currentCapacity());
		if (added > 0) {
			stack.shrink((int) added);
		}
	}

	/** Called on the server when the player clicks in the sack panel. */
	public void handleAction(int action, int entryId) {
		if (storage == null || !stillValid(playerInventory.player)) {
			return;
		}

		ItemStack carried = getCarried();
		SackStorage.Entry entry = storage.get(entryId);

		switch (action) {
			case ACTION_TAKE_STACK -> {
				if (carried.isEmpty() && entry != null) {
					setCarried(storage.extract(entry, entry.template().getMaxStackSize()));
				}
			}
			case ACTION_TAKE_HALF -> {
				if (carried.isEmpty() && entry != null) {
					long available = Math.min(entry.count(), (long) entry.template().getMaxStackSize());
					int half = (int) Math.max(1L, (available + 1) / 2);
					setCarried(storage.extract(entry, half));
				}
			}
			case ACTION_TAKE_TO_INVENTORY -> {
				if (entry != null) {
					ItemStack taken = storage.extract(entry, entry.template().getMaxStackSize());
					if (!taken.isEmpty()) {
						playerInventory.add(taken);
						if (!taken.isEmpty()) {
							// Inventory full: put the rest back.
							storage.insert(taken, taken.getCount(), SackStorage.UNLIMITED);
						}
					}
				}
			}
			case ACTION_DEPOSIT_CARRIED -> {
				if (!carried.isEmpty()) {
					deposit(carried, carried.getCount());
					setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
				}
			}
			case ACTION_DEPOSIT_ONE -> {
				if (!carried.isEmpty()) {
					deposit(carried, 1);
					setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
				}
			}
			case ACTION_DEPOSIT_INVENTORY -> {
				// The 27 main slots; the hotbar is left alone.
				for (int i = 9; i < 36; i++) {
					if (i == sackSlot) {
						continue;
					}
					ItemStack stack = playerInventory.getItem(i);
					if (!stack.isEmpty()) {
						deposit(stack, stack.getCount());
						if (stack.isEmpty()) {
							playerInventory.setItem(i, ItemStack.EMPTY);
						}
					}
				}
				playerInventory.setChanged();
			}
			default -> {
			}
		}

		broadcastChanges();
	}

	@Override
	public void broadcastChanges() {
		super.broadcastChanges();
		if (storage != null && playerInventory.player instanceof ServerPlayer serverPlayer) {
			syncToClient(serverPlayer);
		}
	}

	/** Sends only what changed since the last sync (everything, the first time). */
	private void syncToClient(ServerPlayer player) {
		long capacity = currentCapacity();
		if (storage.revision() == lastRevision && capacity == lastCapacity) {
			return;
		}
		boolean reset = lastRevision == -1;
		lastRevision = storage.revision();
		lastCapacity = capacity;

		List<SackSyncPayload.Update> updates = new ArrayList<>();
		Set<Integer> present = new HashSet<>();
		for (SackStorage.Entry e : storage.entries()) {
			present.add(e.id);
			Long previous = lastSent.get(e.id);
			if (previous == null) {
				updates.add(new SackSyncPayload.Update(e.id, e.template(), e.count()));
			} else if (previous.longValue() != e.count()) {
				updates.add(new SackSyncPayload.Update(e.id, ItemStack.EMPTY, e.count()));
			}
			lastSent.put(e.id, e.count());
		}
		Iterator<Map.Entry<Integer, Long>> it = lastSent.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<Integer, Long> sent = it.next();
			if (!present.contains(sent.getKey())) {
				updates.add(new SackSyncPayload.Update(sent.getKey(), ItemStack.EMPTY, 0L));
				it.remove();
			}
		}

		long used = storage.usedWeight();
		if (updates.isEmpty()) {
			ServerPlayNetworking.send(player, new SackSyncPayload(reset, used, capacity, List.of()));
			return;
		}

		// Split into packets by size as well as by count. A full shulker box carries everything
		// inside it, so a few hundred heavy ones (written books, say) could otherwise go over the
		// packet limit and disconnect the player.
		RegistryFriendlyByteBuf scratch = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.level().registryAccess());
		try {
			List<SackSyncPayload.Update> batch = new ArrayList<>();
			long batchBytes = 0;
			boolean first = true;
			for (SackSyncPayload.Update update : updates) {
				long size = 24; // id, count and framing
				if (!update.stack().isEmpty()) {
					scratch.clear();
					ItemStack.OPTIONAL_STREAM_CODEC.encode(scratch, update.stack());
					size += scratch.readableBytes();
				}
				if (!batch.isEmpty() && (batch.size() >= SYNC_CHUNK || batchBytes + size > SYNC_BYTES)) {
					ServerPlayNetworking.send(player, new SackSyncPayload(reset && first, used, capacity, List.copyOf(batch)));
					first = false;
					batch.clear();
					batchBytes = 0;
				}
				batch.add(update);
				batchBytes += size;
			}
			ServerPlayNetworking.send(player, new SackSyncPayload(reset && first, used, capacity, List.copyOf(batch)));
		} finally {
			scratch.release();
		}
	}

	/** Called on the client when sack contents arrive. */
	public void applySync(SackSyncPayload payload) {
		if (payload.reset()) {
			clientEntries.clear();
		}
		clientUsed = payload.used();
		clientCapacity = payload.capacity();
		for (SackSyncPayload.Update update : payload.updates()) {
			if (update.count() <= 0) {
				clientEntries.remove(update.id());
				continue;
			}
			ClientEntry existing = clientEntries.get(update.id());
			if (existing != null) {
				existing.count = update.count();
			} else if (!update.stack().isEmpty()) {
				clientEntries.put(update.id(), new ClientEntry(update.id(), update.stack(), update.count()));
			}
		}
		clientVersion++;
	}
}
