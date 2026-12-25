package com.universium.astraporta.gate;

/**
 * What happens to Cores where the specification was not settled; the owner approved these, and each is decided here
 * alone: a Core of the world works only in its own dimension, a mined Core always drops whatever the tool, and the
 * item of a player's Core is destroyed by nothing but the void.
 */
public final class CoreRules {
    private CoreRules() {
    }

    /** Whether a Core of this gate is useless in that dimension. */
    public static boolean foreign(GateRecord record, String dimension) {
        return record.kind() == GateRecord.Kind.GENERATED && record.blueprint() != null
                && !record.blueprint().home().dimension().equals(dimension);
    }

    /** Whether the dropped item of this gate's Core survives fire, explosions and time. */
    public static boolean itemEndures(GateRecord record) {
        return record == null || record.kind() == GateRecord.Kind.PLAYER;
    }
}
