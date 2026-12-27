package com.universium.astrafabrica.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class EdgesTest {
    @Test
    void oneCubeHasTwelveEdges() {
        assertEquals(12, Edges.of(List.of(new Edges.Cell(2, -3, 4))).size());
    }

    @Test
    void aRowIsOutlinedAsOneBox() {
        var runs = Edges.of(List.of(new Edges.Cell(0, 0, 0), new Edges.Cell(1, 0, 0), new Edges.Cell(2, 0, 0)));
        assertEquals(12, runs.size());
        assertEquals(4, runs.stream().filter(e -> e.axis() == 0 && e.length() == 3).count());
    }

    @Test
    void aFlatSquareHasNoLinesAcrossIt() {
        var runs = Edges.of(List.of(new Edges.Cell(0, 0, 0), new Edges.Cell(1, 0, 0), new Edges.Cell(0, 0, 1),
                new Edges.Cell(1, 0, 1)));
        assertEquals(12, runs.size());
        assertTrue(runs.stream().noneMatch(e -> e.axis() == 0 && e.z() == 1));
    }
}
