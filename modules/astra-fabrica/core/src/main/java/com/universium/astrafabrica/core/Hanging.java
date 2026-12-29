package com.universium.astrafabrica.core;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

/** Which picked places hang loose: not reached from a place that is held, going face to face over picked ones. */
public final class Hanging {
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private Hanging() {
    }

    public static Set<Edges.Cell> loose(Set<Edges.Cell> picked, Predicate<Edges.Cell> held) {
        Set<Edges.Cell> loose = new HashSet<>(picked);
        var next = new ArrayDeque<Edges.Cell>();
        picked.stream().filter(held).forEach(next::add);
        next.forEach(loose::remove);
        while (!next.isEmpty()) {
            Edges.Cell at = next.poll();
            for (int[] side : SIDES) {
                Edges.Cell other = new Edges.Cell(at.x() + side[0], at.y() + side[1], at.z() + side[2]);
                if (loose.remove(other)) {
                    next.add(other);
                }
            }
        }
        return loose;
    }
}
