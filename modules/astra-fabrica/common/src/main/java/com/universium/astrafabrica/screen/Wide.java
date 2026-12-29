package com.universium.astrafabrica.screen;

/** A number too large for one data slot of a menu, which carries 16 bits, as two of them. */
public final class Wide {
    private static final int BITS = 15;

    private Wide() {
    }

    public static int low(long value) {
        return (int) (Math.clamp(value, 0, (1L << 2 * BITS) - 1) & (1 << BITS) - 1);
    }

    public static int high(long value) {
        return (int) (Math.clamp(value, 0, (1L << 2 * BITS) - 1) >> BITS);
    }

    public static long join(int low, int high) {
        return (long) high << BITS | low;
    }
}
