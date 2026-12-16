package com.zacmods.magicsack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.ListBuilder;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * A player's stash: a list of "item -> how many". Counts are 64-bit, so each kind of
 * item can hold up to about 9.2 quintillion. Lives on the server only, saved by {@link StashData}.
 */
public final class SackStorage {
	/** Without Bottomless: 27 stacks' worth, like an ender chest. */
	public static final long BASE_CAPACITY = 27L * 64L;
	public static final long UNLIMITED = -1L;

	/** How deep to look inside boxes within boxes (a bundle in a bundle in a shulker ...). */
	private static final int MAX_NESTING = 8;

	public static final class Entry {
		public final int id;
		private final ItemStack template; // count is always 1; never handed out directly
		private final long unitWeight; // worked out once; the template never changes
		private long count;

		private Entry(int id, ItemStack template, long count) {
			this.id = id;
			this.template = template;
			this.unitWeight = SackStorage.unitWeight(template);
			this.count = count;
		}

		public ItemStack template() {
			return template;
		}

		public long count() {
			return count;
		}
	}

	private final List<Entry> entries = new ArrayList<>();
	private final Map<Integer, Entry> byId = new HashMap<>();
	private final Map<Item, List<Entry>> byItem = new HashMap<>();
	private int nextId = 1;
	private long revision = 0;
	private long cachedWeight = -1;
	private Runnable onChange; // tells the stash file it needs saving; not saved itself

	public List<Entry> entries() {
		return Collections.unmodifiableList(entries);
	}

	public Entry get(int id) {
		return byId.get(id);
	}

	/** Called after every change, so the stash gets saved with the world. */
	void setOnChange(Runnable onChange) {
		this.onChange = onChange;
	}

	/** Adds everything from {@code other} (used to move an old-style stash over). Nothing is lost. */
	void mergeFrom(SackStorage other) {
		for (Entry e : other.entries) {
			addLoaded(e.template, e.count);
		}
	}

	/** Bumped on every change, so open screens know when to resync. */
	public long revision() {
		return revision;
	}

	/**
	 * How much of the capacity is used. A full stack of anything counts as 64, so
	 * 16-stack items (ender pearls) weigh 4 each and unstackables (tools) weigh 64.
	 * Boxes (shulker boxes, bundles) weigh what's inside them; see {@link #unitWeight}.
	 */
	public long usedWeight() {
		if (cachedWeight < 0) {
			long total = 0;
			for (Entry e : entries) {
				total = saturatingAdd(total, saturatingMultiply(e.count, e.unitWeight));
			}
			cachedWeight = total;
		}
		return cachedWeight;
	}

	/**
	 * How much one of this item weighs. A full stack of anything is 64. A shulker box or bundle
	 * weighs whatever is inside it, but never less than 64 (one slot), so a full shulker box of
	 * cobblestone weighs 1,728: the same as the 1,728 cobblestone loose. Packing things into
	 * boxes doesn't make them take less room.
	 */
	public static long unitWeight(ItemStack stack) {
		return unitWeight(stack, 0);
	}

	private static long unitWeight(ItemStack stack, int depth) {
		int max = Math.max(1, stack.getMaxStackSize());
		long own = Math.max(1, 64 / max);
		if (depth >= MAX_NESTING) {
			return own;
		}
		return Math.max(own, contentsWeight(stack, depth + 1));
	}

	/** Total weight of everything inside a shulker box (or other container item) or bundle. */
	private static long contentsWeight(ItemStack stack, int depth) {
		long total = 0;
		ItemContainerContents container = stack.get(DataComponents.CONTAINER);
		if (container != null) {
			total = container.allItemsCopyStream()
					.filter(inner -> !inner.isEmpty())
					.mapToLong(inner -> saturatingMultiply(inner.getCount(), unitWeight(inner, depth)))
					.reduce(total, SackStorage::saturatingAdd);
		}
		BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
		if (bundle != null) {
			for (ItemStackTemplate template : bundle.items()) {
				ItemStack inner = template.create();
				if (!inner.isEmpty()) {
					total = saturatingAdd(total, saturatingMultiply(inner.getCount(), unitWeight(inner, depth)));
				}
			}
		}
		return total;
	}

