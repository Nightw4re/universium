package com.universium.webcraft.api;

/** Allows a registered internal HTTP feed to accept an operator-enabled write request. */
public interface WebCraftWritableFeed extends WebCraftReadRoute.PublicRoute {
    enum Method { PUT, POST }

    /** Validates and applies an update on an API worker. */
    Response update(String rawQuery, String body);

    default Method writeMethod() {
        return Method.PUT;
    }

    default boolean readable() {
        return true;
    }

    /** Supplies a retry delay for a throttled write, or zero to omit it. */
    default int retryAfterSeconds() {
        return 0;
    }
}
