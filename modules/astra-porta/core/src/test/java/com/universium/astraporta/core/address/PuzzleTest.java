package com.universium.astraporta.core.address;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PuzzleTest {
    @Test
    void reversesAndShiftsAndCanBeUndone() {
        assertEquals("G5F4E3D", Puzzle.conceal("D3E4F5G", "reverse"));
        assertEquals("1230ABC", Puzzle.conceal("Z01YZAB".replace("Z01YZAB", "012Z9AB"), "shift:1"));
        assertEquals("D3E4F5G", Puzzle.conceal(Puzzle.conceal("D3E4F5G", "shift:5"), "shift:31"));
        assertEquals("D3E4F5G", Puzzle.conceal("D3E4F5G", "unknown"));
    }
}
