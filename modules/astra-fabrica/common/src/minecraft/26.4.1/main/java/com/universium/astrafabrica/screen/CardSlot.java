package com.universium.astrafabrica.screen;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.shield.ShieldCard;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A place for one card of one kind, which shows faintly while it is empty; each version of the game makes slots its own way. */
final class CardSlot extends Slot {
    private final Player owner;
    private final ShieldCard.Raises raises;

    CardSlot(Container cards, int slot, int x, int y, Player owner, ShieldCard.Raises raises) {
        super(cards, slot, x, y, Slot.Section.CONTAINER);
        this.owner = owner;
        this.raises = raises;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return stack.getItem() instanceof ShieldCard card && card.raises() == raises && owner.mayBuild();
    }

    @Override
    public boolean mayPickup(Player player) {
        return player.mayBuild();
    }

    @Override
    public Identifier getNoItemIcon() {
        return Content.id(raises == ShieldCard.Raises.CAPACITY ? "slot/capacity_card" : "slot/recharge_card");
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }
}
