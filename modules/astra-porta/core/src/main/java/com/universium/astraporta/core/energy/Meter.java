package com.universium.astraporta.core.energy;

/** Spreads an amount over equal steps without losing the remainder of the division. */
public final class Meter {
    private long rest;

    /** The share of this step of {@code amount} times {@code numerator} over {@code denominator}. */
    public long step(long amount, long numerator, long denominator) {
        long total = Math.addExact(rest, saturatedMultiply(amount, numerator));
        rest = total % denominator;
        return total / denominator;
    }

    public static long saturatedMultiply(long a, long b) {
        long high = Math.multiplyHigh(a, b);
        long low = a * b;
        // Leave room for the remainder that step() adds.
        return high != 0 || low < 0 || low > Long.MAX_VALUE / 2 ? Long.MAX_VALUE / 2 : low;
    }
}
