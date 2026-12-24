package com.universium.astraporta.ui;

import com.universium.astraporta.connection.Connections;
import com.universium.astraporta.connection.Session;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.GateRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** The destination scanner: what waits on the other side, around the Core of the destination. */
final class Scanner {
    private static final int RADIUS = 6;
    private static final int DEPTH = 8;

    private Scanner() {
    }

    static List<String> dangers(GateRegistry registry, Connections connections, Session session) {
        GateRecord destination = session.destination() == null ? null : registry.byId(session.destination());
        ServerLevel level = destination == null ? null : connections.level(destination);
        if (level == null || !level.isLoaded(destination.pos())) {
            return List.of("unknown");
        }
        boolean lava = false;
        boolean water = false;
        boolean fire = false;
        boolean ground = false;
        BlockPos core = destination.pos();
        for (BlockPos pos : BlockPos.betweenClosed(core.offset(-RADIUS, -DEPTH, -RADIUS),
                core.offset(RADIUS, RADIUS, RADIUS))) {
            if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            lava |= state.getFluidState().is(FluidTags.LAVA);
            water |= state.getFluidState().is(FluidTags.WATER);
            fire |= state.getBlock() instanceof BaseFireBlock;
            ground |= pos.getY() < core.getY() + 1 && state.isSolid();
        }
        List<String> dangers = new ArrayList<>();
        if (lava) {
            dangers.add("lava");
        }
        if (water) {
            dangers.add("water");
        }
        if (fire) {
            dangers.add("fire");
        }
        if (!ground) {
            dangers.add("fall");
        }
        if (core.getY() - DEPTH < level.getMinY()) {
            dangers.add("void");
        }
        if (!level.getEntities((net.minecraft.world.entity.Entity) null, new AABB(core).inflate(2 * RADIUS),
                e -> e instanceof Enemy).isEmpty()) {
            dangers.add("hostiles");
        }
        return dangers;
    }
}
