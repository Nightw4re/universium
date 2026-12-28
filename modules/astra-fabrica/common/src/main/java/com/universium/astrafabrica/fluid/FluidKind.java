package com.universium.astrafabrica.fluid;

/** The mod's own fluids, f01 to f05 of the assignment. */
public enum FluidKind {
    BRINE("brine", 0x9FD3C7),
    CRYOGEL("cryogel", 0x6FD6FF),
    DIELECTRIC_RESIN("dielectric_resin", 0xD98A2B),
    THERMAL_FLUX("thermal_flux", 0xF2571E),
    RESONANT_FLUID("resonant_fluid", 0xD9409C);

    public final String id;
    /** What the windows draw it with. */
    public final int colour;

    FluidKind(String id, int colour) {
        this.id = id;
        this.colour = colour;
    }
}
