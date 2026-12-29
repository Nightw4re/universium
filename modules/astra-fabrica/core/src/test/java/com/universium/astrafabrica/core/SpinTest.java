package com.universium.astrafabrica.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SpinTest {
    @Test
    void endsOnAFullTurnWheneverItIsStopped() {
        for (int period : new int[] {16, 80, 320}) {
            for (long stop = 0; stop < 700; stop++) {
                long end = Spin.ends(stop, period);
                double turns = Spin.angle(end, stop, period);
                assertEquals(Math.rint(turns), turns, 1.0E-9, "period " + period + " stop " + stop);
                assertTrue(turns >= 1, "it makes a turn at least");
                assertTrue(end > stop, "it does not end before it is told");
                assertEquals(turns, Spin.angle(end + 50, stop, period), 1.0E-9, "and stays");
            }
        }
    }

    @Test
    void neverJumpsNorTurnsBack() {
        for (long stop : new long[] {Spin.RUNNING, 3, 40, 101, 240}) {
            double before = 0;
            for (int i = 1; i <= 4000; i++) {
                double now = Spin.angle(i / 10.0, stop, 80);
                assertTrue(now >= before - 1.0E-9, "forward at " + i);
                assertTrue(now - before <= 0.1 / 80 + 1.0E-9, "no faster than its speed at " + i);
                before = now;
            }
        }
    }

    @Test
    void asTheSameUntilItSlowsDown() {
        assertEquals(Spin.angle(70, Spin.RUNNING, 80), Spin.angle(70, 50, 80), 1.0E-9);
        assertEquals(80, Spin.brakes(50, 80));
    }
}
