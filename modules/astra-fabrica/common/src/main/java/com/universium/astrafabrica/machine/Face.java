package com.universium.astrafabrica.machine;

/** What may pass one face of a machine. Products are also pushed out through a face set to out. */
public enum Face {
    BOTH, IN, OUT, OFF;

    public boolean in() {
        return this == BOTH || this == IN;
    }

    public boolean out() {
        return this == BOTH || this == OUT;
    }
}
