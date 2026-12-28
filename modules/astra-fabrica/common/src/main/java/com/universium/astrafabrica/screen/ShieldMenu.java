package com.universium.astrafabrica.screen;

import com.universium.astrafabrica.api.Windows;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.air.Signal;
import com.universium.astrafabrica.motion.Turret;
import com.universium.astrafabrica.shield.ShieldBlock;
import com.universium.astrafabrica.shield.ShieldBlockEntity;
import com.universium.astrafabrica.shield.ShieldCard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** The window of an energy shield: its cards, the player's things, and what it is doing as data slots. */
public class ShieldMenu extends AbstractContainerMenu {
    /** The data slots, in order. */
    public static final int RADIUS = 0;
    public static final int STOPS = 1;
    public static final int SIGNAL = 2;
    public static final int STATE = 3;
    public static final int SECONDS = 4;
    public static final int BLOCKS = 5;
    public static final int ENDLESS = 6;
    public static final int KEEPS = 7;
    /** Numbers of two slots each: {@link Wide}. */
    public static final int USE = 8;
    public static final int STORED = 10;
    public static final int CAPACITY = 12;
    /** The charge, what it can grow to, and the FE that goes into it a tick. */
    public static final int CHARGE = 14;
    public static final int ROOM = 16;
    public static final int RATE = 18;
    /** FE one block spared from a blast takes out of the charge. */
    public static final int PER_BLAST = 20;
    public static final int SHOWN = 22;
    private static final int SLOTS = 23;

    /** The buttons. */
    public static final int LESS_RADIUS = 0;
    public static final int MORE_RADIUS = 1;
    public static final int NEXT_STOPS = 2;
    public static final int NEXT_SIGNAL = 3;
    public static final int NEXT_KEEPS = 4;
    public static final int TOGGLE_SHOWN = 5;

    /** The size of the window, and where the slots lie on it. */
    public static final int WIDTH = 256;
    public static final int HEIGHT = 232;
    public static final int CARDS_X = 74;
    public static final int CARDS_Y = 130;
    public static final int INVENTORY_X = 48;
    public static final int INVENTORY_Y = 152;

    private static final int NEAR = 8;
    private static final int CARDS = ShieldBlockEntity.CARDS;

    private final @Nullable ServerLevel level;
    private final @Nullable BlockPos pos;
    private final @Nullable Block block;
    private final ContainerData data = new SimpleContainerData(SLOTS);

