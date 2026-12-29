package com.universium.astrafabrica.block;

import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

/** A block entity cables put energy into; each loader wraps it in its own kind of port. */
public interface EnergyStore {
    long stored();

    long capacity();

    /** Whether cables may put energy in through a side; no side when none is named. */
    default boolean accepts(@Nullable Direction side) {
        return true;
    }

    /** Whether cables may draw from a side. */
    default boolean gives(@Nullable Direction side) {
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
