package com.universium.astrafabrica.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The outline of a shape made of whole cubes: only where its surface turns, straight runs joined into one. */
public final class Edges {
    private Edges() {
    }

    public record Cell(int x, int y, int z) {
    }

    /** A run of edges from a corner of the grid along an axis (0 x, 1 y, 2 z). */
    public record Edge(int x, int y, int z, int axis, int length) {
    }

    public static List<Edge> of(Collection<Cell> cells) {
        Set<Cell> shape = new HashSet<>(cells);
        Set<Edge> units = new HashSet<>();
        for (Cell cell : shape) {
            for (int axis = 0; axis < 3; axis++) {
                for (int a = 0; a < 2; a++) {
                    for (int b = 0; b < 2; b++) {
                        int x = cell.x() + (axis == 0 ? 0 : a);
                        int y = cell.y() + (axis == 1 ? 0 : axis == 0 ? a : b);
                        int z = cell.z() + (axis == 2 ? 0 : b);
                        if (drawn(shape, x, y, z, axis)) {
                            units.add(new Edge(x, y, z, axis, 1));
                        }
                    }
                }
            }
        }
        List<Edge> sorted = new ArrayList<>(units);
        // By axis, then by the line, then along it, so that a run follows on itself.
        sorted.sort(Comparator.<Edge>comparingInt(Edge::axis)
                .thenComparingInt(e -> e.axis() == 0 ? e.y() : e.x())
                .thenComparingInt(e -> e.axis() == 2 ? e.y() : e.z())
                .thenComparingInt(e -> e.axis() == 0 ? e.x() : e.axis() == 1 ? e.y() : e.z()));
        List<Edge> runs = new ArrayList<>();
        for (Edge next : sorted) {
            Edge last = runs.isEmpty() ? null : runs.getLast();
            if (last != null && last.axis() == next.axis()
                    && last.x() + (last.axis() == 0 ? last.length() : 0) == next.x()
                    && last.y() + (last.axis() == 1 ? last.length() : 0) == next.y()
                    && last.z() + (last.axis() == 2 ? last.length() : 0) == next.z()) {
                runs.set(runs.size() - 1, new Edge(last.x(), last.y(), last.z(), last.axis(), last.length() + 1));
            } else {
                runs.add(next);
            }
        }
        return runs;
    }

    /** Of the four cubes about an edge: one or three in the shape, or two that only meet along it. */
    private static boolean drawn(Set<Cell> shape, int x, int y, int z, int axis) {
        boolean[] in = new boolean[4];
        int count = 0;
        for (int i = 0; i < 4; i++) {
            int a = (i & 1) - 1;
            int b = (i >> 1) - 1;
            in[i] = shape.contains(new Cell(x + (axis == 0 ? 0 : a), y + (axis == 1 ? 0 : axis == 0 ? a : b),
                    z + (axis == 2 ? 0 : b)));
            count += in[i] ? 1 : 0;
        }
        return count == 1 || count == 3 || count == 2 && in[0] == in[3];
    }
}
