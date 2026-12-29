package com.universium.astrafabrica.archive;

/** Who an archive serves. */
public enum Sharing {
    PRIVATE, TEAM, PUBLIC;

    public Sharing next() {
        return values()[(ordinal() + 1) % values().length];
    }
}
