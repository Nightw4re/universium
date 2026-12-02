package com.universium.webcraft.api;

/** Provides an optional readiness gate for other WebCraft routes on the same listener. */
public interface WebCraftLifecycleFeed extends WebCraftLiveRoute.Public {
    /** Returns the current unavailability response, or null when the listener is ready. */
    Response unavailable();
}
