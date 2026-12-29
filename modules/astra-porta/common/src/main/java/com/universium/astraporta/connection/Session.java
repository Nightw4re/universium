package com.universium.astraporta.connection;

import net.minecraft.core.BlockPos;
import com.universium.astraporta.core.connection.Link;
import com.universium.astraporta.core.energy.Meter;
import com.universium.astraporta.core.geometry.GateShape;
import com.universium.astraporta.core.geometry.Vec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One attempt to connect, and the connection that comes of it. */
public final class Session {
    public final UUID origin;
    public final String address;
    final @Nullable UUID actor;
    Link.State state = Link.State.DIALING;
    long since;
    /** Characters of the address the gate has taken. */
    int typed;
    /** The Nodes of the origin, lit one by one while dialing. */
    List<BlockPos> nodes = List.of();
    @Nullable UUID destination;
    @Nullable Link link;
    @Nullable GateShape originShape;
    @Nullable GateShape destinationShape;
    /** The shield stays off until the connection ends once a valid key was given. */
    boolean unlocked;
    /** The destination is being loaded to be made again; that is tried once. */
    boolean restoring;
    boolean restored;
    long activationCost;
    long upkeep;
    final Meter upkeepMeter = new Meter();
    final Meter transferMeter = new Meter();
    final Meter shieldMeter = new Meter();
    /** Where every entity near the gate was a tick ago. */
    final Map<UUID, Vec> last = new HashMap<>();
    final Map<UUID, Long> impacts = new HashMap<>();
    final List<Tickets.Held> tickets = new ArrayList<>();

    Session(UUID origin, String address, @Nullable UUID actor, long now) {
        this.origin = origin;
        this.address = address;
        this.actor = actor;
        this.since = now;
    }

    public Link.State state() {
        return state;
    }

    public int typed() {
        return typed;
    }

    public @Nullable UUID destination() {
        return destination;
    }

    public @Nullable Link link() {
        return link;
    }

    public long upkeepPerSecond() {
        return upkeep;
    }

    public long activationCost() {
        return activationCost;
    }

    public boolean unlocked() {
        return unlocked;
    }
}
