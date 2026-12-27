package com.universium.astrafabrica.core;

/**
 * The charge of an energy shield: what it can take in before it goes down, and how fast it fills again. Cards of the two
 * kinds raise the one or the other.
 */
public final class Charge {
    private Charge() {
    }

    private static final int LOW_BLUE = 0x58C4FF;
    private static final double LOW = 0.2;

    /**
     * The colour of a shield: light blue when its charge is full, white under a fifth of it, and between them the
     * shades between, as 0xRRGGBB.
     */
    public static int tint(long charge, long capacity) {
        double full = capacity <= 0 ? 0 : (double) charge / capacity;
        double blue = Math.clamp((full - LOW) / (1 - LOW), 0, 1);
        int tint = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int part = LOW_BLUE >> shift & 0xFF;
            tint |= (int) Math.round(255 + (part - 255) * blue) << shift;
        }
        return tint;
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
