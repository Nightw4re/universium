package com.universium.astraporta.core.geometry;

/** What the scanner finds at a position. */
public enum Cell {
    /** Air. */
    EMPTY,
    /** Any block that is not a construction block: an obstacle when it is inside the opening. */
    FOREIGN,
    FRAME,
    NODE,
    CORE,
    INTERFACE,
    /** In a chunk that is not loaded, so nothing is known about it. */
    UNLOADED;

    public boolean construction() {
        return this == FRAME || this == NODE || this == CORE || this == INTERFACE;
    }
}
