package com.universium.astranavis.forge;

import com.universium.astranavis.Content;
import com.universium.astranavis.forge.client.AstraNavisForgeClient;
import com.universium.astranavis.ship.ShipBlocks;
import com.universium.astranavis.ship.ShipEntity;
import com.universium.astranavis.ship.ShipKeys;
import com.universium.astranavis.ship.Shipyard;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.universium.astranavis.ship.ShipStatus;
import com.universium.astranavis.ship.ShipGuns;
import com.universium.astranavis.ship.ShipAuto;
import com.universium.astranavis.ship.ShipUse;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

/** The message that tells a client the blocks of a ship. */
public final class Network {
    private static final SimpleChannel CHANNEL = ChannelBuilder.named(Content.id("main")).networkProtocolVersion(1)
            .simpleChannel();

    static void register() {
        CHANNEL.messageBuilder(ShipBlocks.class, NetworkDirection.PLAY_TO_CLIENT)
                .codec(ShipBlocks.CODEC)
                .consumerMainThread((payload, context) -> AstraNavisForgeClient.show(payload))
                .add();
        CHANNEL.messageBuilder(ShipStatus.class, NetworkDirection.PLAY_TO_CLIENT)
                .codec(ShipStatus.CODEC)
                .consumerMainThread((payload, context) -> AstraNavisForgeClient.show(payload))
                .add();
        CHANNEL.messageBuilder(ShipGuns.class, NetworkDirection.PLAY_TO_SERVER)
                .codec(ShipGuns.CODEC)
                .consumerMainThread((payload, context) -> Shipyard.guns(context.getSender(), payload))
                .add();
        CHANNEL.messageBuilder(ShipUse.class, NetworkDirection.PLAY_TO_SERVER)
                .codec(ShipUse.CODEC)
                .consumerMainThread((payload, context) -> Shipyard.use(context.getSender(), payload))
                .add();
        CHANNEL.messageBuilder(ShipAuto.class, NetworkDirection.PLAY_TO_SERVER)
                .codec(ShipAuto.CODEC)
                .consumerMainThread((payload, context) -> Shipyard.auto(context.getSender(), payload))
                .add();
        CHANNEL.messageBuilder(ShipKeys.class, NetworkDirection.PLAY_TO_SERVER)
                .codec(ShipKeys.CODEC)
                .consumerMainThread((payload, context) -> Shipyard.keys(context.getSender(), payload))
                .add();
    }

    /** From a client, to the server it is on. */
    public static void send(CustomPacketPayload keys, Connection server) {
        if (CHANNEL.isRemotePresent(server)) {
            CHANNEL.send(keys, server);
        }
    }

    static void send(ServerPlayer player, CustomPacketPayload message) {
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
