package com.universium.astrafabrica.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RoomsTest {
    /** A closed box of air from -2 to 2 on every axis, the generator in its floor. */
    private static boolean inBox(int x, int y, int z) {
        return Math.abs(x) <= 2 && y >= 0 && y <= 4 && Math.abs(z) <= 2 && !(x == 0 && y == 0 && z == 0);
    }

    @Test
    void fillsAClosedRoomWithinTheLimit() {
        assertEquals(124, Rooms.sealed(0, 0, 0, 500, RoomsTest::inBox).size());
        assertEquals(124, Rooms.sealed(0, 0, 0, 124, RoomsTest::inBox).size());
        assertEquals(0, Rooms.sealed(0, 0, 0, 123, RoomsTest::inBox).size(), "too big to hold");
        assertEquals(0, Rooms.sealed(0, 0, 0, 0, RoomsTest::inBox).size());
    }

    @Test
    void aRoomThatLeadsOutGivesNothing() {
        assertEquals(0, Rooms.sealed(0, 0, 0, 500, (x, y, z) -> true).size());
        // Open above the generator, closed beside it: a wall at y 0 keeps the two apart.
        assertEquals(1, Rooms.sealed(0, 0, 0, 500, (x, y, z) -> y >= 2 || x == 1 && y == 0 && z == 0).size());
    }
}
