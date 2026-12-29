package com.universium.astraporta.forge;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.client.ClientGates;
import com.universium.astraporta.ui.GateActionPayload;
import com.universium.astraporta.ui.GateControl;
import com.universium.astraporta.ui.GateViewPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

/** The two messages between the gate screen and the server. */
public final class Network {
    private static final SimpleChannel CHANNEL = ChannelBuilder
            .named(Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "main"))
            .networkProtocolVersion(1)
            .simpleChannel();

    static void register() {
        CHANNEL.messageBuilder(GateActionPayload.class, NetworkDirection.PLAY_TO_SERVER)
                .codec(GateActionPayload.CODEC)
                .consumerMainThread((payload, context) -> {
                    ServerPlayer player = context.getSender();
                    if (player != null) {
                        GateControl.act(player, payload);
                    }
                })
                .add();
        CHANNEL.messageBuilder(com.universium.astraporta.ui.CoreQueryPayload.class, NetworkDirection.PLAY_TO_SERVER)
                .codec(com.universium.astraporta.ui.CoreQueryPayload.CODEC.cast())
                .consumerMainThread((payload, context) -> {
                    ServerPlayer player = context.getSender();
                    if (player != null) {
                        com.universium.astraporta.item.CoreStatus.query(player, payload);
                    }
                })
                .add();
        CHANNEL.messageBuilder(com.universium.astraporta.ui.CoreStatusPayload.class, NetworkDirection.PLAY_TO_CLIENT)
                .codec(com.universium.astraporta.ui.CoreStatusPayload.CODEC.cast())
                .consumerMainThread((payload, context) -> com.universium.astraporta.item.CoreStatus.answer(payload))
                .add();
        CHANNEL.messageBuilder(GateViewPayload.class, NetworkDirection.PLAY_TO_CLIENT)
                .codec(GateViewPayload.CODEC)
                .consumerMainThread((payload, context) -> ClientGates.show(payload))
                .add();
    }

    static void send(ServerPlayer player, CustomPacketPayload payload) {
        // A fake player or a test player has no client that could read it.
        if ((payload instanceof GateViewPayload
                || payload instanceof com.universium.astraporta.ui.CoreStatusPayload)
                && CHANNEL.isRemotePresent(player.connection.getConnection())) {
            CHANNEL.send(payload, PacketDistributor.PLAYER.with(player));
        }
    }

    public static void toServer(Object payload) {
        CHANNEL.send(payload, PacketDistributor.SERVER.noArg());
    }
}
