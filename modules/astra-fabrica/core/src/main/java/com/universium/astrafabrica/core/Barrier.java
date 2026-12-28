package com.universium.astrafabrica.core;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.util.List;
import java.util.Set;

import static java.lang.foreign.ValueLayout.JAVA_DOUBLE;

/** Where a shot meets the shield of an emitter. Shields that overlap are one: only the surface around both counts. */
public final class Barrier {
    private Barrier() {
    }

    /** A ball about the middle of an emitter. */
    public record Ball(double x, double y, double z, double radius) {
        private void into(double[] balls, int place) {
            balls[4 * place] = x;
            balls[4 * place + 1] = y;
            balls[4 * place + 2] = z;
            balls[4 * place + 3] = radius;
        }
    }

    /**
     * How far along a way it first enters a shape made of whole cubes, or -1. The shape is exactly its cells: what is
     * not among them stays open. Going towards {@code emitter} is coming in, which {@code in} stops; going from it is
     * stopped by {@code out}.
     */
    public static double entering(Set<Edges.Cell> shape, double[] emitter, double[] from, double[] to, boolean in,
                                  boolean out) {
        double length = Math.sqrt(Math.pow(to[0] - from[0], 2) + Math.pow(to[1] - from[1], 2)
                + Math.pow(to[2] - from[2], 2));
        int steps = Math.max(1, (int) Math.ceil(length / 0.2));
        boolean inside = shape.contains(cell(from[0], from[1], from[2]));
        for (int i = 1; i <= steps; i++) {
            double along = (double) i / steps;
            double[] at = new double[3];
            double towards = 0;
            for (int axis = 0; axis < 3; axis++) {
                at[axis] = from[axis] + (to[axis] - from[axis]) * along;
                towards += (to[axis] - from[axis]) * (emitter[axis] - at[axis]);
            }
            boolean now = shape.contains(cell(at[0], at[1], at[2]));
            if (now && !inside && (towards > 0 ? in : out)) {
                return (double) (i - 1) / steps;
            }
            inside = now;
        }
        return -1;
    }

    private static Edges.Cell cell(double x, double y, double z) {
        return new Edges.Cell((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
    }

    /**
     * How far along the way from one point to another it first crosses the surface of {@code own} where none of the
     * {@code others} covers it, from 0 to 1; -1 where it does not. {@code in} stops what comes from outside,
     * {@code out} what leaves.
     */
    public static double crossing(Ball own, List<Ball> others, double[] from, double[] to, boolean in, boolean out) {
        double[] balls = new double[4 * (others.size() + 1)];
        own.into(balls, 0);
        for (int i = 0; i < others.size(); i++) {
            others.get(i).into(balls, i + 1);
        }
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment way = arena.allocateFrom(JAVA_DOUBLE, from[0], from[1], from[2], to[0], to[1], to[2]);
            return (double) Library.CROSSING.invokeExact(way, arena.allocateFrom(JAVA_DOUBLE, balls), others.size() + 1,
                    (byte) (in ? 1 : 0), (byte) (out ? 1 : 0));
        } catch (Throwable e) {
            throw Library.failed(e);
        }
    }
}
