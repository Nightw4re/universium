package com.universium.astraporta.ui;

import com.universium.astraporta.AstraPorta;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** A client asks whether a Core it is about to describe is still valid. */
public record CoreQueryPayload(UUID gate, UUID core) implements CustomPacketPayload {
    public static final Type<CoreQueryPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "core_query"));
    public static final StreamCodec<ByteBuf, CoreQueryPayload> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, CoreQueryPayload::gate, UUIDUtil.STREAM_CODEC, CoreQueryPayload::core,
            CoreQueryPayload::new);

    @Override
    public Type<CoreQueryPayload> type() {
        return TYPE;
    }
}
