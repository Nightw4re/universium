package com.universium.astrafabrica.core;

/** What a piece of protective wear holds: air to breathe and energy to keep warm, and whether it stands a vacuum. */
public enum Suit {
    /** Ten minutes of air. */
    RESPIRATOR(12_000, 0, false),
    /** 120 kFE at 10 FE a tick in the cold. */
    THERMAL_MANTLE(0, 120_000, false),
    SHIELDED(12_000, 120_000, false),
    /** A suit that is not sealed yet: it protects from nothing. */
    FLIGHT(0, 0, false),
    /** Thirty minutes of air and warmth, in a vacuum too. */
    EXPEDITION(36_000, 360_000, true);

    /** FE a tick that warmth takes. */
    public static final int HEAT = 10;
    /** Ticks of air that a tick in good air puts back. */
    public static final int REFILL = 20;

    public final int air;
    public final int energy;
    public final boolean sealed;

    Suit(int air, int energy, boolean sealed) {
        this.air = air;
        this.energy = energy;
        this.sealed = sealed;
    }

    /** Whether it lets its wearer breathe where the air is bad, or where there is none at all. */
    public boolean breathes(int left, boolean vacuum) {
        return air > 0 && left > 0 && (sealed || !vacuum);
    }

    public boolean warms(int left) {
        return left >= HEAT;
    }

    /** The air after some ticks in good air. */
    public int refilled(int left, int ticks) {
        return (int) Math.min(air, left + (long) ticks * REFILL);
    }
}