    /** On a client. */
    public ShieldMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(CARDS), null, null, null);
    }

    public ShieldMenu(int id, Inventory inventory, ServerLevel level, BlockPos pos, Block block) {
        this(id, inventory, ((ShieldBlockEntity) level.getBlockEntity(pos)).cards(), level, pos, block);
    }

    private ShieldMenu(int id, Inventory inventory, Container cards, @Nullable ServerLevel level,
                       @Nullable BlockPos pos, @Nullable Block block) {
        super(Content.shieldMenu.get(), id);
        this.level = level;
        this.pos = pos;
        this.block = block;
        for (int i = 0; i < CARDS; i++) {
            // The first takes the card of capacity, the second the card of recharge.
            addSlot(new CardSlot(cards, i, CARDS_X + i * 18, CARDS_Y, inventory.player,
                    ShieldCard.Raises.values()[i]));
        }
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
        addDataSlots(data);
    }

    /** Opens the window of the emitter at a place. */
    public static void open(ServerPlayer player, ServerLevel level, BlockPos pos, Block block) {
        if (level.getBlockEntity(pos) instanceof ShieldBlockEntity) {
            player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new ShieldMenu(id, inventory, level, pos,
                    block), block.getName()));
        }
    }

    public int get(int slot) {
        return data.get(slot);
    }

    public long wide(int slot) {
        return Wide.join(data.get(slot), data.get(slot + 1));
    }

    private void set(int slot, long value) {
        data.set(slot, Wide.low(value));
        data.set(slot + 1, Wide.high(value));
    }

    private void look() {
        BlockState state = level.getBlockState(pos);
        ShieldBlockEntity emitter = (ShieldBlockEntity) level.getBlockEntity(pos);
        Breathing breathing = Breathing.of(level.getServer());
        Breathing.Supply supply = breathing.supply(level, pos);
        // An emitter on a turret is fed from beside the controller, when nothing stands beside itself.
        Turret.Mount mount = supply.any() ? null : Turret.mounted(level, pos);
        if (mount != null) {
            supply = breathing.supply(level, mount.power());
        }
        long[] report = ShieldBlock.report(level, pos);
        data.set(RADIUS, state.getValue(ShieldBlock.RADIUS));
        data.set(STOPS, state.getValue(ShieldBlock.STOPS).ordinal());
        data.set(SIGNAL, state.getValue(Signal.PROPERTY).ordinal());
        data.set(KEEPS, state.getValue(ShieldBlock.KEEPS).ordinal());
        data.set(SHOWN, state.getValue(ShieldBlock.SHOWN) ? 1 : 0);
        data.set(STATE, (int) report[0]);
        data.set(SECONDS, (int) Math.ceilDiv(report[1], 20L));
        data.set(BLOCKS, (int) Math.min(32767, ShieldBlock.blocks(level, pos)));
        data.set(ENDLESS, supply.endless() ? 1 : 0);
        set(USE, report[2]);
        set(STORED, supply.stored());
        set(CAPACITY, supply.capacity());
        long room = emitter.capacity(breathing);
        set(CHARGE, Math.min(emitter.charge(), room));
        set(ROOM, room);
        set(RATE, emitter.recharge(breathing));
        set(PER_BLAST, (long) Math.ceil(breathing.perBlast()));
        Windows.Reading aboard = Windows.reading(level, pos);
        if (aboard != null) {
            data.set(STATE, aboard.state());
            data.set(SECONDS, 0);
            data.set(BLOCKS, (int) Math.min(32767, aboard.blocks()));
            data.set(ENDLESS, 0);
            set(USE, aboard.use());
            set(STORED, aboard.stored());
            set(CAPACITY, aboard.capacity());
            set(CHARGE, aboard.charge());
            set(ROOM, aboard.room());
            set(RATE, aboard.rate());
            // Kept elsewhere the charge takes hits by another measure: no count of shots is shown.
            set(PER_BLAST, 0);
        }
    }

    @Override
    public void broadcastChanges() {
        if (level != null && stillThere()) {
            look();
        }
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (level == null || !stillValid(player) || !player.mayBuild()) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        BlockState now = switch (button) {
            case LESS_RADIUS, MORE_RADIUS -> state.setValue(ShieldBlock.RADIUS, Math.clamp(
                    state.getValue(ShieldBlock.RADIUS) + (button == MORE_RADIUS ? 1 : -1), 3, 12));
            case NEXT_STOPS -> state.cycle(ShieldBlock.STOPS);
            case NEXT_SIGNAL -> state.cycle(Signal.PROPERTY);
            case NEXT_KEEPS -> state.cycle(ShieldBlock.KEEPS);
            case TOGGLE_SHOWN -> state.cycle(ShieldBlock.SHOWN);
            default -> null;
        };
        if (now == null) {
            return false;
        }
        level.setBlock(pos, now, Block.UPDATE_CLIENTS);
        return true;
    }

    private boolean stillThere() {
        return level.isLoaded(pos) && level.getBlockState(pos).is(block)
                && level.getBlockEntity(pos) instanceof ShieldBlockEntity;
    }

    @Override
    public boolean stillValid(Player player) {
        return level == null || Windows.reaches(this, player) || player.level() == level && stillThere()
                && player.blockPosition().closerThan(pos, NEAR);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < CARDS ? moveItemStackTo(stack, CARDS, slots.size(), true)
                : moveItemStackTo(stack, 0, CARDS, false);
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
