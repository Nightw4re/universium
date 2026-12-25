package com.universium.astraporta.gate;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Settings;
import com.universium.astraporta.core.geometry.ScanResult;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** What the server's settings forbid players to do with gates the world made. */
public final class GeneratedRules {
    private GeneratedRules() {
    }

    /** Whether a player may not break this gate block. */
    public static boolean unbreakable(ServerLevel level, BlockPos pos, boolean core) {
        Settings settings = AstraPorta.settings();
        // Gates that may not be edited keep their frame, nodes and interfaces; the Core may still be taken along.
        return !(settings.generatedBreakable() && (core || settings.generatedEditable())) && belongs(level, pos);
    }

    /** Whether the look of this gate block may not be changed. */
    public static boolean unchangeable(ServerLevel level, BlockPos pos) {
        return !AstraPorta.settings().generatedEditable() && belongs(level, pos);
    }

    /** Whether the block is part of a gate of the world, as it stands now or as the world made it. */
    private static boolean belongs(ServerLevel level, BlockPos pos) {
        String dimension = level.dimension().identifier().toString();
        int span = AstraPorta.settings().limits().span();
        for (GateRecord record : GateRegistry.get(level.getServer()).all()) {
            if (record.kind() != GateRecord.Kind.GENERATED || record.state() != GateRecord.State.PLACED
                    || !record.dimension().equals(dimension) || !record.pos().closerThan(pos, span * 2.0)) {
                continue;
            }
            Blueprint plan = record.blueprint();
            if (plan != null && plan.home().pos().equals(record.pos())
                    && plan.parts().stream().anyMatch(p -> p.kind() != '.' && plan.at(p).equals(pos))) {
                return true;
            }
            ScanResult scan = Gates.scan(level, record.pos());
            if (scan.shape() != null && (scan.shape().blocks().contains(Gates.pos(pos))
                    || scan.shape().nodes().contains(Gates.pos(pos))
                    || scan.shape().interfaces().contains(Gates.pos(pos))
                    || scan.shape().core().equals(Gates.pos(pos)))) {
                return true;
            }
        }
        return false;
    }
}
