package com.universium.astraporta.ui;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

/** A slot of a container's own contents, made the same way on every supported version. */
class ContainerSlot extends Slot {
    ContainerSlot(Container container, int index, int x, int y) {
        super(container, index, x, y, Section.CONTAINER);
    }
}
