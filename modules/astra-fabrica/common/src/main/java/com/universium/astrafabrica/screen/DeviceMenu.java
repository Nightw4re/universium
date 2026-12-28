package com.universium.astrafabrica.screen;

import com.universium.astrafabrica.api.Windows;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.air.Signal;
import com.universium.astrafabrica.core.Load;
import com.universium.astrafabrica.shield.ShieldBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The window of a containment shield or of an oxygen generator. It holds no items: what it shows comes as data slots,
 * what is changed goes as a menu button.
 */
public class DeviceMenu extends AbstractContainerMenu {
    /** The data slots, in order. */
    public static final int KIND = 0;
    public static final int SIGNAL = 1;
    public static final int STATE = 2;
    public static final int BLOCKS = 3;
    public static final int ENDLESS = 4;
    /** Numbers of two slots each: {@link Wide}. */
    public static final int USE = 5;
    public static final int STORED = 7;
    public static final int CAPACITY = 9;
    private static final int SLOTS = 11;

    /** The kinds. */
    public static final int CONTAINMENT = 0;
    public static final int OXYGEN = 1;

    /** The button. */
    public static final int NEXT_SIGNAL = 0;

    private static final int NEAR = 8;

    private final @Nullable ServerLevel level;
    private final @Nullable BlockPos pos;
    private final @Nullable Block block;
    private final ContainerData data = new SimpleContainerData(SLOTS);

    /** On a client. */
    public DeviceMenu(int id, Inventory inventory) {
        super(Content.deviceMenu.get(), id);
        level = null;
        pos = null;
        block = null;
        addDataSlots(data);
    }

    public DeviceMenu(int id, Inventory inventory, ServerLevel level, BlockPos pos, Block block) {
        super(Content.deviceMenu.get(), id);
        this.level = level;
        this.pos = pos;
        this.block = block;
        addDataSlots(data);
    }

    /** Opens the window of the block at a place, which may be in another level than the player: aboard a ship. */
    public static void open(ServerPlayer player, ServerLevel level, BlockPos pos, Block block) {
        player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new DeviceMenu(id, inventory, level, pos, block),
                block.getName()));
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
        Breathing breathing = Breathing.of(level.getServer());
        Breathing.Supply supply = breathing.supply(level, pos);
        data.set(SIGNAL, state.getValue(Signal.PROPERTY).ordinal());
        data.set(ENDLESS, supply.endless() ? 1 : 0);
        set(STORED, supply.stored());
        set(CAPACITY, supply.capacity());
        boolean works = state.getValue(Signal.PROPERTY).works(level.hasNeighborSignal(pos));
        long blocks = breathing.held(level, pos);
        boolean fills = breathing.fills(level, state);
        data.set(KIND, fills ? OXYGEN : CONTAINMENT);
        data.set(STATE, (!works ? ShieldBlock.State.SWITCHED_OFF : !breathing.holds(level, pos)
                ? ShieldBlock.State.NO_POWER : fills && blocks == 0 ? ShieldBlock.State.LEAKING
                : ShieldBlock.State.WORKING).ordinal());
        data.set(BLOCKS, (int) Math.min(32767, blocks));
        set(USE, Load.passive(blocks, 1, breathing.perBlock()));
        Windows.Reading aboard = Windows.reading(level, pos);
        if (aboard != null) {
            data.set(ENDLESS, 0);
            set(STORED, aboard.stored());
            set(CAPACITY, aboard.capacity());
            data.set(STATE, aboard.state());
            data.set(BLOCKS, (int) Math.min(32767, aboard.blocks()));
            set(USE, aboard.use());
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
        if (button != NEXT_SIGNAL) {
            return false;
        }
        BlockState now = level.getBlockState(pos).cycle(Signal.PROPERTY);
        level.setBlock(pos, now, Block.UPDATE_CLIENTS);
        // Only a change of whether it works is worth a look, which pays two seconds ahead.
        Breathing breathing = Breathing.of(level.getServer());
        if (now.getValue(Signal.PROPERTY).works(level.hasNeighborSignal(pos)) != breathing.holds(level, pos)) {
            breathing.look(level, pos, now);
        }
        return true;
    }

    private boolean stillThere() {
        return level.isLoaded(pos) && level.getBlockState(pos).is(block);
    }

    @Override
    public boolean stillValid(Player player) {
        return level == null || Windows.reaches(this, player) || player.level() == level && stillThere()
                && player.blockPosition().closerThan(pos, NEAR);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }
}
