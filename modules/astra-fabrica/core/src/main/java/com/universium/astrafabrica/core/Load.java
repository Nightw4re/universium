package com.universium.astrafabrica.core;

/**
 * What a shield spends, in FE. Standing, it pays for each block it makes each tick. Stopping costs more the more the
 * stopped thing would have destroyed.
 */
public final class Load {
    private Load() {
    }

    /** The blocks of the surface of a ball. */
    public static long surface(double radius) {
        return Math.round(4 * Math.PI * radius * radius);
    }

    /** A number of blocks held for a number of ticks. */
    public static long passive(long blocks, int ticks, double perBlock) {
        return (long) Math.ceil(blocks * ticks * perBlock);
    }

    /** A fireball caught before it went off: it grows with the space its blast would have filled. */
    public static long fireball(int power, double perBlock) {
        return (long) Math.ceil(perBlock * power * power * power);
    }

    /** An arrow, by the damage it was shot with; a plain one has 2. */
    public static long arrow(double damage) {
        return (long) Math.ceil(50 * damage);
    }
}
