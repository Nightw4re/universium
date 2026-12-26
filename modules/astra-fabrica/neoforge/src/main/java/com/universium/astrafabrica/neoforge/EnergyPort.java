package com.universium.astrafabrica.neoforge;

import com.universium.astrafabrica.block.EnergyInterfaceBlockEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** What a cable holds: energy only goes in, and a simulated insert leaves nothing behind. */
record EnergyPort(EnergyInterfaceBlockEntity port) implements EnergyHandler {
    private static final class Journal extends SnapshotJournal<Long> {
        private final java.lang.ref.WeakReference<EnergyInterfaceBlockEntity> port;

        private Journal(EnergyInterfaceBlockEntity port) {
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
    private static final Map<EnergyInterfaceBlockEntity, Journal> JOURNALS = new WeakHashMap<>();

    @Override
    public long getAmountAsLong() {
        return port.stored();
    }

    @Override
    public long getCapacityAsLong() {
        return EnergyInterfaceBlockEntity.CAPACITY;
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        JOURNALS.computeIfAbsent(port, Journal::new).updateSnapshots(transaction);
        return (int) port.insert(amount);
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        return 0;
    }
}
