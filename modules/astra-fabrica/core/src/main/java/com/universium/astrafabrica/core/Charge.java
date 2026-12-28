package com.universium.astrafabrica.core;

/**
 * The charge of an energy shield: what it can take in before it goes down, and how fast it fills again. Cards of the two
 * kinds raise the one or the other.
 */
public final class Charge {
    private Charge() {
    }

    /**
     * The colour of a shield: light blue when its charge is full, white under a fifth of it, and between them the
     * shades between, as 0xRRGGBB.
     */
    public static int tint(long charge, long capacity) {
        try {
            return (int) Library.TINT.invokeExact(charge, capacity);
        } catch (Throwable e) {
            throw Library.failed(e);
        }
    }

    /** A base value and what a number of cards add to it. */
    public static long raised(long base, long perCard, int cards) {
        try {
            return (long) Library.RAISED.invokeExact(base, perCard, cards);
        } catch (Throwable e) {
            throw Library.failed(e);
        }
    }

    /**
     * What goes into a charge this tick: as fast as the shield fills, as much as is missing, and no more of the energy
     * than is left above what standing needs.
     */
    public static long filled(long charge, long capacity, long rate, long energy, long reserve) {
        try {
            return (long) Library.FILLED.invokeExact(charge, capacity, rate, energy, reserve);
        } catch (Throwable e) {
            throw Library.failed(e);
        }
    }
}
