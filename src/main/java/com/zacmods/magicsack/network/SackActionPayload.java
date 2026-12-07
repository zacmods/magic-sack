package com.zacmods.magicsack.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.zacmods.magicsack.MagicSack;

/** Client to server: the player clicked something in the sack panel. See SackMenu.ACTION_*. */
public record SackActionPayload(int action, int entryId) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SackActionPayload> TYPE = new CustomPacketPayload.Type<>(MagicSack.id("action"));
	public static final StreamCodec<FriendlyByteBuf, SackActionPayload> CODEC = CustomPacketPayload.codec(SackActionPayload::write, SackActionPayload::read);

	private void write(FriendlyByteBuf buf) {
		buf.writeVarInt(action);
		buf.writeVarInt(entryId);
	}

	private static SackActionPayload read(FriendlyByteBuf buf) {
		return new SackActionPayload(buf.readVarInt(), buf.readVarInt());
	}

	@Override
	public CustomPacketPayload.Type<SackActionPayload> type() {
		return TYPE;
	}
}
