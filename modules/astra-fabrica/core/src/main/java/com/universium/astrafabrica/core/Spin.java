package com.universium.astrafabrica.core;

/**
 * The angle of a constant rotation, in turns, from the ticks since it started. It gets up to speed over {@link #RAMP}
 * ticks, runs steadily and, once told to stop, slows down over as long so as to end exactly on a full turn.
 */
public final class Spin {
    /** Ticks of getting up to speed and of slowing down. */
    public static final int RAMP = 20;
    /** No stop asked. */
    public static final long RUNNING = -1;

    private Spin() {
    }

    /** The full turns it makes when told to stop after so many ticks. A stop on the way up waits for the speed. */
    private static long turns(long stop, int period) {
        return Math.floorDiv(Math.max(stop, RAMP) + period - 1, period);
    }

    /** The tick it starts to slow down at, when told to stop after so many. */
    public static long brakes(long stop, int period) {
        return turns(stop, period) * period;
    }

    /** The tick it stands at. */
    public static long ends(long stop, int period) {
        return brakes(stop, period) + RAMP;
    }

    /** The turns made after so many ticks, of so many ticks a turn; {@code stop} as asked, or {@link #RUNNING}. */
    public static double angle(double ticks, long stop, int period) {
        double time = Math.max(0, ticks);
        if (stop != RUNNING && time > brakes(stop, period)) {
            double left = Math.max(0, ends(stop, period) - time);
            return turns(stop, period) - left * left / (2.0 * RAMP * period);
        }
        return time < RAMP ? time * time / (2.0 * RAMP * period) : (time - RAMP / 2.0) / period;
    }
}
