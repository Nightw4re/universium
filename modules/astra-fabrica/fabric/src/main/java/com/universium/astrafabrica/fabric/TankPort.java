package com.universium.astrafabrica.fabric;

import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.fluid.FluidStore;
import com.universium.astrafabrica.fluid.Tanks;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.CombinedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.world.level.material.Fluids;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.stream.IntStream;

/**
 * One tank of a block as Fabric sees it. The mod counts in thousandths of a bucket and Fabric in droplets, 81 to each:
 * only whole thousandths move, so nothing is made or lost on the way.
 */
record TankPort(FluidStore store, int tank, @Nullable Direction side) implements SingleSlotStorage<FluidVariant> {
    private static final long DROPLETS = FluidConstants.BUCKET / Tanks.BUCKET;

    private static final class Journal extends SnapshotParticipant<List<Tanks.Held>> {
        private final java.lang.ref.WeakReference<FluidStore> store;

        private Journal(FluidStore store) {
            this.store = new java.lang.ref.WeakReference<>(store);
        }

        @Override
        protected List<Tanks.Held> createSnapshot() {
            return store.get().tanks().snapshot();
        }

        @Override
        protected void readSnapshot(List<Tanks.Held> held) {
            store.get().tanks().restore(held);
        }
    }

    private static final Map<FluidStore, Journal> JOURNALS = new WeakHashMap<>();

    static void register() {
        Content.machines.values().forEach(machine ->
                FluidStorage.SIDED.registerForBlockEntity((store, side) -> all(store, side), machine.get()));
        FluidStorage.SIDED.registerForBlockEntity((store, side) -> all(store, side), Content.reservoir.get());
        FluidStorage.SIDED.registerForBlockEntity((store, side) -> all(store, side), Content.stellarGenerator.get());
    }

    private boolean lets(boolean in) {
        return side == null || store.lets(side, in);
    }

    private static Storage<FluidVariant> all(FluidStore store, @Nullable Direction side) {
        return new CombinedStorage<>(IntStream.range(0, store.tanks().size())
                .mapToObj(tank -> new TankPort(store, tank, side)).toList());
    }

    /** The tanks keep no more of a fluid than which it is, so one that carries more stays out. */
    private static boolean plain(FluidVariant variant) {
        return !variant.isBlank() && variant.equals(FluidVariant.of(variant.getFluid()));
    }

    @Override
    public long insert(FluidVariant variant, long most, TransactionContext transaction) {
        int amount = (int) Math.min(most / DROPLETS, Integer.MAX_VALUE);
        if (!lets(true) || !plain(variant) || !store.wants(tank, variant.getFluid()) || store.tanks().insert(tank, variant.getFluid(), amount, true) == 0) {
            return 0;
        }
        JOURNALS.computeIfAbsent(store, Journal::new).updateSnapshots(transaction);
        return store.tanks().insert(tank, variant.getFluid(), amount, false) * DROPLETS;
    }

    @Override
    public long extract(FluidVariant variant, long most, TransactionContext transaction) {
        int amount = (int) Math.min(most / DROPLETS, Integer.MAX_VALUE);
        if (!lets(false) || !plain(variant) || store.tanks().extract(tank, variant.getFluid(), amount, true) == 0) {
            return 0;
        }
        JOURNALS.computeIfAbsent(store, Journal::new).updateSnapshots(transaction);
        return store.tanks().extract(tank, variant.getFluid(), amount, false) * DROPLETS;
    }

    @Override
    public boolean isResourceBlank() {
        return store.tanks().held(tank).isEmpty();
    }

    @Override
    public FluidVariant getResource() {
        Tanks.Held held = store.tanks().held(tank);
        return held.isEmpty() ? FluidVariant.of(Fluids.EMPTY) : FluidVariant.of(held.fluid());
    }

    @Override
    public long getAmount() {
        return store.tanks().held(tank).amount() * DROPLETS;
    }

    @Override
    public long getCapacity() {
        return store.tanks().capacity() * DROPLETS;
    }
}
