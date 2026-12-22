package com.universium.additum;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Real light from companions and worn pieces: invisible light blocks that exist only in this client's copy of the
 * world. The server never sees them, so mobs still spawn there and nothing can be left behind in a save.
 */
final class Lights {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** The light blocks this class put in, and how bright. */
    private static final Map<BlockPos, Integer> PLACED = new HashMap<>();
    private static final Map<BlockPos, Integer> WANTED = new HashMap<>();

    /** A new world has none of them. */
    static void forget() {
        PLACED.clear();
        WANTED.clear();
    }

    /** Asks for light here, for the tick that ends with {@link #apply}. */
    static void want(ClientLevel level, Vec3 at, int light) {
        if (light <= 0) return;
        BlockPos pos = BlockPos.containing(at.x, at.y, at.z);
        // Only air is ever replaced; inside a block or in water, try the block above.
        if (!free(level, pos)) pos = pos.above();
        if (free(level, pos)) WANTED.merge(pos, Math.min(15, light), Math::max);
    }

    private static boolean free(ClientLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || PLACED.containsKey(pos) && state.is(Blocks.LIGHT);
    }

    static void apply(ClientLevel level) {
        for (BlockPos pos : PLACED.keySet()) {
            if (!WANTED.containsKey(pos) && level.getBlockState(pos).is(Blocks.LIGHT)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
            }
        }
        WANTED.forEach((pos, light) -> {
            BlockState state = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, light);
            if (level.getBlockState(pos) != state) level.setBlock(pos, state, FLAGS);
        });
        PLACED.clear();
        PLACED.putAll(WANTED);
        WANTED.clear();
    }
}
