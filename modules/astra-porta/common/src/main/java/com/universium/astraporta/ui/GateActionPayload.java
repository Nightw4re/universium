package com.universium.astraporta.ui;

import com.universium.astraporta.AstraPorta;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** A request of a screen. The server trusts none of it and checks reach and permission again. */
public record GateActionPayload(int source, BlockPos pos, String gate, String action, String argument)
        implements CustomPacketPayload {
    public static final Type<GateActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GateActionPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GateActionPayload::source,
            BlockPos.STREAM_CODEC, GateActionPayload::pos,
            ByteBufCodecs.stringUtf8(16), GateActionPayload::gate,
            ByteBufCodecs.stringUtf8(32), GateActionPayload::action,
            ByteBufCodecs.stringUtf8(64), GateActionPayload::argument,
            GateActionPayload::new);

    @Override
    public Type<GateActionPayload> type() {
        return TYPE;
    }
}
