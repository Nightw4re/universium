package com.universium.astraporta.neoforge;

import com.universium.astraporta.gate.GateRecord;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * The energy port of a gate. It only takes energy in, at most the input of the gate per tick, and follows the
 * transaction, so that a simulated insert leaves nothing behind.
 */
final class GateEnergy extends SnapshotJournal<GateEnergy.State> implements EnergyHandler {
    record State(long energy, long shield, long received) {
    }

    /** One port per gate, shared by the Core and its interfaces, so that the input limit counts once. */
    private static final Map<GateRecord, GateEnergy> PORTS = new WeakHashMap<>();

    private final java.lang.ref.WeakReference<GateRecord> gate;
    private final MinecraftServer server;
    private long received;
    private long tick = Long.MIN_VALUE;

    private GateEnergy(GateRecord gate, MinecraftServer server) {
        this.gate = new java.lang.ref.WeakReference<>(gate);
        this.server = server;
    }

    static GateEnergy of(GateRecord gate, MinecraftServer server) {
        return PORTS.computeIfAbsent(gate, g -> new GateEnergy(g, server));
    }

    @Override
    public long getAmountAsLong() {
        GateRecord record = gate.get();
        return record == null ? 0 : record.energy.amount() + record.shield.amount();
    }

    @Override
    public long getCapacityAsLong() {
        GateRecord record = gate.get();
        return record == null ? 0 : record.energy.capacity() + record.shield.capacity();
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        GateRecord record = gate.get();
        if (record == null || amount <= 0 || record.state() != GateRecord.State.PLACED) {
            return 0;
        }
        if (tick != server.getTickCount()) {
            tick = server.getTickCount();
            received = 0;
        }
        long wanted = Math.min(amount, Math.max(record.input() - received, 0));
        if (wanted == 0) {
            return 0;
        }
        updateSnapshots(transaction);
        // The shield gets its share first; what one storage cannot hold goes to the other.
        long added = record.shield.add(wanted * record.shieldShare / 100);
        added += record.energy.add(wanted - added);
        added += record.shield.add(wanted - added);
        received += added;
        return (int) added;
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        return 0;
    }

    @Override
    protected State createSnapshot() {
        GateRecord record = gate.get();
        return new State(record.energy.amount(), record.shield.amount(), received);
    }

    @Override
    protected void revertToSnapshot(State state) {
        GateRecord record = gate.get();
        if (record != null) {
            record.energy.set(state.energy());
            record.shield.set(state.shield());
        }
        received = state.received();
    }

    @Override
    protected void onRootCommit(State original) {
        GateRecord record = gate.get();
        if (record != null) {
            record.changed();
        }
    }
}
