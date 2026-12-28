package com.universium.webcraft.core;

import com.universium.webcraft.core.wasm.CoreRules;

/** Shares the authenticated request budget between HTTP and WebSocket on one listener. */
final class WebCraftRateLimit {
    private final int permitsPerSecond;
    private double permits;
    private long checkedAt = System.nanoTime();

    WebCraftRateLimit(int permitsPerSecond) {
        this.permitsPerSecond = permitsPerSecond;
        this.permits = permitsPerSecond;
    }

    synchronized boolean acquire() {
        long now = System.nanoTime();
        double left = CoreRules.rate(permitsPerSecond, permits, now - checkedAt);
        checkedAt = now;
        boolean passes = left >= 0;
        permits = passes ? left : -1 - left;
        return passes;
    }
}
