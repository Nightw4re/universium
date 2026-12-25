package com.universium.astranavis.forge;

import com.universium.astranavis.Content;
import com.universium.astranavis.forge.client.AstraNavisForgeClient;
import com.universium.astranavis.ship.ShipBlocks;
import com.universium.astranavis.ship.ShipEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

/** The message that tells a client the blocks of a ship. */
final class Network {
    private static final SimpleChannel CHANNEL = ChannelBuilder.named(Content.id("main")).networkProtocolVersion(1)
            .simpleChannel();

    static void register() {
        CHANNEL.messageBuilder(ShipBlocks.class, NetworkDirection.PLAY_TO_CLIENT)
                .codec(ShipBlocks.CODEC)
                .consumerMainThread((payload, context) -> AstraNavisForgeClient.show(payload))
                .add();
    }

    static void send(ServerPlayer player, ShipBlocks message) {
        if (CHANNEL.isRemotePresent(player.connection.getConnection())) {
            CHANNEL.send(message, PacketDistributor.PLAYER.with(player));
        }
    }

    static void send(ServerPlayer player, ShipEntity ship) {
        // A test player has no client that could read it.
        if (CHANNEL.isRemotePresent(player.connection.getConnection())) {
            ShipBlocks.pieces(ship.getId(), ship.parts())
                    .forEach(piece -> CHANNEL.send(piece, PacketDistributor.PLAYER.with(player)));
        }
    }

    private Network() {
    }
}
