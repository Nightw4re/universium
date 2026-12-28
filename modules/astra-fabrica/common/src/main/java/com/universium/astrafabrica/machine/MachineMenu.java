package com.universium.astrafabrica.machine;

import com.universium.astrafabrica.tech.Technology;
import com.universium.astrafabrica.tech.TechnologyCard;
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
    private static final int TANKS = 4;
    private static final int STATUS = TANKS + 2 * 2;
    private static final int MISSING = STATUS + 1;
    private static final int STORED = 0;
    private static final int DONE = 2;
    private static final int TIME = 3;

    private final Container container;
    private final @Nullable MachineBlockEntity machine;
    private final ContainerData data = new SimpleContainerData(MISSING + 1);
    public final MachineKind kind;
    public final MachineLayout layout;

    /** On a client. */
    public MachineMenu(MachineKind kind, int id, Inventory inventory) {
        this(kind, id, inventory, new SimpleContainer(kind.inputs + kind.outputs), oneEach(kind.cards),
                null);
    }

    private static SimpleContainer oneEach(int places) {
        return new SimpleContainer(places) {
            @Override
            public int getMaxStackSize() {
                return 1;
            }
        };
    }

    MachineMenu(int id, Inventory inventory, MachineBlockEntity machine) {
        this(machine.kind(), id, inventory, machine, machine.cards(), machine);
    }

    private MachineMenu(MachineKind kind, int id, Inventory inventory, Container container, Container cards,
                        @Nullable MachineBlockEntity machine) {
        super(Content.machineMenus.get(kind).get(), id);
        this.kind = kind;
        this.container = container;
        this.machine = machine;
        layout = MachineLayout.of(kind);
        for (int i = 0; i < kind.inputs; i++) {
            addSlot(new MachineSlot(container, i, MachineLayout.INPUT_X + i % 3 * 18, layout.inputY() + i / 3 * 18,
                    stack -> true));
        }
        int columns = layout.outputColumns();
        for (int i = 0; i < kind.outputs; i++) {
            addSlot(new MachineSlot(container, kind.inputs + i, layout.outputX() + i % columns * 18,
                    layout.outputY() + i / columns * 18, stack -> false));
        }
        for (int i = 0; i < kind.cards; i++) {
            addSlot(new MachineSlot(cards, i, MachineLayout.CARDS_X + i * 18, layout.cardsY(),
                    stack -> TechnologyCard.keyOf(stack) != null));
        }
        addStandardInventorySlots(inventory, 8, layout.inventoryY());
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

    public MachineBlockEntity.Status status() {
        return MachineBlockEntity.Status.values()[data.get(STATUS)];
    }

    /** The technology a recipe waits for, or null: none, or one of another mod. */
    public @Nullable Technology missingCard() {
        int card = data.get(MISSING);
        return card < 0 || card >= Technology.values().length ? null : Technology.values()[card];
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
            data.set(STATUS, machine.status().ordinal());
            var card = machine.missingCard() == null ? null : Technology.of(machine.missingCard());
            data.set(MISSING, card == null ? -1 : card.ordinal());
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
        int places = kind.inputs + kind.outputs;
        int own = places + kind.cards;
        boolean moved;
        if (index < own) {
            moved = moveItemStackTo(stack, own, slots.size(), true);
        } else if (kind.cards > 0 && TechnologyCard.keyOf(stack) != null) {
            moved = moveItemStackTo(stack, places, own, false);
        } else {
            moved = moveItemStackTo(stack, 0, kind.inputs, false);
        }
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
