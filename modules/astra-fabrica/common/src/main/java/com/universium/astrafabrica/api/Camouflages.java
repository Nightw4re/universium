package com.universium.astrafabrica.api;

import com.universium.astrafabrica.camo.Camouflage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * For other mods. To let players disguise a block, put it into the block tag {@code astrafabrica:camouflage}; nothing
 * else is needed. These are for a mod that changes looks itself, or that locks some of them.
 */
public final class Camouflages {
    private Camouflages() {
    }

    public static @Nullable BlockState look(ServerLevel level, BlockPos pos) {
        return Camouflage.look(level, pos);
    }

    /** Gives a block of the tag a look, or with null its own back. */
    public static boolean set(ServerLevel level, BlockPos pos, @Nullable BlockState look) {
        return Camouflage.set(level, pos, look);
    }

    /** A say in whether a player may change a look; every rule has to allow it. */
    public static void rule(Camouflage.Rule rule) {
        Camouflage.rule(rule);
    }
}
