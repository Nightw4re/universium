package com.universium.astrafabrica.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ChargeTest {
    @Test
    void fadesFromBlueToWhite() {
        assertEquals(0x58C4FF, Charge.tint(2000, 2000));
        assertEquals(0xFFFFFF, Charge.tint(400, 2000));
        assertEquals(0xFFFFFF, Charge.tint(0, 2000));
        assertEquals(0xACE2FF, Charge.tint(1200, 2000));
    }

    @Test
    void cardsAdd() {
        assertEquals(2000, Charge.raised(2000, 4000, 0));
        assertEquals(18000, Charge.raised(2000, 4000, 4));
    }

    @Test
    void fillsAtItsRate() {
        assertEquals(10, Charge.filled(0, 2000, 10, 100_000, 314));
        assertEquals(3, Charge.filled(1997, 2000, 10, 100_000, 314));
        assertEquals(0, Charge.filled(2000, 2000, 10, 100_000, 314));
        // A card was taken out.
        assertEquals(0, Charge.filled(5000, 2000, 10, 100_000, 314));
    }

    @Test
    void leavesWhatStandingNeeds() {
        assertEquals(6, Charge.filled(0, 2000, 10, 320, 314));
        assertEquals(0, Charge.filled(0, 2000, 10, 200, 314));
    }
}
