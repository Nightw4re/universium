package com.universium.astranavis.ship;

import com.universium.astranavis.Content;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The blocks of a ship, sent to a player who starts seeing it, to be drawn. A big ship comes in several of these, in
 * order: {@code from} is where this one's blocks go among the {@code total} of the ship.
 */
public record ShipBlocks(int entity, int from, int total, List<Part> parts) implements CustomPacketPayload {
    /** The most blocks in one message, which keeps it well under the size a server may send. */
    private static final int PIECE = 32_768;

    /** Tells that blocks are gone from a ship. */
    public static ShipBlocks gone(int entity, List<Part> parts) {
        return new ShipBlocks(entity, -1, 0, parts);
    }

    /** Tells that blocks of a ship are now other ones, like a door that was opened. */
    public static ShipBlocks changed(int entity, List<Part> parts) {
        return new ShipBlocks(entity, -2, 0, parts);
    }

    public static List<ShipBlocks> pieces(int entity, List<Part> parts) {
        List<ShipBlocks> pieces = new ArrayList<>();
        for (int from = 0; from < parts.size(); from += PIECE) {
            pieces.add(new ShipBlocks(entity, from, parts.size(),
                    parts.subList(from, Math.min(parts.size(), from + PIECE))));
        }
        return pieces;
    }

    /** A block where it is from the helm, turned as it is with the front of the ship to the south. */
    public record Part(BlockPos at, BlockState state, BlockState look) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Part> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Part::at, ByteBufCodecs.idMapper(Block::stateById, Block::getId), Part::state,
                ByteBufCodecs.idMapper(Block::stateById, Block::getId), Part::look, Part::new);

        /** A block that looks like itself. */
        public Part(BlockPos at, BlockState state) {
            this(at, state, state);
        }
    }

    public static final Type<ShipBlocks> TYPE = new Type<>(Content.id("ship_blocks"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShipBlocks> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ShipBlocks::entity,
            ByteBufCodecs.INT, ShipBlocks::from,
            ByteBufCodecs.VAR_INT, ShipBlocks::total,
            Part.CODEC.apply(ByteBufCodecs.list(PIECE)), ShipBlocks::parts, ShipBlocks::new);

    @Override
    public Type<ShipBlocks> type() {
        return TYPE;
    }
}
