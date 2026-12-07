package com.zacmods.magicsack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mojang.serialization.Codec;

import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Every player's stash, saved in its own file in the world's data folder.
 *
 * <p>Keeping the stashes out of the player data means they survive the mod being removed:
 * Minecraft doesn't touch data files it doesn't know, so if Magic Sack is uninstalled the
 * file just sits there, and reinstalling the mod brings every stash back. (Data saved inside
 * the player by an uninstalled mod is thrown away the next time the player is saved.)
 */
public final class StashData extends SavedData {
	public static final Identifier ID = MagicSack.id("stashes");

	private static final Codec<StashData> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, SackStorage.CODEC)
			.promotePartial(error -> MagicSack.LOGGER.warn("Skipping an unreadable Magic Sack stash: {}", error))
			.xmap(StashData::new, data -> data.stashes);

	public static final SavedDataType<StashData> TYPE = new SavedDataType<>(ID, StashData::new, CODEC, null);

	private final Map<UUID, SackStorage> stashes = new HashMap<>();

	private StashData() {
	}

	private StashData(Map<UUID, SackStorage> loaded) {
		loaded.forEach((id, storage) -> {
			storage.setOnChange(this::setDirty);
			stashes.put(id, storage);
		});
	}

	/** The stash file for this server. One per world, kept with the overworld's data. */
	public static StashData get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(TYPE);
	}

	/**
	 * This player's stash, created empty the first time. Also moves over a stash saved the
	 * old way (inside the player data, before version 1.0.0 was released).
	 */
	public static SackStorage stashOf(ServerPlayer player) {
		StashData data = get(player.level().getServer());
		SackStorage stash = data.stashes.computeIfAbsent(player.getUUID(), id -> {
			SackStorage created = new SackStorage();
			created.setOnChange(data::setDirty);
			data.setDirty();
			return created;
		});

		SackStorage legacy = player.getAttached(MagicSack.LEGACY_STORAGE);
		if (legacy != null) {
			stash.mergeFrom(legacy);
			player.removeAttached(MagicSack.LEGACY_STORAGE);
			data.setDirty();
			MagicSack.LOGGER.info("Moved {}'s Magic Sack stash into the world's stash file", player.getName().getString());
		}
		return stash;
	}
}
