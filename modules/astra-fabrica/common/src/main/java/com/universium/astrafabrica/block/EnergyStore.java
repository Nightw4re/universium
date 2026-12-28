package com.universium.astrafabrica.block;

/** A block entity cables put energy into; each loader wraps it in its own kind of port. */
public interface EnergyStore {
    long stored();

    long capacity();

    void store(long energy);

    /** Takes in as much of the amount as there is room for and tells how much that was. */
    default long insert(long amount) {
        long taken = Math.clamp(amount, 0, capacity() - stored());
        if (taken > 0) {
            store(stored() + taken);
        }
        return taken;
    }
}
