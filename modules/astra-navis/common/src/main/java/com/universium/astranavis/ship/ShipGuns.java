package com.universium.astranavis.ship;

import com.universium.astranavis.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * What a pilot sets about the weapons of their ship: which of the four groups the cannon at a place of the grid
 * belongs to, as bits, or, with {@link #NEXT} for a mask, that the next group is to fire from now on.
 */
public record ShipGuns(BlockPos at, int mask) implements CustomPacketPayload {
    public static final int GROUPS = 4;
    public static final int NEXT = -1;
    public static final Type<ShipGuns> TYPE = new Type<>(Content.id("ship_guns"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShipGuns> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ShipGuns::at,
            ByteBufCodecs.VAR_INT, ShipGuns::mask, ShipGuns::new);

    @Override
    public Type<ShipGuns> type() {
        return TYPE;
    }
}
