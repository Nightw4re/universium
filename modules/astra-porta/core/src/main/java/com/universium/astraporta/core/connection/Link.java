package com.universium.astraporta.core.connection;

/** One open connection and its rules of time and closing. */
public final class Link {
    public enum State {
        IDLE, DIALING, LOADING, VALIDATING, ESTABLISHING, OUTGOING, INCOMING, CLOSING, ERROR
    }

    public enum CloseReason {
        BY_ORIGIN, BY_DESTINATION, IDLE, MAX_DURATION, NO_ENERGY, DAMAGED, BLOCKED, UNAVAILABLE, SERVER_STOPPED, ERROR
    }

    private final long openedAt;
    private long lastTransitAt;
    private boolean successfulPlayerTransit;

    public Link(long now) {
        openedAt = now;
        lastTransitAt = now;
    }

    /** A successful teleportation. Only a real player unlocks closing from the destination. */
    public void transit(long now, boolean realPlayer) {
        lastTransitAt = now;
        successfulPlayerTransit |= realPlayer;
    }

    public boolean hasSuccessfulPlayerTransit() {
        return successfulPlayerTransit;
    }

    /** The reason to close by time, or null. */
    public CloseReason expired(long now, long idleTicks, long maxTicks) {
        if (now - openedAt >= maxTicks) {
            return CloseReason.MAX_DURATION;
        }
        return now - lastTransitAt >= idleTicks ? CloseReason.IDLE : null;
    }

    public long ticksLeft(long now, long idleTicks, long maxTicks) {
        return Math.max(0, Math.min(maxTicks - (now - openedAt), idleTicks - (now - lastTransitAt)));
    }
}
