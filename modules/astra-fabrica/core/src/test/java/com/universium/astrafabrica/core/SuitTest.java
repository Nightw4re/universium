package com.universium.astrafabrica.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SuitTest {
    @Test
    void onlyASealedSuitStandsAVacuum() {
        assertTrue(Suit.RESPIRATOR.breathes(1, false));
        assertFalse(Suit.RESPIRATOR.breathes(1, true));
        assertFalse(Suit.SHIELDED.breathes(100, true));
        assertTrue(Suit.EXPEDITION.breathes(1, true));
        assertFalse(Suit.EXPEDITION.breathes(0, true));
        assertFalse(Suit.FLIGHT.breathes(100, false));
    }

    @Test
    void airComesBackInGoodAirAndNoFurtherThanFull() {
        assertEquals(20, Suit.RESPIRATOR.refilled(0, 1));
        assertEquals(12_000, Suit.RESPIRATOR.refilled(11_999, 1));
    }

    @Test
    void warmthNeedsATicksWorth() {
        assertTrue(Suit.THERMAL_MANTLE.warms(10));
        assertFalse(Suit.THERMAL_MANTLE.warms(9));
    }
}
