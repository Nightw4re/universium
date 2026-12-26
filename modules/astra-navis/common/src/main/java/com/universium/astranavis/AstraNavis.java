package com.universium.astranavis;

import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.drill.Drill;
import com.universium.astranavis.drill.AssemblyDrill;
import com.universium.astranavis.ship.Shipyard;

/** The part of the mod every mod loader shares. */
public final class AstraNavis {
    /** Saved in worlds, so it must not change once something is released. */
    public static final String MOD_ID = "astranavis";

    private AstraNavis() {
    }

    /** Called once by the mod loader. */
    public static void init() {
        Drill.joining = new AssemblyDrill();
        // The air of ships is breathed and warm like any other that Astra Fabrica knows of.
        Breathing.supply((level, at, ball) -> Shipyard.of(level.getServer()).air(level, at, ball));
    }
}
