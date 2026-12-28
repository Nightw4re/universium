package com.universium.astrafabrica.machine;

import com.universium.astrafabrica.fluid.Tanks;
import net.minecraft.core.registries.BuiltInRegistries;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.screen.Wide;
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

/** The window of a machine: its inputs, its outputs, its energy and how far the batch is. */
public class MachineMenu extends AbstractContainerMenu {
    public static final int WIDTH = 176;
    public static final int HEIGHT = 166;
    public static final int INPUT_X = 38;
    public static final int OUTPUT_X = 134;
    /** Where the tanks are drawn: the filled ones from the left edge, the made ones at the right. */
    public static final int TANK_X = 8;
    public static final int OUT_TANK_X = 156;
    private static final int TANKS = 4;
    public static final int SLOTS_Y = 35;
    private static final int STORED = 0;
    private static final int DONE = 2;
    private static final int TIME = 3;

    private final Container container;
    private final @Nullable MachineBlockEntity machine;
    private final ContainerData data = new SimpleContainerData(TANKS + 2 * 3);
    public final MachineKind kind;

    /** On a client. */
    public MachineMenu(MachineKind kind, int id, Inventory inventory) {
        this(kind, id, inventory, new SimpleContainer(kind.inputs + kind.outputs), null);
    }

    MachineMenu(int id, Inventory inventory, MachineBlockEntity machine) {
        this(machine.kind(), id, inventory, machine, machine);
    }

    private MachineMenu(MachineKind kind, int id, Inventory inventory, Container container,
                        @Nullable MachineBlockEntity machine) {
        super(Content.machineMenus.get(kind).get(), id);
        this.kind = kind;
        this.container = container;
        this.machine = machine;
        for (int i = 0; i < kind.inputs; i++) {
            addSlot(new MachineSlot(container, i, INPUT_X + i % 3 * 18, SLOTS_Y + i / 3 * 18, true));
        }
        for (int i = 0; i < kind.outputs; i++) {
            addSlot(new MachineSlot(container, kind.inputs + i, OUTPUT_X, SLOTS_Y + i * 18, false));
        }
        addStandardInventorySlots(inventory, 8, 84);
        addDataSlots(data);
    }

    public long stored() {
        return Wide.join(data.get(STORED), data.get(STORED + 1));
    }

    public int done() {
        return data.get(DONE);
    }

    public int time() {
        return data.get(TIME);
    }

    public Tanks.Held tank(int tank) {
        return new Tanks.Held(BuiltInRegistries.FLUID.byId(data.get(TANKS + 2 * tank)), data.get(TANKS + 2 * tank + 1));
    }

    @Override
    public void broadcastChanges() {
        if (machine != null) {
            data.set(STORED, Wide.low(machine.stored()));
            data.set(STORED + 1, Wide.high(machine.stored()));
            data.set(DONE, machine.done());
            data.set(TIME, machine.time());
            Tanks tanks = machine.tanks();
            for (int i = 0; i < tanks.size(); i++) {
                data.set(TANKS + 2 * i, BuiltInRegistries.FLUID.getId(tanks.held(i).fluid()));
                data.set(TANKS + 2 * i + 1, tanks.held(i).amount());
            }
        }
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        int own = kind.inputs + kind.outputs;
        boolean moved = index < own ? moveItemStackTo(stack, own, slots.size(), true)
                : moveItemStackTo(stack, 0, kind.inputs, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }
}
