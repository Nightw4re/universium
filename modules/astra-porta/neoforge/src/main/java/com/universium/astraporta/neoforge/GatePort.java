package com.universium.astraporta.neoforge;

import com.universium.astraporta.gate.EnergyIntake;
import com.universium.astraporta.gate.GateRecord;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/** What a cable holds: energy only goes in, and a simulated insert leaves nothing behind. */
record GatePort(MinecraftServer server, Supplier<@Nullable GateRecord> find) implements EnergyHandler {
    private static final class Journal extends SnapshotJournal<EnergyIntake.State> {
        private final EnergyIntake intake;

        private Journal(EnergyIntake intake) {
            this.intake = intake;
        }

        @Override
        protected EnergyIntake.State createSnapshot() {
            return intake.state();
        }

        @Override
        protected void revertToSnapshot(EnergyIntake.State state) {
            intake.restore(state);
        }

        @Override
        protected void onRootCommit(EnergyIntake.State original) {
            intake.commit();
        }
    }

    /** One journal per gate, so that the Core and its interfaces take part in a transaction once. */
    private static final Map<EnergyIntake, java.lang.ref.WeakReference<Journal>> JOURNALS = new WeakHashMap<>();

    private @Nullable EnergyIntake intake() {
        return EnergyIntake.find(server, find);
    }

    @Override
    public long getAmountAsLong() {
        EnergyIntake intake = intake();
        return intake == null ? 0 : intake.amount();
    }

    @Override
    public long getCapacityAsLong() {
        EnergyIntake intake = intake();
        return intake == null ? 0 : intake.capacity();
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        EnergyIntake intake = intake();
        if (intake == null || amount <= 0) {
            return 0;
        }
        var known = JOURNALS.get(intake);
        Journal journal = known == null ? null : known.get();
        if (journal == null) {
            journal = new Journal(intake);
            JOURNALS.put(intake, new java.lang.ref.WeakReference<>(journal));
        }
        journal.updateSnapshots(transaction);
        return (int) intake.insert(amount);
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        return 0;
    }
}
