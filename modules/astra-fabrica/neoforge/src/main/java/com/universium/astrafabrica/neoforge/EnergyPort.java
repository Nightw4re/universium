package com.universium.astrafabrica.neoforge;

import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;
import com.universium.astrafabrica.block.EnergyStore;
import java.util.Map;
import java.util.WeakHashMap;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** What a cable holds: energy goes into a user and out of a generator, and a simulation leaves nothing behind. */
record EnergyPort(EnergyStore port, @Nullable Direction side) implements EnergyHandler {
    private static final class Journal extends SnapshotJournal<Long> {
        private final java.lang.ref.WeakReference<EnergyStore> port;

        private Journal(EnergyStore port) {
            this.port = new java.lang.ref.WeakReference<>(port);
        }

        @Override
        protected Long createSnapshot() {
            return port.get().stored();
        }

        @Override
        protected void revertToSnapshot(Long stored) {
            port.get().store(stored);
        }
    }

    /** One journal per block, so that all its sides take part in a transaction once. */
    private static final Map<EnergyStore, Journal> JOURNALS = new WeakHashMap<>();

    @Override
    public long getAmountAsLong() {
        return port.stored();
    }

    @Override
    public long getCapacityAsLong() {
        return port.capacity();
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        if (!port.accepts(side)) {
            return 0;
        }
        JOURNALS.computeIfAbsent(port, Journal::new).updateSnapshots(transaction);
        return (int) port.insert(amount);
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        if (!port.gives(side)) {
            return 0;
        }
        JOURNALS.computeIfAbsent(port, Journal::new).updateSnapshots(transaction);
        return (int) port.draw(amount);
    }
}
