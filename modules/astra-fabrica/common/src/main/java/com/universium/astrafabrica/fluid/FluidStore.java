package com.universium.astrafabrica.fluid;

/** A block entity with tanks; each loader wraps them in its own kind of port. */
public interface FluidStore {
    Tanks tanks();
}
