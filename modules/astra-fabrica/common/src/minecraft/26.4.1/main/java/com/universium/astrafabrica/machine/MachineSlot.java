package com.universium.astrafabrica.machine;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/** A place of a machine's window, which takes what it is told to; a card lies alone in its place. */
final class MachineSlot extends Slot {
    private final Predicate<ItemStack> takes;

    MachineSlot(Container container, int slot, int x, int y, Predicate<ItemStack> takes) {
        super(container, slot, x, y, Slot.Section.CONTAINER);
        this.takes = takes;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return takes.test(stack);
    }
}
