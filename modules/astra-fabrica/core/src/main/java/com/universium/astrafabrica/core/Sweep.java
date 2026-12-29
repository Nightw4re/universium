package com.universium.astrafabrica.core;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The cells a block goes through when it turns about a hinge, seen along the axis. The hinge is in the middle of cell
 * (0, 0); a turn goes from the first coordinate towards the second.
 */
public final class Sweep {
    /**
     * Half of the side of the square that is swept. Smaller than a block, so that corners brushing a frame or the wall
     * beside the hinge do not count.
     */
    private static final double HALF = 0.35;
    private static final double EPSILON = 1.0E-6;
    /** How far a corner may move between two looks. */
    private static final double STEP = 0.05;

    public record Cell(int u, int w) {
    }

    private Sweep() {
    }

    /** Where a cell is after so many quarter turns. */
    public static Cell turned(Cell cell, int quarters) {
        Cell at = cell;
        for (int i = 0; i < Math.floorMod(quarters, 4); i++) {
            at = new Cell(-at.w(), at.u());
        }
        return at;
    }

    /** All cells the block of a cell passes through on the way, its first and last one among them. */
    public static Set<Cell> path(Cell from, int quarters) {
        double turn = quarters * Math.PI / 2;
        double radius = Math.hypot(Math.abs(from.u()) + HALF, Math.abs(from.w()) + HALF);
        int looks = (int) Math.ceil(Math.abs(turn) * radius / STEP) + 1;
        Set<Cell> cells = new LinkedHashSet<>();
        for (int i = 0; i <= looks; i++) {
            look(from, turn * i / looks, cells);
        }
        return cells;
    }

    private static void look(Cell from, double angle, Set<Cell> cells) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double u = from.u() * cos - from.w() * sin;
        double w = from.u() * sin + from.w() * cos;
        // The turned square reaches this far along both axes.
        double reach = HALF * (Math.abs(cos) + Math.abs(sin));
        for (int i = (int) Math.floor(u - reach + 0.5); i <= (int) Math.floor(u + reach + 0.5); i++) {
            for (int j = (int) Math.floor(w - reach + 0.5); j <= (int) Math.floor(w + reach + 0.5); j++) {
                // Apart on an axis of the grid, or on one of the square's own?
                double du = i - u;
                double dw = j - w;
                double cell = 0.5 * (Math.abs(cos) + Math.abs(sin));
                if (Math.abs(du) < 0.5 + reach - EPSILON && Math.abs(dw) < 0.5 + reach - EPSILON
                        && Math.abs(du * cos + dw * sin) < HALF + cell - EPSILON
                        && Math.abs(dw * cos - du * sin) < HALF + cell - EPSILON) {
                    cells.add(new Cell(i, j));
                }
            }
        }
    }
}
