package com.universium.astrafabrica.machine;

import net.minecraft.server.level.ServerPlayer;
import com.universium.astrafabrica.api.PlayerProperties;
import com.universium.astrafabrica.research.ResearchBlockEntity;
import com.universium.astrafabrica.research.ResearchField;
import com.universium.astrafabrica.core.Research;
import com.universium.astrafabrica.fluid.ReservoirBlock;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
    private static final int STORED = 0;
    private static final int DONE = 2;
    private static final int TIME = 4;
    private static final int TANKS = 6;
    private static final int STATUS = TANKS + 2 * 2;
    private static final int MISSING = STATUS + 1;
    private static final int CHANCE = MISSING + 1;
    private static final int NEEDS_POWER = CHANCE + 1;
    private static final int NEEDS_TIME = NEEDS_POWER + 1;
    private static final int LOCKED = NEEDS_TIME + 2;
    private static final int MODE = LOCKED + 1;
    private static final int DATA = MODE + 1;
    public static final int LOCK_BUTTON = 2;
    public static final int MODE_BUTTON = 3;
    /** The laboratory shows its field, what an attempt takes and what it can give. */
    private static final int SHOWN = 1 + MachineLayout.NEEDS + MachineLayout.CARDS_SHOWN;

    private final Container container;
    private final @Nullable MachineBlockEntity machine;
    private final ContainerData data = new SimpleContainerData(DATA);
    private final SimpleContainer shown;
    private final Player user;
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
        user = inventory.player;
        layout = MachineLayout.of(kind);
        for (int i = 0; i < kind.inputs; i++) {
            addSlot(new MachineSlot(container, i, MachineLayout.INPUT_X + i % 3 * 18, layout.inputY() + i / 3 * 18,
                    stack -> may()));
        }
        int columns = layout.outputColumns();
        for (int i = 0; i < kind.outputs; i++) {
            addSlot(new MachineSlot(container, kind.inputs + i, layout.outputX() + i % columns * 18,
                    layout.outputY() + i / columns * 18, stack -> false));
        }
        for (int i = 0; i < kind.cards; i++) {
            addSlot(new MachineSlot(cards, i, MachineLayout.CARDS_X + i * 18, layout.cardsY(),
                    stack -> may() && TechnologyCard.keyOf(stack) != null));
        }
        shown = new SimpleContainer(kind == MachineKind.LABORATORY ? SHOWN : 0);
        if (shown.getContainerSize() > 0) {
            addSlot(new ShownSlot(shown, 0, 24, MachineLayout.NAME_Y));
            for (int i = 0; i < MachineLayout.NEEDS; i++) {
                addSlot(new ShownSlot(shown, 1 + i, 8 + i * 18, MachineLayout.NEEDS_Y));
            }
            for (int i = 0; i < MachineLayout.CARDS_SHOWN; i++) {
                addSlot(new ShownSlot(shown, 1 + MachineLayout.NEEDS + i, 118 + i * 18, MachineLayout.NEEDS_Y));
            }
        }
        addStandardInventorySlots(inventory, 8, layout.inventoryY());
        addDataSlots(data);
    }

    /** False for who lacks the property the machine asks for now: they may take out and put nothing in. */
    private boolean may() {
        return machine == null || !(user instanceof ServerPlayer player)
                || PlayerProperties.mayUseMachine(player, machine.getBlockState().getBlock());
    }

    public long stored() {
        return Wide.join(data.get(STORED), data.get(STORED + 1));
    }

    public int done() {
        return (int) Wide.join(data.get(DONE), data.get(DONE + 1));
    }

    public int time() {
        return (int) Wide.join(data.get(TIME), data.get(TIME + 1));
    }

    /** What the laboratory shows in a place of its own: nought for the field, then what it takes, then the cards. */
    public ItemStack shown(int place) {
        return shown.getItem(place);
    }

    /** Percent of success of the next attempt; 100 once it is guaranteed. */
    public int chance() {
        return data.get(CHANCE);
    }

    public int needsPower() {
        return data.get(NEEDS_POWER);
    }

    public int needsTime() {
        return (int) Wide.join(data.get(NEEDS_TIME), data.get(NEEDS_TIME + 1));
    }

    /** Buttons: nought the field before and one the next in the laboratory, two the recipe lock. */
    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (!may()) {
            return false;
        }
        if (button == MODE_BUTTON) {
            return machine instanceof ResearchBlockEntity laboratory && laboratory.switchMode();
        }
        if (button == LOCK_BUTTON) {
            return machine != null && machine.toggleLock();
        }
        if (machine instanceof ResearchBlockEntity laboratory && button >= 0 && button <= 1) {
            laboratory.choose(button == 0 ? -1 : 1);
            return true;
        }
        return false;
    }

    private void show(ResearchBlockEntity laboratory) {
        ResearchField field = laboratory.chosen();
        List<ItemStack> places = new ArrayList<>(Collections.nCopies(SHOWN, ItemStack.EMPTY));
        if (field != null) {
            Identifier id = laboratory.field();
            places.set(0, named(Items.BOOK, Component.translatableWithFallback("research." + id.getNamespace() + "."
                    + id.getPath().replaceFirst("^research_", ""), id.toString())));
            List<ItemStack> needs = new ArrayList<>();
            needs.add(new ItemStack(BuiltInRegistries.ITEM.getValue(Content.id("lab_sample"))));
            if (!laboratory.prototype()) {
                needs.add(new ItemStack(Content.blankCard.get()));
            }
            field.samples().forEach(sample -> sample.item().items().findFirst()
                    .ifPresent(item -> needs.add(new ItemStack(item.value(), sample.count()))));
            field.fluid().ifPresent(fluid -> fluid.fluid().stream().findFirst().ifPresent(one -> needs.add(named(
                    Items.BUCKET, Component.translatable("astrafabrica.machine.tank",
                            ReservoirBlock.name(one.value()), fluid.amount())))));
            for (int i = 0; i < Math.min(needs.size(), MachineLayout.NEEDS); i++) {
                places.set(1 + i, needs.get(i));
            }
            List<ItemStack> gives = laboratory.prototype()
                    ? laboratory.prototypes().stream()
                    .map(one -> new ItemStack(BuiltInRegistries.ITEM.getValue(one.item()))).toList()
                    : laboratory.possible().stream().map(TechnologyCard::of).toList();
            for (int i = 0; i < Math.min(gives.size(), MachineLayout.CARDS_SHOWN); i++) {
                places.set(1 + MachineLayout.NEEDS + i, gives.get(i));
            }
        }
        for (int i = 0; i < SHOWN; i++) {
            if (!ItemStack.matches(shown.getItem(i), places.get(i))) {
                shown.setItem(i, places.get(i));
            }
        }
        data.set(MODE, laboratory.prototypes().isEmpty() ? 0 : laboratory.prototype() ? 2 : 1);
        data.set(CHANCE, field == null ? 0 : laboratory.failures() >= Research.GUARANTEE ? 100
                : Math.round(field.chance() * 100));
        data.set(NEEDS_POWER, field == null ? 0 : field.power());
        data.set(NEEDS_TIME, Wide.low(field == null ? 0 : field.time()));
        data.set(NEEDS_TIME + 1, Wide.high(field == null ? 0 : field.time()));
    }

    private static ItemStack named(Item item, Component name) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.ITEM_NAME, name);
        return stack;
    }

    public MachineBlockEntity.Status status() {
        return MachineBlockEntity.Status.values()[data.get(STATUS)];
    }

    /** Nought: the field makes cards alone; one: it could make prototypes; two: it is set to. */
    public int mode() {
        return data.get(MODE);
    }

    public boolean locked() {
        return data.get(LOCKED) != 0;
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
            data.set(DONE, Wide.low(machine.done()));
            data.set(DONE + 1, Wide.high(machine.done()));
            data.set(TIME, Wide.low(machine.time()));
            data.set(TIME + 1, Wide.high(machine.time()));
            if (machine instanceof ResearchBlockEntity laboratory) {
                show(laboratory);
            }
            data.set(STATUS, machine.status().ordinal());
            data.set(LOCKED, machine.locked() == null ? 0 : 1);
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
        if (slot instanceof ShownSlot) {
            return ItemStack.EMPTY;
        }
        int places = kind.inputs + kind.outputs;
        int own = places + kind.cards;
        boolean moved;
        if (index < own) {
            moved = moveItemStackTo(stack, own + shown.getContainerSize(), slots.size(), true);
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
