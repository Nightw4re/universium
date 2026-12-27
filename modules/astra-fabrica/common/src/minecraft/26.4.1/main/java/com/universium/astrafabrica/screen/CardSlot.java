package com.universium.astrafabrica.screen;

import com.universium.astrafabrica.shield.ShieldBlockEntity;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A place for one card; each version of the game makes slots its own way. */
final class CardSlot extends Slot {
    private final Player owner;

    CardSlot(Container cards, int slot, int x, int y, Player owner) {
        super(cards, slot, x, y, Slot.Section.CONTAINER);
        this.owner = owner;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return ShieldBlockEntity.isCard(stack) && owner.mayBuild();
    }

    @Override
    public boolean mayPickup(Player player) {
        return player.mayBuild();
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }
}
