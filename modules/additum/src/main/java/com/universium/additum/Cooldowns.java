package com.universium.additum;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * When a player may use the click of a companion again. It is kept per clicking player and companion, never per
 * owner or item, so a second pet of the same kind, whoever has it, does not shorten the wait. No Minecraft classes.
 */
final class Cooldowns {
    private final Map<String, Long> until = new HashMap<>();

    /** Ticks still to wait, 0 when ready. */
    long left(UUID clicker, String companion, long now) {
        return Math.max(0, until.getOrDefault(clicker + "/" + companion, 0L) - now);
    }

    void start(UUID clicker, String companion, long now, float seconds) {
        if (seconds > 0) until.put(clicker + "/" + companion, now + Math.round(seconds * 20.0));
    }

    void clear() {
        until.clear();
    }
}
