package com.universium.astraporta;

/** What the shared code needs from a mod loader; each loader passes its own. */
public interface Platform {
    String loaderName();
}
