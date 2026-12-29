package com.universium.astraporta.ui;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Content;
import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.core.security.Access.Permission;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.Upgrade;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The modules of a Core as an inventory. The record of the gate is the only truth: a module leaves a slot only when
 * the record gives it up, and enters only when the record takes it.
 */
public final class CoreMenu extends AbstractContainerMenu {
    /** Both sides need the same number of slots; the server says how many of them are open. */
    public static final int MODULES = 18;
    public static final int COLUMNS = 9;
    public static final int LEFT = 8;
    public static final int MODULE_TOP = 34;
    public static final int INVENTORY_TOP = 140;
    private static final double TOUCH = 8 * 8;

    private final @Nullable GateRecord gate;
    private final Modules modules;
    private final ContainerData open;
    /** Set by the screen of the client, which hides the modules on its other pages. */
    public boolean shown = true;

    /** The menu of a client, which only shows what the server sends. */
    public CoreMenu(int id, Inventory inventory) {
        this(id, inventory, null);
    }

    public CoreMenu(int id, Inventory inventory, @Nullable GateRecord gate) {
        super(Content.coreMenu.get(), id);
        this.gate = gate;
        this.modules = new Modules(gate, inventory.player);
        this.open = new SimpleContainerData(1);
        if (gate != null) {
            open.set(0, Math.min(MODULES, AstraPorta.settings().upgradeSlots()));
            modules.fill();
        }
        addDataSlots(open);
        for (int i = 0; i < MODULES; i++) {
            addSlot(new ModuleSlot(i));
        }
        addStandardInventorySlots(inventory, LEFT, INVENTORY_TOP);
    }

    /** How many module slots the server has open. */
    public int slotsOpen() {
        return open.get(0);
    }

    /** The module in a slot, or null. */
    public @Nullable Upgrade module(int slot) {
        return upgrade(modules.getItem(slot));
    }

    public static @Nullable Upgrade upgrade(ItemStack stack) {
        for (var entry : Content.upgrades.entrySet()) {
            if (stack.is(entry.getValue().get())) {
                return entry.getKey();
            }
        }
        return null;
    }

    @Override
    public boolean stillValid(Player player) {
        if (gate == null) {
            return true;
        }
        return gate.state() == GateRecord.State.PLACED
                && gate.dimension().equals(player.level().dimension().identifier().toString())
                && player.blockPosition().distSqr(gate.pos()) <= TOUCH
                && player.level().getBlockEntity(gate.pos()) instanceof CoreEntity core && core.record() == gate
                && gate.access.may(player.getUUID(), Permission.OPERATE);
    }

    /** Somebody else may have changed the modules meanwhile. */
    @Override
    public void broadcastChanges() {
        if (gate != null && !modules.matches()) {
            modules.fill();
        }
        super.broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        if (index < MODULES) {
            // Taken out of the gate first, then given: nothing is handed over that the gate did not give up.
            ItemStack taken = slot.remove(1);
            if (!taken.isEmpty()) {
                if (!player.getInventory().add(taken)) {
                    player.drop(taken, false, net.minecraft.util.Prediction.SERVER_ONLY);
                }
            }
        } else {
            for (int i = 0; i < MODULES; i++) {
                Slot target = slots.get(i);
                if (!target.hasItem() && target.mayPlace(slot.getItem())) {
                    target.setByPlayer(slot.remove(1));
                    break;
                }
            }
        }
        // Nothing returned: one module moves per click, the game does not try again.
        return ItemStack.EMPTY;
    }

    /** A module goes in one at a time, so that the gate can refuse each; dragging a stack over slots cannot. */
    @Override
    public boolean canDragTo(Slot slot) {
        return !(slot instanceof ModuleSlot);
    }

    private final class ModuleSlot extends ContainerSlot {
        ModuleSlot(int index) {
            super(modules, index, LEFT + index % COLUMNS * 18, MODULE_TOP + index / COLUMNS * 18);
        }

        @Override
        public boolean isActive() {
            return shown && getContainerSlot() < slotsOpen();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            Upgrade upgrade = upgrade(stack);
            return upgrade != null && !hasItem() && getContainerSlot() < slotsOpen()
                    && (gate == null || modules.configures() && gate.canInsert(upgrade));
        }

        @Override
        public boolean mayPickup(Player player) {
            Upgrade upgrade = upgrade(getItem());
            return upgrade != null && (gate == null || modules.configures() && gate.canRemove(upgrade));
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    /** The slots' contents, which follow the record of the gate. */
    private static final class Modules extends SimpleContainer {
        private final @Nullable GateRecord gate;
        private final Player player;

        Modules(@Nullable GateRecord gate, Player player) {
            super(MODULES);
            this.gate = gate;
            this.player = player;
        }

        boolean configures() {
            return gate != null && gate.access.may(player.getUUID(), Permission.CONFIGURE);
        }

        void fill() {
            for (int i = 0; i < MODULES; i++) {
                super.setItem(i, i < gate.upgrades.size()
                        ? new ItemStack(Content.upgrades.get(gate.upgrades.get(i)).get()) : ItemStack.EMPTY);
            }
        }

        boolean matches() {
            int[] difference = new int[Upgrade.values().length];
            gate.upgrades.forEach(u -> difference[u.ordinal()]++);
            for (int i = 0; i < MODULES; i++) {
                Upgrade upgrade = upgrade(getItem(i));
                if (upgrade != null) {
                    difference[upgrade.ordinal()]--;
                }
            }
            for (int left : difference) {
                if (left != 0) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public ItemStack removeItem(int slot, int count) {
            Upgrade upgrade = upgrade(getItem(slot));
            if (gate != null && (upgrade == null || count < 1 || !configures() || !gate.remove(upgrade))) {
                return ItemStack.EMPTY;
            }
            return super.removeItem(slot, count);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (gate != null) {
                Upgrade before = upgrade(getItem(slot));
                Upgrade after = upgrade(stack);
                if (before != after) {
                    if (before != null) {
                        gate.remove(before);
                    }
                    if (after != null) {
                        gate.insert(after);
                    }
                }
            }
            super.setItem(slot, stack);
        }
    }
}
