package com.universium.astranavis.menu;

import com.universium.astrafabrica.api.Windows;
import com.universium.astrafabrica.screen.Wide;
import com.universium.astranavis.Content;
import com.universium.astranavis.block.ModuleBlock;
import com.universium.astranavis.core.ModuleKind;
import com.universium.astranavis.item.UpgradeCard;
import com.universium.astranavis.ship.ModuleData;
import com.universium.astranavis.ship.Shipyard;
import com.universium.astranavis.ship.Upgrades;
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
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The window of a module: a place for each card, and what the module does with them. The cards are kept in the state
 * of the block; the two places only mirror it.
 */
public class UpgradeMenu extends AbstractContainerMenu {
    /** What the module is, as the window names its main number. */
    public static final int ENGINE = 0;
    public static final int GYROSCOPE = 1;
    public static final int STABILISER = 2;
    public static final int DRIVE = 3;

    public static final int KIND = 0;
    /** Numbers of two slots each: {@link Wide}. */
    public static final int MAIN = 1;
    public static final int UPRIGHT = 3;
    public static final int POWER = 5;
    public static final int SPEED = 7;
    private static final int SLOTS = 8;

    public static final int WIDTH = 176;
    public static final int HEIGHT = 178;
    public static final int CARDS_X = 8;
    public static final int CARDS_Y = 20;
    public static final int INVENTORY_Y = 96;
    private static final int NEAR = 8;
    private static final int CARDS = UpgradeCard.Kind.values().length;

    private final @Nullable ServerLevel level;
    private final @Nullable BlockPos pos;
    private final @Nullable Block block;
    private final SimpleContainer cards = new SimpleContainer(CARDS);
    private final ContainerData data = new SimpleContainerData(SLOTS);
    /** The tiers the two places last showed, to tell what a player moved from what changed in the world. */
    private final int[] shown = new int[CARDS];

    /** On a client. */
    public UpgradeMenu(int id, Inventory inventory) {
        this(id, inventory, null, null, null);
    }

    private UpgradeMenu(int id, Inventory inventory, @Nullable ServerLevel level, @Nullable BlockPos pos,
                        @Nullable Block block) {
        super(Content.upgradeMenu.get(), id);
        this.level = level;
        this.pos = pos;
        this.block = block;
        for (UpgradeCard.Kind kind : UpgradeCard.Kind.values()) {
            addSlot(new CardSlot(cards, kind, CARDS_X, CARDS_Y + kind.ordinal() * 20));
        }
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        addDataSlots(data);
        mirror();
    }

    public static void open(ServerPlayer player, ServerLevel level, BlockPos pos, Block block) {
        BlockPos at = pos.immutable();
        player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new UpgradeMenu(id, inventory, level, at, block),
                block.getName()));
    }

    public int get(int slot) {
        return data.get(slot);
    }

    public long wide(int slot) {
        return Wide.join(data.get(slot), data.get(slot + 1));
    }

    private void set(int slot, double value) {
        data.set(slot, Wide.low(Math.round(value)));
        data.set(slot + 1, Wide.high(Math.round(value)));
    }

    private boolean stillThere() {
        return level != null && level.isLoaded(pos) && level.getBlockState(pos).is(block);
    }

    /** Takes over what the block holds, when the two places still show what they were last told. */
    private void mirror() {
        if (!stillThere()) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        BlockState put = state;
        for (UpgradeCard.Kind kind : UpgradeCard.Kind.values()) {
            int slot = kind.ordinal();
            ItemStack stack = cards.getItem(slot);
            int held = stack.getItem() instanceof UpgradeCard card ? card.tier() : 0;
            int there = state.getValue(kind.property());
            if (held != shown[slot] && there == shown[slot]) {
                put = put.setValue(kind.property(), held);
                shown[slot] = held;
            } else if (there != shown[slot] || held != there) {
                cards.setItem(slot, there == 0 ? ItemStack.EMPTY : UpgradeCard.stack(kind, there));
                shown[slot] = there;
            }
        }
        if (put != state) {
            level.setBlock(pos, put, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void clicked(int slot, int button, ContainerInput input, Player player) {
        // Before, so that nobody takes a card another has just taken; after, so that the block has what was put in.
        mirror();
        super.clicked(slot, button, input, player);
        mirror();
    }

    @Override
    public void broadcastChanges() {
        mirror();
        if (stillThere()) {
            look();
        }
        super.broadcastChanges();
    }

    private void look() {
        BlockState state = level.getBlockState(pos);
        ModuleKind kind = Upgrades.kind(ModuleData.cached(level.getServer()), state);
        double main = 0;
        double upright = 0;
        double power = 0;
        int what = ENGINE;
        if (kind instanceof ModuleKind.Engine engine) {
            main = engine.thrust();
            upright = engine.hover();
            power = state.getValue(ModuleBlock.FACING).getAxis().isVertical() ? engine.hoverPower() : engine.power();
        } else if (kind instanceof ModuleKind.Gyroscope gyroscope) {
            what = GYROSCOPE;
            main = gyroscope.torque();
            power = gyroscope.power();
        } else if (kind instanceof ModuleKind.Stabiliser stabiliser) {
            what = STABILISER;
            main = stabiliser.force();
            power = stabiliser.power();
        } else if (kind instanceof ModuleKind.Drive drive) {
            what = DRIVE;
            main = drive.maxMass();
            power = drive.power();
        }
        data.set(KIND, what);
        set(MAIN, main);
        set(UPRIGHT, upright);
        set(POWER, power);
        data.set(SPEED, what == ENGINE ? (int) Shipyard.of(level.getServer()).spaceSpeed(Upgrades.strength(state)) : 0);
    }

    @Override
    public boolean stillValid(Player player) {
        // A block that is gone has dropped its cards: nothing more is taken from its window.
        return level == null || stillThere() && (Windows.reaches(this, player)
                || player.level() == level && player.blockPosition().closerThan(pos, NEAR));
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
        // Once is enough: asked again it would take what has just taken the place.
        return index < CARDS ? before : ItemStack.EMPTY;
    }

    private static final class CardSlot extends Slot {
        private final UpgradeCard.Kind kind;

        CardSlot(Container cards, UpgradeCard.Kind kind, int x, int y) {
            super(cards, kind.ordinal(), x, y);
            this.kind = kind;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.getItem() instanceof UpgradeCard card && card.kind() == kind;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
