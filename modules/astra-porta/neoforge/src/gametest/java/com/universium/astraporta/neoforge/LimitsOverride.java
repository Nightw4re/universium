package com.universium.astraporta.neoforge;

import com.universium.astraporta.Option;

/** What a server owner does in the configuration to allow supergates. */
public final class LimitsOverride {
    private LimitsOverride() {
    }

    /** Changes the share of energy that arrives; returns how to take that back. */
    public static Runnable transfer(int percent) {
        int before = ServerConfig.integer(Option.TRANSFER).get();
        ServerConfig.integer(Option.TRANSFER).set(percent);
        return () -> ServerConfig.integer(Option.TRANSFER).set(before);
    }

    /** Allows only so many chunks to be kept loaded; returns how to take that back. */
    public static Runnable chunks(int most) {
        int before = ServerConfig.integer(Option.CHUNKS).get();
        ServerConfig.integer(Option.CHUNKS).set(most);
        return () -> ServerConfig.integer(Option.CHUNKS).set(before);
    }

    /** Sets one number; returns how to take that back. */
    public static Runnable option(Option option, int value) {
        int before = ServerConfig.integer(option).get();
        ServerConfig.integer(option).set(value);
        return () -> ServerConfig.integer(option).set(before);
    }

    /** Widens the size limits and returns how to take that back. */
    public static Runnable supergates() {
        int span = ServerConfig.integer(Option.SPAN).get();
        int area = ServerConfig.integer(Option.AREA).get();
        int blocks = ServerConfig.integer(Option.BLOCKS).get();
        ServerConfig.integer(Option.SPAN).set(128);
        ServerConfig.integer(Option.AREA).set(20_000);
        ServerConfig.integer(Option.BLOCKS).set(1_000);
        return () -> {
            ServerConfig.integer(Option.SPAN).set(span);
            ServerConfig.integer(Option.AREA).set(area);
            ServerConfig.integer(Option.BLOCKS).set(blocks);
        };
    }
}
