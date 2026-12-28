package com.universium.astrafabrica.api;

import java.util.function.BiPredicate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * For mods that keep blocks somewhere else than where players see them, like aboard a flying ship: the windows of
 * the machines ask here before they ask how far the player stands from the block.
 */
public final class Windows {
    private static BiPredicate<AbstractContainerMenu, Player> elsewhere = (menu, player) -> false;

    private Windows() {
    }

    /** Says which windows are good although their block is out of reach, on the server. */
    public static void reachable(BiPredicate<AbstractContainerMenu, Player> where) {
        elsewhere = where;
    }

    public static boolean reaches(AbstractContainerMenu menu, Player player) {
        return elsewhere.test(menu, player);
    }
}
