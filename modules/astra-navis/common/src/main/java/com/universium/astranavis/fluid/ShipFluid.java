package com.universium.astranavis.fluid;

/** The mod's own fluids, f06 to f08 of the assignment. */
public enum ShipFluid {
    LIFT_FLUID("lift_fluid"),
    PHASE_COOLANT("phase_coolant"),
    VOID_CONDENSATE("void_condensate");

    public final String id;

    ShipFluid(String id) {
        this.id = id;
    }
}
