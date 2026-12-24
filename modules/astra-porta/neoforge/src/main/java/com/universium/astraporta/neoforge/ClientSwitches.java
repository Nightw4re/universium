package com.universium.astraporta.neoforge;

/** What this player wants to see; set from the client's own configuration, true everywhere else. */
public final class ClientSwitches {
    public static volatile boolean portalView = true;

    private ClientSwitches() {
    }
}
