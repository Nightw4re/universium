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
        try {
            return (long) Library.SURFACE.invokeExact(radius);
        } catch (Throwable e) {
            throw Library.failed(e);
        }
    }

    /** A number of blocks held for a number of ticks. */
    public static long passive(long blocks, int ticks, double perBlock) {
        try {
            return (long) Library.PASSIVE.invokeExact(blocks, ticks, perBlock);
        } catch (Throwable e) {
            throw Library.failed(e);
        }
    }

    /** What a shot takes that hurts less by its blow than by what it brings: a wither skull, the least a fireball. */
    public static final long BURST = 500;
    /** What a shot of no known harm takes: a snowball, a gust. */
    public static final long TRIFLE = 100;

    /** A fireball caught before it went off: it grows with the space its blast would have filled. */
    public static long fireball(int power, double perBlock) {
        try {
            return (long) Library.FIREBALL.invokeExact(power, perBlock);
        } catch (Throwable e) {
            throw Library.failed(e);
        }
    }

    /** A bullet, by what it hurts. No bullet takes as much as any blast: the strongest takes less than a skull. */
    public static long bullet(double damage) {
        try {
            return (long) Library.BULLET.invokeExact(damage);
        } catch (Throwable e) {
            throw Library.failed(e);
        }
    }

    /** An arrow, by the damage it was shot with; a plain one has 2 and takes 300. */
    public static long arrow(double damage) {
        try {
            return (long) Library.ARROW.invokeExact(damage);
        } catch (Throwable e) {
            throw Library.failed(e);
        }
    }
}
