package com.universium.astrafabrica.neoforge;

import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;
import com.universium.astrafabrica.fluid.FluidStore;
import com.universium.astrafabrica.fluid.Tanks;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** The tanks of a block as pipes and other mods see them. */
record TankPort(FluidStore store, @Nullable Direction side) implements ResourceHandler<FluidResource> {
    private static final class Journal extends SnapshotJournal<List<Tanks.Held>> {
        private final java.lang.ref.WeakReference<FluidStore> store;

        private Journal(FluidStore store) {
            this.store = new java.lang.ref.WeakReference<>(store);
        }

        @Override
        protected List<Tanks.Held> createSnapshot() {
            return store.get().tanks().snapshot();
        }

        @Override
        protected void revertToSnapshot(List<Tanks.Held> held) {
            store.get().tanks().restore(held);
        }
    }

    /** One journal per block, so that all its sides take part in a transaction once. */
    private static final Map<FluidStore, Journal> JOURNALS = new WeakHashMap<>();

    private boolean lets(boolean in) {
        return side == null || store.lets(side, in);
    }

    @Override
    public int size() {
        return store.tanks().size();
    }

    @Override
    public FluidResource getResource(int tank) {
        Tanks.Held held = store.tanks().held(tank);
        return held.isEmpty() ? FluidResource.EMPTY : FluidResource.of(held.fluid());
    }

    @Override
    public long getAmountAsLong(int tank) {
        return store.tanks().held(tank).amount();
    }

    @Override
    public long getCapacityAsLong(int tank, FluidResource resource) {
        return store.tanks().capacity();
    }

    @Override
    public boolean isValid(int tank, FluidResource resource) {
        return plain(resource) && store.tanks().takesIn(tank, resource.getFluid());
    }

    /** The tanks keep no more of a fluid than which it is, so one that carries more stays out. */
    private static boolean plain(FluidResource resource) {
        return !resource.isEmpty() && resource.equals(FluidResource.of(resource.getFluid()));
    }

    @Override
    public int insert(int tank, FluidResource resource, int amount, TransactionContext transaction) {
        if (!lets(true) || !plain(resource) || !store.wants(tank, resource.getFluid()) || store.tanks().insert(tank, resource.getFluid(), amount, true) == 0) {
            return 0;
        }
        JOURNALS.computeIfAbsent(store, Journal::new).updateSnapshots(transaction);
        return store.tanks().insert(tank, resource.getFluid(), amount, false);
    }

    @Override
    public int extract(int tank, FluidResource resource, int amount, TransactionContext transaction) {
        if (!lets(false) || !plain(resource) || store.tanks().extract(tank, resource.getFluid(), amount, true) == 0) {
            return 0;
        }
        JOURNALS.computeIfAbsent(store, Journal::new).updateSnapshots(transaction);
        return store.tanks().extract(tank, resource.getFluid(), amount, false);
    }
}
