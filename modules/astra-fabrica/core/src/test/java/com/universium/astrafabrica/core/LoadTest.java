package com.universium.astrafabrica.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LoadTest {
    @Test
    void standingCostsByTheBlock() {
        assertEquals(314, Load.surface(5));
        assertEquals(400, Load.passive(10, 40, 1));
        assertEquals(0, Load.passive(10, 40, 0));
    }

    @Test
    void stoppingCostsByWhatWouldBeDestroyed() {
        assertEquals(1750, Load.fireball(5, 10));
        assertTrue(Load.fireball(16, 5) < 100_000, "one full interface holds a row of four rockets");
        assertTrue(Load.fireball(32, 5) > 100_000, "the strongest shot breaks through one interface");
        assertEquals(300, Load.arrow(2));
        assertEquals(280, Load.bullet(8));
        assertEquals(385, Load.bullet(11));
        assertEquals(490, Load.bullet(14));
        // Whatever blows up takes more than whatever does not.
        org.junit.jupiter.api.Assertions.assertTrue(Load.bullet(14) < Load.BURST && Load.BURST < Load.fireball(2, 10));
        assertEquals(1200, Load.arrow(8));
    }
}
