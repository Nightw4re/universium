package com.universium.astraporta.core.security;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** At most so many requests of one player within a window of ticks. */
public final class RateLimit {
    private record Window(long start, int used) {
    }

    private final int most;
    private final long ticks;
    private final Map<UUID, Window> windows = new HashMap<>();

    public RateLimit(int most, long ticks) {
        this.most = most;
        this.ticks = ticks;
    }

    public boolean allow(UUID player, long now) {
        Window window = windows.get(player);
        if (window == null || now - window.start >= ticks || now < window.start) {
            windows.put(player, new Window(now, 1));
            return true;
        }
        if (window.used >= most) {
            return false;
        }
        windows.put(player, new Window(window.start, window.used + 1));
        return true;
    }
}
