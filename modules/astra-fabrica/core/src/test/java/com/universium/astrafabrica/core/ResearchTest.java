package com.universium.astrafabrica.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ResearchTest {
    private static final int[] TWO = {1, 3};

    @Test
    void failsOnARollAtOrOverTheChance() {
        assertEquals(-1, Research.draw(0.6, 0, 0.6, 0, TWO));
        assertEquals(0, Research.draw(0.6, 0, 0.59, 0, TWO));
    }

    @Test
    void theFourthAttemptIsCertain() {
        assertEquals(-1, Research.draw(0, 2, 0.99, 0, TWO));
        assertEquals(0, Research.draw(0, 3, 0.99, 0, TWO));
    }

    @Test
    void picksByWeight() {
        assertEquals(0, Research.draw(1, 0, 0, 0.24, TWO));
        assertEquals(1, Research.draw(1, 0, 0, 0.25, TWO));
        assertEquals(1, Research.draw(1, 0, 0, 0.999, TWO));
        assertEquals(-1, Research.draw(1, 0, 0, 0, new int[0]));
    }
}
