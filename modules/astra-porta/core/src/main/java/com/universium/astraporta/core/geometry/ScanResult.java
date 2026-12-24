package com.universium.astraporta.core.geometry;

import java.util.List;

/** Whether a construction is a gate, and why not. */
public record ScanResult(Status status, GateShape shape, List<Pos> obstacles) {
    /** Ordered from the most to the least helpful failure to report. */
    public enum Status {
        OK, OBSTRUCTED, WRONG_NODE_COUNT, EXTRA_CORE, TOO_MANY_BLOCKS, TOO_LARGE, AMBIGUOUS, UNAVAILABLE, NOT_CLOSED,
        NO_CORE
    }

    public boolean ok() {
        return status == Status.OK;
    }

    static ScanResult failed(Status status) {
        return new ScanResult(status, null, List.of());
    }
}
