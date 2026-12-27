package com.universium.astranavis.ship;

import com.universium.astranavis.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A player uses a block of a flying ship: the entity of the ship and the place of the block in its grid. */
public record ShipUse(int entity, BlockPos at) implements CustomPacketPayload {
    public static final Type<ShipUse> TYPE = new Type<>(Content.id("ship_use"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShipUse> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ShipUse::entity,
            BlockPos.STREAM_CODEC, ShipUse::at, ShipUse::new);

    @Override
    public Type<ShipUse> type() {
        return TYPE;
    }
}
