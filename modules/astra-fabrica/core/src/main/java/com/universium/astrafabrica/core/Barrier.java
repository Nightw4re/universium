package com.universium.astrafabrica.core;

import java.util.List;

/** Where a shot meets the shield of an emitter. Shields that overlap are one: only the surface around both counts. */
public final class Barrier {
    private Barrier() {
    }

    /** A ball about the middle of an emitter. */
    public record Ball(double x, double y, double z, double radius) {
        boolean holds(double px, double py, double pz) {
            double dx = px - x;
            double dy = py - y;
            double dz = pz - z;
            return dx * dx + dy * dy + dz * dz <= radius * radius;
        }
    }

    /**
     * How far along the way from one point to another it first crosses the surface of {@code own} where none of the
     * {@code others} covers it, from 0 to 1; -1 where it does not. {@code in} stops what comes from outside,
     * {@code out} what leaves.
     */
    public static double crossing(Ball own, List<Ball> others, double[] from, double[] to, boolean in, boolean out) {
        double length = Math.sqrt(Math.pow(to[0] - from[0], 2) + Math.pow(to[1] - from[1], 2)
                + Math.pow(to[2] - from[2], 2));
        int steps = Math.max(1, (int) Math.ceil(length / 0.2));
        boolean inside = own.holds(from[0], from[1], from[2]);
        for (int i = 1; i <= steps; i++) {
            double along = (double) i / steps;
            double x = from[0] + (to[0] - from[0]) * along;
            double y = from[1] + (to[1] - from[1]) * along;
            double z = from[2] + (to[2] - from[2]) * along;
            boolean now = own.holds(x, y, z);
            if (now == inside) {
                continue;
            }
            // The point of the two that is outside this ball says whether another covers the surface here.
            double back = now ? (double) (i - 1) / steps : along;
            double ox = from[0] + (to[0] - from[0]) * back;
            double oy = from[1] + (to[1] - from[1]) * back;
            double oz = from[2] + (to[2] - from[2]) * back;
            if ((now ? in : out) && others.stream().noneMatch(ball -> ball.holds(ox, oy, oz))) {
                return (double) (i - 1) / steps;
            }
            inside = now;
        }
        return -1;
    }
}
