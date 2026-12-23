package com.zacmods.magicsack.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import net.minecraftforge.network.Channel;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.PacketDistributor;

import com.zacmods.magicsack.MagicSack;
import com.zacmods.magicsack.SackMenu;
import com.zacmods.magicsack.client.MagicSackClient;

/**
 * The mod's two messages. Both handlers run on the main game thread.
 *
 * <p>Minecraft limits a server-to-client message to 1 MB, and Forge doesn't split bigger ones,
 * so {@link SackMenu} sends large stashes as several smaller messages.
 */
public final class SackNetwork {
	private static final Channel<CustomPacketPayload> CHANNEL = ChannelBuilder.named(MagicSack.id("main"))
			.networkProtocolVersion(1)
			.payloadChannel()
			.play()
				// Server -> client: sack contents.
				.clientbound()
				.addMain(SackSyncPayload.TYPE, SackSyncPayload.CODEC, (payload, context) -> MagicSackClient.onSync(payload))
				// Client -> server: clicks in the sack panel. SackMenu checks everything the client asks for.
				.serverbound()
				.addMain(SackActionPayload.TYPE, SackActionPayload.CODEC.cast(), (payload, context) -> {
					ServerPlayer player = context.getSender();
					if (player != null && player.containerMenu instanceof SackMenu menu) {
						menu.handleAction(payload.action(), payload.entryId());
					}
				})
			.build();

	private SackNetwork() {
	}

	/** Creates the channel. Called once while the mod loads. */
	public static void init() {
	}

	public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
		CHANNEL.send(payload, PacketDistributor.PLAYER.with(player));
	}

	public static void sendToServer(CustomPacketPayload payload) {
		CHANNEL.send(payload, PacketDistributor.SERVER.noArg());
	}
}
