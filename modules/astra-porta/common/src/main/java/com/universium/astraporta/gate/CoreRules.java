package com.universium.astraporta.gate;

import com.universium.astraporta.AstraPorta;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/**
 * What happens to Cores where the specification was not settled; the owner approved these, and each is decided here
 * alone: a Core of the world works only in its own dimension, a mined Core always drops whatever the tool, and the
 * item of a player's Core is destroyed by nothing but the void.
 */
public final class CoreRules {
    private CoreRules() {
    }

    /**
     * Why a Core of this gate is useless at that place, or null: "foreign" outside its dimension, "fixed" away from its
     * place where the server does not let Cores of the world move.
     */
    public static @Nullable String refusal(GateRecord record, String dimension, BlockPos pos) {
        if (record.kind() != GateRecord.Kind.GENERATED || record.blueprint() == null) {
            return null;
        }
        GateRecord.Place home = record.blueprint().home();
        if (!home.dimension().equals(dimension)) {
            return "foreign";
        }
        return AstraPorta.settings().generatedCoreMovable() || home.pos().equals(pos) ? null : "fixed";
    }

    /** Whether the dropped item of this gate's Core survives fire, explosions and time. */
    public static boolean itemEndures(GateRecord record) {
        return record == null || record.kind() == GateRecord.Kind.PLAYER;
    }
}
