package com.universium.astraporta.gate;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Asks before a gate changes blocks by itself. Each loader adds a guard that announces the change the way it would
 * announce a player's, which is what claim mods listen to.
 */
public final class Claims {
    public interface Guard {
        /** {@code player} is who dialed, or null. */
        boolean allows(ServerLevel level, BlockPos pos, @Nullable ServerPlayer player);
    }

    private static final List<Guard> GUARDS = new CopyOnWriteArrayList<>();

    private Claims() {
    }

    /** Returns how to take the guard back. */
    public static Runnable add(Guard guard) {
        GUARDS.add(guard);
        return () -> GUARDS.remove(guard);
    }

    public static boolean allows(ServerLevel level, BlockPos pos, @Nullable ServerPlayer player) {
        return GUARDS.stream().allMatch(guard -> guard.allows(level, pos, player));
    }
}
