package com.universium.astraporta.ui;

import com.universium.astraporta.core.geometry.GateShape;
import com.universium.astraporta.core.geometry.Pos;
import com.universium.astraporta.core.geometry.Vec;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.Gates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Marks for the holder of a tablet, and nobody else, the gate the tablet would open on. */
public final class TabletHighlight {
    private static final DustParticleOptions MARK = new DustParticleOptions(0x5ADCFF, 1.5F);
    private static final double SIGHT = 96;
    private static final int MOST_BLOCKS = 64;

    private TabletHighlight() {
    }

    /** Sparks along both faces of the ring, to be called a few times a second. */
    public static void show(ServerPlayer player) {
        ServerLevel level = player.level();
        GateRecord gate = GateControl.tabletTarget(player);
        if (gate == null || !gate.dimension().equals(level.dimension().identifier().toString())
                || gate.pos().distSqr(player.blockPosition()) > SIGHT * SIGHT || !level.isLoaded(gate.pos())) {
            return;
        }
        GateShape shape = Gates.scan(level, gate.pos()).shape();
        if (shape == null) {
            return;
        }
        Vec normal = shape.plane().vec(0, 0, 1).scale(0.65);
        // A large ring is marked at every few blocks.
        int step = Math.max(1, (shape.blocks().size() + MOST_BLOCKS - 1) / MOST_BLOCKS);
        for (int i = 0; i < shape.blocks().size(); i += step) {
            Pos pos = shape.blocks().get(i);
            BlockPos at = Gates.block(pos);
            for (int side = -1; side <= 1; side += 2) {
                level.sendParticles(player, MARK, true, true, at.getX() + 0.5 + side * normal.x(),
                        at.getY() + 0.5 + side * normal.y(), at.getZ() + 0.5 + side * normal.z(), 1, 0, 0, 0, 0);
            }
        }
    }
}
