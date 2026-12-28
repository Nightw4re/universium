package com.universium.astrafabrica.outline;

import com.universium.astrafabrica.Content;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The edges to draw for a player; it takes the place of what was told before. */
public record ShownOutline(List<Bar> bars) implements CustomPacketPayload {
    /** A run of edges from a corner of the grid along an axis (0 x, 1 y, 2 z), and what it is drawn around. */
    public record Bar(BlockPos from, int axis, int length, int around) {
        static final StreamCodec<RegistryFriendlyByteBuf, Bar> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Bar::from, ByteBufCodecs.VAR_INT, Bar::axis, ByteBufCodecs.VAR_INT, Bar::length,
                ByteBufCodecs.VAR_INT, Bar::around, Bar::new);
    }

    public static final Type<ShownOutline> TYPE = new Type<>(Content.id("outline"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShownOutline> CODEC =
            Bar.CODEC.apply(ByteBufCodecs.list()).map(ShownOutline::new, ShownOutline::bars);

    @Override
    public Type<ShownOutline> type() {
        return TYPE;
    }
}
