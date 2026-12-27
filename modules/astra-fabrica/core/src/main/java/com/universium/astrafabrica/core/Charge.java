package com.universium.astrafabrica.core;

/**
 * The charge of an energy shield: what it can take in before it goes down, and how fast it fills again. Cards of the two
 * kinds raise the one or the other.
 */
public final class Charge {
    private Charge() {
    }

    /** A base value and what a number of cards add to it. */
    public static long raised(long base, long perCard, int cards) {
        return base + perCard * cards;
    }

    /**
     * What goes into a charge this tick: as fast as the shield fills, as much as is missing, and no more of the energy
     * than is left above what standing needs.
     */
    public static long filled(long charge, long capacity, long rate, long energy, long reserve) {
        return Math.max(0, Math.min(Math.min(rate, capacity - charge), energy - reserve));
    }
}
