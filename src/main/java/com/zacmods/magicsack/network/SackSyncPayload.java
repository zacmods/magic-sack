package com.zacmods.magicsack.network;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

import com.zacmods.magicsack.MagicSack;

/**
 * Server to client: changes to the sack contents.
 * @param reset    clear the client's list before applying (first packet after opening)
 * @param used     how much capacity is used
 * @param capacity the limit, or -1 if Bottomless
 * @param updates  changed entries; a count of 0 means "removed"
 */
public record SackSyncPayload(boolean reset, long used, long capacity, List<Update> updates) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SackSyncPayload> TYPE = new CustomPacketPayload.Type<>(MagicSack.id("sync"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SackSyncPayload> CODEC = CustomPacketPayload.codec(SackSyncPayload::write, SackSyncPayload::read);

	/** @param stack the item, only sent the first time an entry appears (otherwise empty) */
	public record Update(int id, ItemStack stack, long count) {
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeBoolean(reset);
		buf.writeVarLong(used);
		buf.writeLong(capacity);
		buf.writeVarInt(updates.size());
		for (Update update : updates) {
			buf.writeVarInt(update.id());
			ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, update.stack());
			buf.writeVarLong(update.count());
		}
	}

	private static SackSyncPayload read(RegistryFriendlyByteBuf buf) {
		boolean reset = buf.readBoolean();
		long used = buf.readVarLong();
		long capacity = buf.readLong();
		int size = buf.readVarInt();
		List<Update> updates = new ArrayList<>(Math.min(size, 4096));
		for (int i = 0; i < size; i++) {
			int id = buf.readVarInt();
			ItemStack stack = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
			long count = buf.readVarLong();
			updates.add(new Update(id, stack, count));
		}
		return new SackSyncPayload(reset, used, capacity, updates);
	}

	@Override
	public CustomPacketPayload.Type<SackSyncPayload> type() {
		return TYPE;
	}
}
