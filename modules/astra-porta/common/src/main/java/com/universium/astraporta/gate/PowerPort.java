package com.universium.astraporta.gate;

/** Stored energy as cables see it; each loader wraps it in its own kind of port. */
public interface PowerPort {
    /** What a transaction brings back when it is not kept; {@code received} and {@code sent} are of this tick. */
    record State(long energy, long shield, long received, long sent) {
    }

    long amount();

    long capacity();

    /** Takes what fits and returns how much that was; {@link #commit} saves it. */
    long insert(long amount);

    /** Whether cables may draw from it at all. */
    default boolean gives() {
        return false;
    }

    /** Gives what there is and returns how much that was; {@link #commit} saves it. */
    default long extract(long amount) {
        return 0;
    }

    State state();

    void restore(State state);

    void commit();
}
