package com.universium.astrafabrica.screen;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.air.Signal;
import com.universium.astrafabrica.core.Load;
import com.universium.astrafabrica.motion.Turret;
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
 * The window of an energy shield, a containment shield or an oxygen generator. It holds no items: what it shows comes as
 * data slots, what is changed goes as menu buttons.
 */
public class DeviceMenu extends AbstractContainerMenu {
    /** The data slots, in order. */
    public static final int KIND = 0;
    public static final int RADIUS = 1;
    public static final int STOPS = 2;
    public static final int SIGNAL = 3;
    public static final int STATE = 4;
    public static final int SECONDS = 5;
    public static final int BLOCKS = 6;
    public static final int ENDLESS = 7;
    /** Numbers of two slots each: {@link Wide}. */
    public static final int USE = 8;
    public static final int STORED = 10;
    public static final int CAPACITY = 12;
    public static final int ENTITIES = 14;
    private static final int SLOTS = 15;

    /** The kinds. */
    public static final int SHIELD = 0;
    public static final int CONTAINMENT = 1;
    public static final int OXYGEN = 2;

    /** The buttons. */
    public static final int LESS_RADIUS = 0;
    public static final int MORE_RADIUS = 1;
    public static final int NEXT_STOPS = 2;
    public static final int NEXT_SIGNAL = 3;
    public static final int TOGGLE_ENTITIES = 4;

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

    /** Opens the window of the block at a place. */
    public static void open(ServerPlayer player, BlockPos pos, Block block) {
        ServerLevel level = (ServerLevel) player.level();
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
        // An emitter on a turret is fed from beside the controller, when nothing stands beside itself.
        Turret.Mount mount = block instanceof ShieldBlock && !supply.any() ? Turret.mounted(level, pos) : null;
        if (mount != null) {
            supply = breathing.supply(level, mount.power());
        }
        data.set(SIGNAL, state.getValue(Signal.PROPERTY).ordinal());
        data.set(ENDLESS, supply.endless() ? 1 : 0);
        set(STORED, supply.stored());
        set(CAPACITY, supply.capacity());
        if (block instanceof ShieldBlock) {
            long[] report = ShieldBlock.report(level, pos);
            data.set(KIND, SHIELD);
            data.set(RADIUS, state.getValue(ShieldBlock.RADIUS));
            data.set(STOPS, state.getValue(ShieldBlock.STOPS).ordinal());
            data.set(ENTITIES, state.getValue(ShieldBlock.ENTITIES) ? 1 : 0);
            data.set(STATE, (int) report[0]);
            data.set(SECONDS, (int) Math.ceilDiv(report[1], 20L));
            data.set(BLOCKS, (int) Math.min(32767, ShieldBlock.blocks(level, pos)));
            set(USE, report[2]);
            return;
        }
        boolean works = state.getValue(Signal.PROPERTY).works(level.hasNeighborSignal(pos));
        long blocks = breathing.held(level, pos);
        boolean fills = breathing.fills(level, state);
        data.set(KIND, fills ? OXYGEN : CONTAINMENT);
        data.set(STATE, (!works ? ShieldBlock.State.SWITCHED_OFF : !breathing.holds(level, pos)
                ? ShieldBlock.State.NO_POWER : fills && blocks == 0 ? ShieldBlock.State.LEAKING
                : ShieldBlock.State.WORKING).ordinal());
        data.set(BLOCKS, (int) Math.min(32767, blocks));
        set(USE, Load.passive(blocks, 1, breathing.perBlock()));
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
        boolean shield = block instanceof ShieldBlock;
        BlockState now = switch (button) {
            case LESS_RADIUS, MORE_RADIUS -> shield ? state.setValue(ShieldBlock.RADIUS, Math.clamp(
                    state.getValue(ShieldBlock.RADIUS) + (button == MORE_RADIUS ? 1 : -1), 3, 12)) : null;
            case NEXT_STOPS -> shield ? state.cycle(ShieldBlock.STOPS) : null;
            case TOGGLE_ENTITIES -> shield ? state.cycle(ShieldBlock.ENTITIES) : null;
            case NEXT_SIGNAL -> state.cycle(Signal.PROPERTY);
            default -> null;
        };
        if (now == null) {
            return false;
        }
        level.setBlock(pos, now, Block.UPDATE_CLIENTS);
        // Only a change of whether it works is worth a look, which pays two seconds ahead.
        Breathing breathing = Breathing.of(level.getServer());
        if (!shield && now.getValue(Signal.PROPERTY).works(level.hasNeighborSignal(pos)) != breathing.holds(level, pos)) {
            breathing.look(level, pos, now);
        }
        return true;
    }

    private boolean stillThere() {
        return level.isLoaded(pos) && level.getBlockState(pos).is(block);
    }

    @Override
    public boolean stillValid(Player player) {
        return level == null || player.level() == level && stillThere()
                && player.blockPosition().closerThan(pos, NEAR);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }
}
