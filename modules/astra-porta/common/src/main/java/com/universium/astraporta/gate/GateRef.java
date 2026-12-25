package com.universium.astraporta.gate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * All a Core item carries: which gate it is, and which Core of that gate it is. The energy, the upgrades and the keys
 * stay with the server, so copying the item copies nothing. The address is only shown.
 *
 * <p>A gate has one valid Core at a time. Its ID changes only when the world makes the gate a new one, which revokes
 * every older Core.
 */
public record GateRef(UUID id, UUID core, String address) {
    public static final Codec<GateRef> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(GateRef::id),
            UUIDUtil.CODEC.optionalFieldOf("core").forGetter(ref -> Optional.of(ref.core())),
            Codec.STRING.fieldOf("address").forGetter(GateRef::address))
            // An item from before Cores had an ID of their own is the first Core of its gate.
            .apply(i, (id, core, address) -> new GateRef(id, core.orElse(id), address)));
    public static final StreamCodec<ByteBuf, GateRef> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, GateRef::id, UUIDUtil.STREAM_CODEC, GateRef::core,
            ByteBufCodecs.STRING_UTF8, GateRef::address, GateRef::new);
}
