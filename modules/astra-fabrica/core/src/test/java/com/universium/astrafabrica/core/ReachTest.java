package com.universium.astrafabrica.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class ReachTest {
    private static final int[] HERE = {0, 0, 0};

    @Test
    void reachesWhatIsNear() {
        int[][] nodes = {{32, 0, 0}, {33, 0, 0}, {20, 20, 20}};
        assertArrayEquals(new boolean[]{true, false, false}, Reach.reached(HERE, nodes, new boolean[3], 32));
    }

    @Test
    void relaysPassItOnAlsoInARing() {
        int[][] nodes = {{96, 0, 0}, {60, 0, 0}, {30, 0, 0}, {30, 5, 0}, {200, 0, 0}};
        boolean[] relay = {false, true, true, true, false};
        assertArrayEquals(new boolean[]{false, true, true, true, false}, Reach.reached(HERE, nodes, relay, 32));
        nodes[0][0] = 92;
        assertArrayEquals(new boolean[]{true, true, true, true, false}, Reach.reached(HERE, nodes, relay, 32));
    }

    @Test
    void anArchiveDoesNotPassItOn() {
        int[][] nodes = {{30, 0, 0}, {60, 0, 0}};
        assertArrayEquals(new boolean[]{true, false}, Reach.reached(HERE, nodes, new boolean[2], 32));
    }
}
