package com.universium.astrafabrica.core;

/** How far knowledge of an archive carries: straight to what is near, and on through repeaters. */
public final class Reach {
    private Reach() {
    }

    /**
     * Which of the nodes are connected to a place: those within the range of it, and those within the range of a
     * connected relay. Relays standing in a ring are each counted once.
     *
     * @param from  x, y and z
     * @param nodes each x, y and z
     * @param relay which of the nodes pass the connection on
     */
    public static boolean[] reached(int[] from, int[][] nodes, boolean[] relay, int range) {
        boolean[] reached = new boolean[nodes.length];
        int[][] open = new int[nodes.length + 1][];
        open[0] = from;
        int count = 1;
        for (int at = 0; at < count; at++) {
            for (int i = 0; i < nodes.length; i++) {
                if (!reached[i] && near(open[at], nodes[i], range)) {
                    reached[i] = true;
                    if (relay[i]) {
                        open[count++] = nodes[i];
                    }
                }
            }
        }
        return reached;
    }

    private static boolean near(int[] one, int[] other, int range) {
        long x = one[0] - other[0];
        long y = one[1] - other[1];
        long z = one[2] - other[2];
        return x * x + y * y + z * z <= (long) range * range;
    }
}
