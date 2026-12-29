package com.universium.astrafabrica.archive;

import com.universium.astrafabrica.tech.TechnologyCard;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A place for one card. */
final class CardSlot extends Slot {
    CardSlot(Container container, int slot, int x, int y) {
        super(container, slot, x, y, Slot.Section.CONTAINER);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return TechnologyCard.keyOf(stack) != null;
    }
}
