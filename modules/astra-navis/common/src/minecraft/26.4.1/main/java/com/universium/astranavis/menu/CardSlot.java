package com.universium.astranavis.menu;

import com.universium.astranavis.item.UpgradeCard;
import java.util.function.Predicate;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A place for one card of one kind; each version of the game makes slots its own way. */
final class CardSlot extends Slot {
    private final UpgradeCard.Kind kind;
    private final Predicate<UpgradeCard> fits;

    CardSlot(Container cards, UpgradeCard.Kind kind, int x, int y, Predicate<UpgradeCard> fits) {
        super(cards, kind.ordinal(), x, y, Slot.Section.CONTAINER);
        this.kind = kind;
        this.fits = fits;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return stack.getItem() instanceof UpgradeCard card && card.kind() == kind && fits.test(card);
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }
}
