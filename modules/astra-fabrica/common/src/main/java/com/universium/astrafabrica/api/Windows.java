package com.universium.astrafabrica.api;

import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.jspecify.annotations.Nullable;

/**
 * For mods that keep blocks somewhere else than where players see them, like aboard a flying ship: the windows of
 * the machines ask here before they ask how far the player stands from the block.
 */
public final class Windows {
    private static BiPredicate<AbstractContainerMenu, Player> elsewhere = (menu, player) -> false;

    /**
     * What a machine kept elsewhere runs on, which it cannot see for itself. Energy is in FE, {@code use} and
     * {@code rate} in FE a tick; {@code state} is the number of a {@code ShieldBlock.State}.
     */
    public record Reading(long stored, long capacity, int state, long blocks, long use, long charge, long room,
                          long rate) {
    }

    private static BiFunction<ServerLevel, BlockPos, Reading> measured = (level, pos) -> null;

    private Windows() {
    }

    /** Says what machines kept elsewhere run on; null for one that stands in the world. */
    public static void measured(BiFunction<ServerLevel, BlockPos, Reading> what) {
        measured = what;
    }

    public static @Nullable Reading reading(ServerLevel level, BlockPos pos) {
        return measured.apply(level, pos);
    }

    /** Says which windows are good although their block is out of reach, on the server. */
    public static void reachable(BiPredicate<AbstractContainerMenu, Player> where) {
        elsewhere = where;
    }

    public static boolean reaches(AbstractContainerMenu menu, Player player) {
        return elsewhere.test(menu, player);
    }
}
