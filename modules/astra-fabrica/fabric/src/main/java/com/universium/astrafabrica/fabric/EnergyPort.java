package com.universium.astrafabrica.fabric;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.block.EnergyInterfaceBlockEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import team.reborn.energy.api.EnergyStorage;

/** What a cable holds: energy only goes in, and an aborted transaction leaves nothing behind. */
record EnergyPort(EnergyInterfaceBlockEntity port) implements EnergyStorage {
    private static final class Journal extends SnapshotParticipant<Long> {
        private final java.lang.ref.WeakReference<EnergyInterfaceBlockEntity> port;

        private Journal(EnergyInterfaceBlockEntity port) {
            this.port = new java.lang.ref.WeakReference<>(port);
        }

        @Override
        protected Long createSnapshot() {
            return port.get().stored();
        }

        @Override
        protected void readSnapshot(Long stored) {
            port.get().store(stored);
        }
    }

    /** One journal per block, so that all its sides take part in a transaction once. */
    private static final Map<EnergyInterfaceBlockEntity, Journal> JOURNALS = new WeakHashMap<>();

    static void register() {
        EnergyStorage.SIDED.registerForBlockEntity((port, side) -> new EnergyPort(port), Content.energyInterface.get());
    }

    @Override
    public long insert(long amount, TransactionContext transaction) {
        JOURNALS.computeIfAbsent(port, Journal::new).updateSnapshots(transaction);
        return port.insert(amount);
    }

    @Override
    public boolean supportsExtraction() {
        return false;
    }

    @Override
    public long extract(long amount, TransactionContext transaction) {
        return 0;
    }

    @Override
    public long getAmount() {
        return port.stored();
    }

    @Override
    public long getCapacity() {
        return EnergyInterfaceBlockEntity.CAPACITY;
    }
}
