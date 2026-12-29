package com.universium.astrafabrica.machine;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;


/** A place that only shows: nothing is put there and nothing taken. */
final class ShownSlot extends Slot {
    ShownSlot(Container container, int slot, int x, int y) {
        super(container, slot, x, y, Slot.Section.CONTAINER);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return false;
    }

    @Override
    public boolean mayPickup(Player player) {
        return false;
    }
}
