package com.universium.astraporta.gametest;

import com.universium.astraporta.api.PortalControl;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;

/** What the shared game tests need from the loader they run on. */
public interface TestLoader {
    /** The energy a cable beside this block would talk to. */
    interface Energy {
        /** In a transaction of its own, kept or given up. */
        long insert(long amount, boolean commit);

        long extract(long amount);

        long amount();
    }

    boolean loaded(String mod);

    @Nullable Energy energy(ServerLevel level, BlockPos pos);

    @Nullable PortalControl control(ServerLevel level, BlockPos pos);

    /** Changes the share of energy that arrives; returns how to take that back. */
    Runnable transfer(int percent);

    /** Allows only so many chunks to be kept loaded; returns how to take that back. */
    Runnable chunks(int most);

    /** Widens the size limits and returns how to take that back. */
    Runnable supergates();

    /** Sets one number of the configuration; returns how to take that back. */
    Runnable option(com.universium.astraporta.Option option, int value);

    /** Refuses placing and breaking at this block the way a claim mod would; returns how to stop. */
    Runnable claim(BlockPos pos);

    /** Links the tablet to an AE2 network; only called where AE2 is in the run. */
    default void linkAe2(net.minecraft.world.item.ItemStack tablet, net.minecraft.core.GlobalPos accessPoint) {
        throw new UnsupportedOperationException("no AE2 on this loader");
    }

    default String describeAe2(ServerLevel level, BlockPos accessPoint) {
        return "no AE2 on this loader";
    }

    /** The largest amount of energy the interface of the loader can report. */
    default long mostRead() {
        return Long.MAX_VALUE;
    }
}
