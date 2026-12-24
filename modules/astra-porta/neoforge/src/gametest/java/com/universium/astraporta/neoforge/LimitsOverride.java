package com.universium.astraporta.neoforge;

/** What a server owner does in the configuration to allow supergates. */
public final class LimitsOverride {
    private LimitsOverride() {
    }

    /** Changes the share of energy that arrives; returns how to take that back. */
    public static Runnable transfer(int percent) {
        int before = ServerConfig.TRANSFER.get();
        ServerConfig.TRANSFER.set(percent);
        return () -> ServerConfig.TRANSFER.set(before);
    }

    /** Allows only so many chunks to be kept loaded; returns how to take that back. */
    public static Runnable chunks(int most) {
        int before = ServerConfig.CHUNKS.get();
        ServerConfig.CHUNKS.set(most);
        return () -> ServerConfig.CHUNKS.set(before);
    }

    /** Widens the size limits and returns how to take that back. */
    public static Runnable supergates() {
        int span = ServerConfig.SPAN.get();
        int area = ServerConfig.AREA.get();
        int blocks = ServerConfig.BLOCKS.get();
        ServerConfig.SPAN.set(128);
        ServerConfig.AREA.set(20_000);
        ServerConfig.BLOCKS.set(1_000);
        return () -> {
            ServerConfig.SPAN.set(span);
            ServerConfig.AREA.set(area);
            ServerConfig.BLOCKS.set(blocks);
        };
    }
}