	/**
	 * Adds up to {@code amount} of {@code stack} (the stack itself isn't changed).
	 * @param capacity {@link #BASE_CAPACITY}-style limit, or {@link #UNLIMITED}
	 * @return how many were actually added
	 */
	public long insert(ItemStack stack, long amount, long capacity) {
		if (stack.isEmpty() || amount <= 0 || !MagicSack.canStore(stack)) {
			return 0;
		}

		long allowed = amount;
		if (capacity != UNLIMITED) {
			long free = capacity - usedWeight();
			if (free <= 0) {
				return 0;
			}
			allowed = Math.min(allowed, free / unitWeight(stack));
		}
		if (allowed <= 0) {
			return 0;
		}

		Entry entry = find(stack);
		if (entry == null) {
			entry = addEntry(stack.copyWithCount(1), 0);
		}
		allowed = Math.min(allowed, Long.MAX_VALUE - entry.count);
		if (allowed <= 0) {
			return 0;
		}
		entry.count += allowed;
		changed();
		return allowed;
	}

	/** Takes out up to one stack. Returns {@link ItemStack#EMPTY} if nothing could be taken. */
	public ItemStack extract(Entry entry, int max) {
		if (entry == null || byId.get(entry.id) != entry) {
			return ItemStack.EMPTY;
		}
		int n = (int) Math.min(Math.min((long) max, entry.count), (long) entry.template.getMaxStackSize());
		if (n <= 0) {
			return ItemStack.EMPTY;
		}
		entry.count -= n;
		if (entry.count <= 0) {
			removeEntry(entry);
		}
		changed();
		return entry.template.copyWithCount(n);
	}

	private Entry find(ItemStack stack) {
		List<Entry> candidates = byItem.get(stack.getItem());
		if (candidates != null) {
			for (Entry e : candidates) {
				if (ItemStack.isSameItemSameComponents(e.template, stack)) {
					return e;
				}
			}
		}
		return null;
	}

	private Entry addEntry(ItemStack template, long count) {
		Entry entry = new Entry(nextId++, template, count);
		entries.add(entry);
		byId.put(entry.id, entry);
		byItem.computeIfAbsent(template.getItem(), k -> new ArrayList<>()).add(entry);
		return entry;
	}

	private void removeEntry(Entry entry) {
		entries.remove(entry);
		byId.remove(entry.id);
		List<Entry> list = byItem.get(entry.template.getItem());
		if (list != null) {
			list.remove(entry);
			if (list.isEmpty()) {
				byItem.remove(entry.template.getItem());
			}
		}
	}

	private void changed() {
		revision++;
		cachedWeight = -1;
		if (onChange != null) {
			onChange.run();
		}
	}

	private void addLoaded(ItemStack item, long count) {
		if (item.isEmpty() || count <= 0) {
			return;
		}
		Entry existing = find(item);
		if (existing != null) {
			existing.count = saturatingAdd(existing.count, count);
		} else {
			addEntry(item.copyWithCount(1), count);
		}
		changed();
	}

	private static long saturatingAdd(long a, long b) {
		long r = a + b;
		return r < 0 ? Long.MAX_VALUE : r;
	}

	private static long saturatingMultiply(long a, long b) {
		if (a != 0 && b > Long.MAX_VALUE / a) {
			return Long.MAX_VALUE;
		}
		return a * b;
	}

	// ---- Saving ----

	private record Saved(ItemStack item, long count) {
	}

	private static final Codec<Saved> SAVED_CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ItemStack.CODEC.fieldOf("item").forGetter(Saved::item),
			Codec.LONG.fieldOf("count").forGetter(Saved::count)
	).apply(instance, Saved::new));

	/**
	 * Saves as a list. Loading skips any single entry it can't read (for example, an item
	 * from a mod that was removed) instead of throwing away the whole stash.
	 */
	public static final Codec<SackStorage> CODEC = new Codec<SackStorage>() {
		@Override
		public <T> DataResult<Pair<SackStorage, T>> decode(DynamicOps<T> ops, T input) {
			return ops.getList(input).map(elements -> {
				SackStorage storage = new SackStorage();
				elements.accept(element -> SAVED_CODEC.parse(ops, element)
						.resultOrPartial(error -> MagicSack.LOGGER.warn("Skipping an unreadable Magic Sack entry: {}", error))
						.ifPresent(saved -> storage.addLoaded(saved.item(), saved.count())));
				return Pair.of(storage, ops.empty());
			});
		}

		@Override
		public <T> DataResult<T> encode(SackStorage storage, DynamicOps<T> ops, T prefix) {
			ListBuilder<T> list = ops.listBuilder();
			for (Entry e : storage.entries) {
				SAVED_CODEC.encodeStart(ops, new Saved(e.template, e.count))
						.resultOrPartial(error -> MagicSack.LOGGER.warn("Could not save a Magic Sack entry: {}", error))
						.ifPresent(list::add);
			}
			return list.build(prefix);
		}
	};
}
