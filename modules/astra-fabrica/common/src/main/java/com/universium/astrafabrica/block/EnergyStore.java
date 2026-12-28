package com.universium.astrafabrica.block;

/** A block entity cables put energy into; each loader wraps it in its own kind of port. */
public interface EnergyStore {
    long stored();

    long capacity();

    /** A generator: cables draw from it and put nothing in. Every other store only takes. */
    default boolean isSource() {
        return false;
    }

    void store(long energy);

    /** Takes in as much of the amount as there is room for and tells how much that was. */
    default long insert(long amount) {
        long taken = Math.clamp(amount, 0, capacity() - stored());
        if (taken > 0) {
            store(stored() + taken);
        }
        return taken;
    }

    /** Gives out as much of the amount as is kept and tells how much that was. */
    default long draw(long amount) {
        long given = Math.clamp(amount, 0, stored());
        if (given > 0) {
            store(stored() - given);
        }
        return given;
    }
}
