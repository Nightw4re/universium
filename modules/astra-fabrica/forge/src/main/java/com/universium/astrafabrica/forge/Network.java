package com.universium.astrafabrica.forge;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.api.Outlines;
import com.universium.astrafabrica.camo.CamoLooks;
import com.universium.astrafabrica.client.Outlining;
import com.universium.astrafabrica.outline.ShownOutline;
import com.universium.astrafabrica.camo.Camouflage;
import com.universium.astrafabrica.client.Disguises;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

/** The message that tells a client which blocks are disguised. */
final class Network {
    private static final SimpleChannel CHANNEL = ChannelBuilder.named(Content.id("main")).networkProtocolVersion(1)
            .simpleChannel();

    private Network() {
    }

    static void register() {
        CHANNEL.messageBuilder(CamoLooks.class, NetworkDirection.PLAY_TO_CLIENT)
                .codec(CamoLooks.CODEC)
                .consumerMainThread((payload, context) -> Disguises.receive(payload))
                .add();
        CHANNEL.messageBuilder(ShownOutline.class, NetworkDirection.PLAY_TO_CLIENT)
                .codec(ShownOutline.CODEC)
                .consumerMainThread((payload, context) -> Outlining.receive(payload))
                .add();
        Outlines.network((player, message) -> {
            if (CHANNEL.isRemotePresent(player.connection.getConnection())) {
                CHANNEL.send(message, PacketDistributor.PLAYER.with(player));
            }
        });
        Camouflage.network((player, message) -> {
            if (!CHANNEL.isRemotePresent(player.connection.getConnection())) {
                return false;
            }
            CHANNEL.send(message, PacketDistributor.PLAYER.with(player));
            return true;
        });
    }
}
