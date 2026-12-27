package com.universium.astrafabrica.camo;

import com.universium.astrafabrica.Content;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** All the disguised places of the dimension a player is in; it takes the place of what was told before. */
public record CamoLooks(List<Place> places) implements CustomPacketPayload {
    /** A disguised block: where it is, which block it is and what it looks like. */
    public record Place(long pos, BlockState on, BlockState look) {
        private static final StreamCodec<RegistryFriendlyByteBuf, BlockState> STATE =
                ByteBufCodecs.<BlockState>idMapper(Block.BLOCK_STATE_REGISTRY::byIdOrThrow,
                        Block.BLOCK_STATE_REGISTRY::getIdOrThrow).cast();
        static final StreamCodec<RegistryFriendlyByteBuf, Place> CODEC = StreamCodec.composite(
                ByteBufCodecs.LONG, Place::pos, STATE, Place::on, STATE, Place::look, Place::new);
    }

    public static final Type<CamoLooks> TYPE = new Type<>(Content.id("camouflage"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CamoLooks> CODEC =
            Place.CODEC.apply(ByteBufCodecs.list()).map(CamoLooks::new, CamoLooks::places);

    @Override
    public Type<CamoLooks> type() {
        return TYPE;
    }
}
