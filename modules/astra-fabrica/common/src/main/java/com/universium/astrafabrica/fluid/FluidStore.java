package com.universium.astrafabrica.fluid;

import net.minecraft.world.level.material.Fluid;
import net.minecraft.core.Direction;

/** A block entity with tanks; each loader wraps them in its own kind of port. */
public interface FluidStore {
    Tanks tanks();

    /** Whether a pipe may bring this fluid into this tank. */
    default boolean wants(int tank, Fluid fluid) {
        return true;
    }

    /** Whether fluid may pass a side inwards or outwards. */
    default boolean lets(Direction side, boolean in) {
        return true;
    }
}
