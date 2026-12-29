package com.universium.astraporta.neoforge;

import com.universium.astraporta.gate.PowerPort;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/** What a cable holds: a gate only takes energy, a battery also gives it, and a simulated transfer leaves nothing behind. */
record GatePort(Supplier<@Nullable PowerPort> find) implements EnergyHandler {
    private static final class Journal extends SnapshotJournal<PowerPort.State> {
        private final PowerPort intake;

        private Journal(PowerPort intake) {
            this.intake = intake;
        }

        @Override
        protected PowerPort.State createSnapshot() {
            return intake.state();
        }

        @Override
        protected void revertToSnapshot(PowerPort.State state) {
            intake.restore(state);
        }

        @Override
        protected void onRootCommit(PowerPort.State original) {
            intake.commit();
        }
    }

    /** One journal per gate, so that the Core and its interfaces take part in a transaction once. */
    private static final Map<PowerPort, java.lang.ref.WeakReference<Journal>> JOURNALS = new WeakHashMap<>();

    private @Nullable PowerPort intake() {
        return find.get();
    }

    @Override
    public long getAmountAsLong() {
        PowerPort intake = intake();
        return intake == null ? 0 : intake.amount();
    }

    @Override
    public long getCapacityAsLong() {
        PowerPort intake = intake();
        return intake == null ? 0 : intake.capacity();
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        PowerPort intake = intake();
        if (intake == null || amount <= 0) {
            return 0;
        }
        Journal journal = journal(intake);
        journal.updateSnapshots(transaction);
        return (int) intake.insert(amount);
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        PowerPort intake = intake();
        if (intake == null || amount <= 0 || !intake.gives()) {
            return 0;
        }
        journal(intake).updateSnapshots(transaction);
        return (int) intake.extract(amount);
    }

    private static Journal journal(PowerPort port) {
        var known = JOURNALS.get(port);
        Journal journal = known == null ? null : known.get();
        if (journal == null) {
            journal = new Journal(port);
            JOURNALS.put(port, new java.lang.ref.WeakReference<>(journal));
        }
        return journal;
    }
}
