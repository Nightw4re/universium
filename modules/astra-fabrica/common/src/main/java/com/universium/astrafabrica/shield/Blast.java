package com.universium.astrafabrica.shield;

import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** What the loaders' explosion hooks ask. */
public final class Blast {
    private Blast() {
    }

    /** Takes out of the blocks of a blast what shields keep it off. */
    public static void blocks(ServerLevel level, Vec3 centre, List<BlockPos> blocks) {
        List<BlockPos> real = blocks.stream().filter(pos -> !level.getBlockState(pos).isAir()).toList();
        Set<BlockPos> spared = ShieldBlock.spared(level, centre, real, Vec3::atCenterOf, pos -> 1);
        // Air behind a shield gets no fire either.
        spared.addAll(ShieldBlock.spared(level, centre,
                blocks.stream().filter(pos -> level.getBlockState(pos).isAir()).toList(), Vec3::atCenterOf, pos -> 0));
        blocks.removeIf(spared::contains);
    }

    public static boolean spares(ServerLevel level, Vec3 centre, Entity entity) {
        return !ShieldBlock.spared(level, centre, List.of(entity), one -> one.getBoundingBox().getCenter(), one -> 4)
                .isEmpty();
    }
}
