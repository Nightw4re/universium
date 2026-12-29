package com.universium.astrafabrica.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SweepTest {
    private static Sweep.Cell at(int u, int w) {
        return new Sweep.Cell(u, w);
    }

    private static Set<Sweep.Cell> wing(int width, int quarters) {
        Set<Sweep.Cell> cells = new HashSet<>();
        for (int i = 0; i < width; i++) {
            cells.addAll(Sweep.path(at(i, 0), quarters));
        }
        return cells;
    }

    @Test
    void quarterTurnsGoFromTheFirstAxisToTheSecond() {
        assertEquals(at(0, 2), Sweep.turned(at(2, 0), 1));
        assertEquals(at(-2, 0), Sweep.turned(at(2, 0), 2));
        assertEquals(at(0, -2), Sweep.turned(at(2, 0), -1));
    }

    @Test
    void aWingInItsFrameTouchesNeitherSide() {
        for (int width = 1; width <= 6; width++) {
            Set<Sweep.Cell> cells = wing(width, 1);
            assertFalse(cells.contains(at(-1, 0)), "the wall beside the hinge, width " + width);
            assertFalse(cells.contains(at(width, 0)), "the frame at the free end, width " + width);
            assertTrue(cells.contains(at(0, width - 1)), "where it ends, width " + width);
        }
    }

    @Test
    void theArcIsSwept() {
        assertTrue(wing(3, 1).contains(at(1, 1)));
        assertFalse(wing(3, 1).contains(at(3, 2)), "outside the arc");
        assertFalse(wing(3, 1).contains(at(1, -1)), "on the other side");
        assertTrue(wing(3, 2).contains(at(-2, 0)));
        assertTrue(wing(3, -1).contains(at(1, -1)));
    }

    @Test
    void theHingeBlockStaysInItsCell() {
        assertEquals(Set.of(at(0, 0)), Sweep.path(at(0, 0), 2));
    }
}
