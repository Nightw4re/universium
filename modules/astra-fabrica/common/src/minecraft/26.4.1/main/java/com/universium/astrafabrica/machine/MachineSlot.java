package com.universium.astrafabrica.machine;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A place of a machine's window: an input takes anything, an output only gives. */
final class MachineSlot extends Slot {
    private final boolean takes;

    MachineSlot(Container container, int slot, int x, int y, boolean takes) {
        super(container, slot, x, y, Slot.Section.CONTAINER);
        this.takes = takes;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return takes;
    }
}
