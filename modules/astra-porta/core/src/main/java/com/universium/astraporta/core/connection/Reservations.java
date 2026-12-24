package com.universium.astraporta.core.connection;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Which gates are busy. A dialing gate reserves itself; the destination is taken only when the address is complete.
 * Used from the server thread alone, which makes each call atomic.
 */
public final class Reservations {
    private final Map<UUID, UUID> partner = new HashMap<>();

    public boolean dial(UUID origin) {
        return partner.putIfAbsent(origin, origin) == null;
    }

    /** Takes the destination for a dialing origin, both or neither. */
    public boolean connect(UUID origin, UUID destination) {
        if (origin.equals(destination) || !origin.equals(partner.get(origin)) || partner.containsKey(destination)) {
            return false;
        }
        partner.put(origin, destination);
        partner.put(destination, origin);
        return true;
    }

    public boolean busy(UUID gate) {
        return partner.containsKey(gate);
    }

    /** Frees the gate and, when it is connected, the other end. */
    public void release(UUID gate) {
        UUID other = partner.remove(gate);
        if (other != null) {
            partner.remove(other);
        }
    }

    public int size() {
        return partner.size();
    }
}
