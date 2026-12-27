package com.universium.astrafabrica.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;

class HangingTest {
    private static Edges.Cell at(int x, int y) {
        return new Edges.Cell(x, y, 0);
    }

    @Test
    void onlyWhatIsReachedFromAHeldPlaceHolds() {
        // A row from the held end, one place past a gap, one touching by a corner only.
        Set<Edges.Cell> picked = Set.of(at(1, 0), at(2, 0), at(3, 0), at(5, 0), at(4, 1));
        assertEquals(Set.of(at(5, 0), at(4, 1)), Hanging.loose(picked, cell -> cell.equals(at(1, 0))));
        assertEquals(Set.of(), Hanging.loose(picked, cell -> cell.x() == 1 || cell.x() >= 4));
    }
}
