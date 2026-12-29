package com.universium.astrafabrica.core;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Which air is closed in around a generator. */
public final class Rooms {
    private static final int[][] SIDES = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};

    /** Whether air can be in a cell. */
    @FunctionalInterface
    public interface Open {
        boolean test(int x, int y, int z);
    }

    public record Cell(int x, int y, int z) {
        private Cell beside(int[] side) {
            return new Cell(x + side[0], y + side[1], z + side[2]);
        }
    }

    private Rooms() {
    }

    /**
     * The room a generator at this place fills: the open cells reached from its sides, as long as they are closed in.
     * A side that leads out, past {@code limit} cells, gives nothing; the others still do. One generator holds no more
     * than its limit, however many rooms it touches.
     */
    public static List<Cell> sealed(int x, int y, int z, int limit, Open open) {
        Set<Cell> air = new LinkedHashSet<>();
        for (int[] side : SIDES) {
            Cell start = new Cell(x, y, z).beside(side);
            if (!air.contains(start)) {
                air.addAll(flood(start, limit, open));
            }
        }
        return air.size() > limit ? List.of() : List.copyOf(air);
    }

    /** The open cells that hang together by their faces from the start on; none when there are more than the limit. */
    private static Set<Cell> flood(Cell start, int limit, Open open) {
        if (limit <= 0 || !open.test(start.x, start.y, start.z)) {
            return Set.of();
        }
        Set<Cell> found = new LinkedHashSet<>();
        found.add(start);
        Deque<Cell> next = new ArrayDeque<>(found);
        while (!next.isEmpty()) {
            Cell from = next.remove();
            for (int[] side : SIDES) {
                Cell cell = from.beside(side);
                if (!found.contains(cell) && open.test(cell.x, cell.y, cell.z)) {
                    if (found.size() == limit) {
                        return Set.of();
                    }
                    found.add(cell);
                    next.add(cell);
                }
            }
        }
        return found;
    }
}
