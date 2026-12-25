package com.universium.astranavis.ship;

/**
 * What the engines of a ship are doing, as far as somebody watching has to know: the orders, each from -1 to 1, and
 * whether the upright engines hold the ship.
 */
public record Thrust(int forward, int turn, int climb, boolean lifting) {
    int pack() {
        return forward + 1 | turn + 1 << 2 | climb + 1 << 4 | (lifting ? 1 << 6 : 0);
    }

    static Thrust unpack(int packed) {
        return packed == 0 ? new Thrust(0, 0, 0, false)
                : new Thrust((packed & 3) - 1, (packed >> 2 & 3) - 1, (packed >> 4 & 3) - 1, (packed & 1 << 6) != 0);
    }
}
