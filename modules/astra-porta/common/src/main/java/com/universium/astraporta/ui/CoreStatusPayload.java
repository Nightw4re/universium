package com.universium.astraporta.ui;

import com.universium.astraporta.AstraPorta;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** The server's answer to {@link CoreQueryPayload}. */
public record CoreStatusPayload(UUID gate, UUID core, boolean valid) implements CustomPacketPayload {
    public static final Type<CoreStatusPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "core_status"));
    public static final StreamCodec<ByteBuf, CoreStatusPayload> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, CoreStatusPayload::gate, UUIDUtil.STREAM_CODEC, CoreStatusPayload::core,
            ByteBufCodecs.BOOL, CoreStatusPayload::valid, CoreStatusPayload::new);

    @Override
    public Type<CoreStatusPayload> type() {
        return TYPE;
    }
}
