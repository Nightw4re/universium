package com.universium.astraporta.gate;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;

/**
 * How a gate takes energy in: at most its input per tick, shared by the Core and its interfaces. Loaders wrap this in
 * their own energy interface and use {@link #state} to take back what a transaction did not keep.
 */
public final class EnergyIntake {
    public record State(long energy, long shield, long received) {
    }

    private static final Map<GateRecord, EnergyIntake> PORTS = new WeakHashMap<>();

    private final WeakReference<GateRecord> gate;
    private final MinecraftServer server;
    private long received;
    private long tick = Long.MIN_VALUE;

    private EnergyIntake(GateRecord gate, MinecraftServer server) {
        this.gate = new WeakReference<>(gate);
        this.server = server;
    }

    /**
     * The intake of the gate a block belongs to right now; cables keep their handler for long, while the gate behind a
     * block can appear or change.
     */
    public static @Nullable EnergyIntake find(MinecraftServer server, Supplier<@Nullable GateRecord> find) {
        GateRecord gate = find.get();
        return gate == null || GateRegistry.get(server).byId(gate.id) != gate
                ? null : PORTS.computeIfAbsent(gate, g -> new EnergyIntake(g, server));
    }

    public long amount() {
        GateRecord record = gate.get();
        return record == null ? 0 : record.energy.amount() + record.shield.amount();
    }

    public long capacity() {
        GateRecord record = gate.get();
        return record == null ? 0 : record.energy.capacity() + record.shield.capacity();
    }

    /** Takes what fits and returns how much that was; {@link #commit} saves it. */
    public long insert(long amount) {
        GateRecord record = gate.get();
        if (record == null || amount <= 0 || record.state() != GateRecord.State.PLACED) {
            return 0;
        }
        newTick();
        long wanted = Math.min(amount, Math.max(record.input() - received, 0));
        if (wanted == 0) {
            return 0;
        }
        // The shield gets its share first; what one storage cannot hold goes to the other.
        long added = record.shield.add(wanted * record.shieldShare / 100);
        added += record.energy.add(wanted - added);
        added += record.shield.add(wanted - added);
        received += added;
        return added;
    }

    public State state() {
        // A snapshot taken before the new tick is counted would bring the last tick's total back when restored.
        newTick();
        GateRecord record = gate.get();
        return record == null ? new State(0, 0, received)
                : new State(record.energy.amount(), record.shield.amount(), received);
    }

    public void restore(State state) {
        GateRecord record = gate.get();
        if (record != null) {
            record.energy.set(state.energy());
            record.shield.set(state.shield());
        }
        received = state.received();
    }

    public void commit() {
        GateRecord record = gate.get();
        if (record != null) {
            record.changed();
        }
    }

    private void newTick() {
        if (tick != server.getTickCount()) {
            tick = server.getTickCount();
            received = 0;
        }
    }
}
