package com.universium.webcraft.core;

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
        permits = Math.min(permitsPerSecond, permits + (now - checkedAt) * (permitsPerSecond / 1_000_000_000.0));
        checkedAt = now;
        if (permits < 1) return false;
        permits--;
        return true;
    }
}
