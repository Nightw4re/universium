package com.universium.astranavis.ship;

import com.universium.astranavis.Content;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The blocks of a ship, sent to a player who starts seeing it, to be drawn. */
public record ShipBlocks(int entity, List<Part> parts) implements CustomPacketPayload {
    /** A block where it is from the helm, turned as it is with the front of the ship to the south. */
    public record Part(BlockPos at, BlockState state) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Part> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Part::at, ByteBufCodecs.idMapper(Block::stateById, Block::getId), Part::state,
                Part::new);
    }

    public static final Type<ShipBlocks> TYPE = new Type<>(Content.id("ship_blocks"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShipBlocks> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ShipBlocks::entity,
            Part.CODEC.apply(ByteBufCodecs.list(Shipyard.MOST_BLOCKS)), ShipBlocks::parts, ShipBlocks::new);

    @Override
    public Type<ShipBlocks> type() {
        return TYPE;
    }
}
