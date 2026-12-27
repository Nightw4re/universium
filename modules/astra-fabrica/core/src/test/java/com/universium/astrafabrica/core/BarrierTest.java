package com.universium.astrafabrica.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BarrierTest {
    private final Barrier.Ball ball = new Barrier.Ball(0, 0, 0, 4);

    private double cross(List<Barrier.Ball> others, double from, double to, boolean in, boolean out) {
        return Barrier.crossing(ball, others, new double[] {from, 0, 0}, new double[] {to, 0, 0}, in, out);
    }

    @Test
    void stopsOnlyTheWayItIsSet() {
        assertTrue(cross(List.of(), 6, 2, true, false) >= 0);
        assertEquals(-1, cross(List.of(), 2, 6, true, false));
        assertTrue(cross(List.of(), 2, 6, false, true) >= 0);
        assertEquals(-1, cross(List.of(), 6, 2, false, true));
        assertEquals(-1, cross(List.of(), 1, 2, true, true));
    }

    @Test
    void aShotThatPassesRightThroughIsStoppedWhereItEnters() {
        double along = cross(List.of(), 10, -10, true, false);
        assertTrue(along > 0.25 && along < 0.35, "" + along);
    }

    @Test
    void aShapeStopsWhereItsCellsAreAndNowhereElse() {
        // A wall at x = 5 with a hole in the middle; the emitter is at the origin.
        var wall = Set.of(new Edges.Cell(5, 0, 0), new Edges.Cell(5, 0, 2));
        double[] emitter = {0, 0, 0};
        assertTrue(Barrier.entering(wall, emitter, new double[] {9, 0.5, 0.5}, new double[] {2, 0.5, 0.5}, true,
                false) >= 0);
        assertEquals(-1, Barrier.entering(wall, emitter, new double[] {9, 0.5, 1.5}, new double[] {2, 0.5, 1.5}, true,
                true));
        assertEquals(-1, Barrier.entering(wall, emitter, new double[] {2, 0.5, 0.5}, new double[] {9, 0.5, 0.5}, true,
                false));
    }

    @Test
    void whereShieldsOverlapThereIsNoWall() {
        var other = List.of(new Barrier.Ball(6, 0, 0, 4));
        assertEquals(-1, cross(other, 6, 0, true, true));
        assertTrue(cross(other, 11, 3, true, false) == -1, "the other one's surface is its own to guard");
    }
}
