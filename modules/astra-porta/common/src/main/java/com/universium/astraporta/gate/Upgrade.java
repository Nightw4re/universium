package com.universium.astraporta.gate;

/** What fits into a slot of a Core. */
public enum Upgrade {
    CAPACITOR_BASIC("capacitor_basic", 100_000_000L),
    CAPACITOR_ADVANCED("capacitor_advanced", 1_000_000_000L),
    CAPACITOR_ELITE("capacitor_elite", 10_000_000_000L),
    CAPACITOR_ULTIMATE("capacitor_ultimate", 100_000_000_000L),
    CAPACITOR_SINGULAR("capacitor_singular", 1_000_000_000_000L),
    /** FE per tick on top of the base input. */
    INPUT("input_upgrade", 10_000_000L),
    /** Percent of the cost saved. */
    EFFICIENCY("efficiency_upgrade", 10),
    SHIELD_MODULE("shield_module", 0),
    SHIELD_CAPACITOR("shield_capacitor", 50_000_000L),
    SCANNER("destination_scanner", 0),
    /** Blocks of wireless range on top of the base range. */
    RANGE("range_upgrade", 32),
    /** The owner and members reach the gate with a tablet from anywhere, other dimensions included. */
    WIRELESS("wireless_module", 0),
    /** Records refused requests and incoming connections. */
    SECURITY("security_module", 0),
    /** Lets machines dial and close through the Portal Interface. */
    AUTOMATION("automation_module", 0),
    /** Shows the destination in the opening, where a mod that can draw it is installed. */
    VISION("vision_module", 0),
    /** The Dialing Console offers the last destinations dialed again. */
    MEMORY("memory_module", 0),
    /**
     * The gate gathers energy by itself, as much a second as the server sets. Only gates of the world come with one;
     * it has no recipe.
     */
    ZERO_POINT("zero_point_module", 0);

    public final String id;
    public final long value;

    Upgrade(String id, long value) {
        this.id = id;
        this.value = value;
    }

    public boolean capacitor() {
        return name().startsWith("CAPACITOR");
    }

    public static Upgrade byId(String id) {
        for (Upgrade upgrade : values()) {
            if (upgrade.id.equals(id)) {
                return upgrade;
            }
        }
        return null;
    }
}
