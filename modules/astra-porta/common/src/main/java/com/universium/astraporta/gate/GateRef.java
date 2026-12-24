package com.universium.astraporta.gate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * All a Core item carries: which gate it is, and which placement it was mined from. The energy, the upgrades and the
 * keys stay with the server, so copying the item copies nothing. The address is only shown.
 */
public record GateRef(UUID id, int generation, String address) {
    public static final Codec<GateRef> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(GateRef::id),
            Codec.INT.fieldOf("generation").forGetter(GateRef::generation),
            Codec.STRING.fieldOf("address").forGetter(GateRef::address)).apply(i, GateRef::new));
    public static final StreamCodec<ByteBuf, GateRef> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, GateRef::id, ByteBufCodecs.VAR_INT, GateRef::generation,
            ByteBufCodecs.STRING_UTF8, GateRef::address, GateRef::new);
}
