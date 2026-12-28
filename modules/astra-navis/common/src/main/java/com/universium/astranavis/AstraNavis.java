package com.universium.astranavis;

import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.api.Windows;
import com.universium.astrafabrica.drill.Drill;
import com.universium.astrafabrica.api.Movers;
import com.universium.astranavis.drill.AssemblyDrill;
import com.universium.astranavis.ship.Shipyard;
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
        Windows.reachable(Shipyard::reaches);
        Windows.measured(Shipyard::reading);
        // A movement set off aboard would lose its way when the ship is set down.
        Movers.rule((level, owner, places) -> level.dimension() == Content.SHIPYARD ? "aboard" : null);
        // The air of ships is breathed and warm like any other that Astra Fabrica knows of.
        Breathing.supply((level, at, ball) -> Shipyard.of(level.getServer()).air(level, at, ball));
    }
}
