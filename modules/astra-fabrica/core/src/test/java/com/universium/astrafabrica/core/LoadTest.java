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
        assertEquals(625, Load.fireball(5, 5));
        assertTrue(Load.fireball(16, 5) < 100_000, "one full interface holds a row of four rockets");
        assertTrue(Load.fireball(32, 5) > 100_000, "the strongest shot breaks through one interface");
        assertEquals(100, Load.arrow(2));
        assertEquals(400, Load.arrow(8));
    }
}
