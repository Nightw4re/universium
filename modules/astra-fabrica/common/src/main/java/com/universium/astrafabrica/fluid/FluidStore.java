package com.universium.astrafabrica.fluid;

import net.minecraft.core.Direction;

/** A block entity with tanks; each loader wraps them in its own kind of port. */
public interface FluidStore {
    Tanks tanks();

    /** Whether fluid may pass a side inwards or outwards. */
    default boolean lets(Direction side, boolean in) {
        return true;
    }
}
