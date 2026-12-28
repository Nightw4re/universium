package com.universium.astrafabrica.archive;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.tech.TechnologyCard;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** The archive's window: its places half at a time, and whom it serves. */
public class ArchiveMenu extends AbstractContainerMenu {
    public static final int SHOWN = 32;
    public static final int PAGES = ArchiveBlockEntity.CARDS / SHOWN;
    private static final int PAGE = 0;
    private static final int SHARING = 1;

    private final @Nullable ArchiveBlockEntity archive;
    private final ContainerData data = new SimpleContainerData(2);

    /** On a client. */
    public ArchiveMenu(int id, Inventory inventory) {
        this(id, inventory, null);
    }

    public ArchiveMenu(int id, Inventory inventory, @Nullable ArchiveBlockEntity archive) {
        super(Content.archiveMenu.get(), id);
        this.archive = archive;
        Container shown = archive == null ? new SimpleContainer(SHOWN) {
            @Override
            public int getMaxStackSize() {
                return 1;
            }
        } : new Page(archive);
        for (int i = 0; i < SHOWN; i++) {
            addSlot(new CardSlot(shown, i, 16 + i % 8 * 18, 38 + i / 8 * 18));
        }
        addStandardInventorySlots(inventory, 8, 118);
        addDataSlots(data);
    }

    public int page() {
        return data.get(PAGE);
    }

    public Sharing sharing() {
        return Sharing.values()[data.get(SHARING)];
    }

    /** Nought the page before, one the next, two the next way of sharing, which is the owner's alone. */
    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (archive == null) {
            return false;
        }
        if (button == 0 || button == 1) {
            data.set(PAGE, Math.floorMod(data.get(PAGE) + (button == 0 ? -1 : 1), PAGES));
            return true;
        }
        if (button == 2 && (archive.owner() == null || archive.owner().id().equals(player.getUUID()))) {
            archive.share(archive.sharing().next());
            return true;
        }
        return false;
    }

    @Override
    public void broadcastChanges() {
        if (archive != null) {
            data.set(SHARING, archive.sharing().ordinal());
        }
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        return archive == null || !archive.isRemoved() && player.blockPosition().closerThan(archive.getBlockPos(), 8)
                && archive.serves(Owner.of(player));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        if (index < SHOWN) {
            if (!moveItemStackTo(stack, SHOWN, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            // Into the page in sight, or, when that is full, into the first place anywhere.
            if (TechnologyCard.keyOf(stack) == null || !moveItemStackTo(stack, 0, SHOWN, false)
                    && (archive == null || !archive.take(stack))) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    /** Half of the archive's places, the half the window shows. */
    private final class Page implements Container {
        private final SimpleContainer cards;
        private final ArchiveBlockEntity of;

        Page(ArchiveBlockEntity of) {
            this.of = of;
            cards = of.cards();
        }

        private int at(int slot) {
            return data.get(PAGE) * SHOWN + slot;
        }

        @Override
        public int getContainerSize() {
            return SHOWN;
        }

        @Override
        public boolean isEmpty() {
            return cards.isEmpty();
        }

        @Override
        public ItemStack getItem(int slot) {
            return cards.getItem(at(slot));
        }

        @Override
        public ItemStack removeItem(int slot, int count) {
            return cards.removeItem(at(slot), count);
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return cards.removeItemNoUpdate(at(slot));
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            cards.setItem(at(slot), stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            cards.setChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return !of.isRemoved();
        }

        @Override
        public void clearContent() {
            cards.clearContent();
        }
    }
}
