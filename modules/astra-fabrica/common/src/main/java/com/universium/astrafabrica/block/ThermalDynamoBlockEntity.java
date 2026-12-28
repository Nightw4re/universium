package com.universium.astrafabrica.block;

import com.universium.astrafabrica.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.phys.Vec3;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.NonNullList;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * One place for fuel, which hoppers fill too. What it makes it keeps as an energy interface keeps what it is given, so
 * whatever draws on an interface draws on it, ships included; what stands beside it and takes power is given it.
 */
public class ThermalDynamoBlockEntity extends EnergyInterfaceBlockEntity implements WorldlyContainer {
    /** FE a tick while something burns. */
    public static final int RATE = 40;
    /** Coal burns 1600 ticks in a furnace and 1000 here; other fuel in proportion. */
    private static final int FURNACE_TICKS = 1600;
    private static final int COAL_TICKS = 1000;
    private static final int[] SLOT = {0};

    private final NonNullList<ItemStack> fuel = NonNullList.withSize(1, ItemStack.EMPTY);
    private int burning;

    public ThermalDynamoBlockEntity(BlockPos pos, BlockState state) {
        super(Content.dynamo.get(), pos, state);
    }

    void tick() {
        if (burning == 0 && stored() + RATE <= CAPACITY) {
            light();
        }
        if (burning > 0) {
            burning--;
            insert(RATE);
            setChanged();
        }
        give();
    }

    private void light() {
        ItemStack stack = fuel.get(0);
        if (!isFuel(stack)) {
            return;
        }
        int ticks = furnaceTicks(stack) * COAL_TICKS / FURNACE_TICKS;
        if (ticks <= 0) {
            return;
        }
        ItemStack one = stack.copyWithCount(1);
        stack.shrink(1);
        var left = one.getCraftingRemainder();
        if (stack.isEmpty() && left != null) {
            // A bucket stays behind.
            fuel.set(0, left.create());
        }
        burning = ticks;
        setChanged();
    }

    static boolean isFuel(ItemStack stack) {
        return stack.has(DataComponents.COOKING_FUEL);
    }

    /** How long a furnace would burn it; the game works that out as it does for its own furnaces. */
    private int furnaceTicks(ItemStack stack) {
        LootParams params = new LootParams.Builder((ServerLevel) level)
                .withParameter(LootContextParams.BLOCK_STATE, getBlockState())
                .withParameter(LootContextParams.BLOCK_ENTITY, this)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition))
                .withParameter(LootContextParams.CONTAINER, this)
                .create(LootContextParamSets.CONTAINER_PROCESS);
        return ResolvableInt.getFromItem(stack, DataComponents.COOKING_FUEL, CookingFuel::burnTime,
                new LootContext.Builder(params).create(Optional.empty()), 0);
    }

    private void give() {
        for (Direction side : Direction.values()) {
            if (stored() == 0) {
                return;
            }
            BlockPos beside = worldPosition.relative(side);
            // Two of them would only hand the same energy to and fro.
            if (level.isLoaded(beside) && !(level.getBlockEntity(beside) instanceof ThermalDynamoBlockEntity)) {
                store(stored() - CreativeSourceBlock.feed.push((ServerLevel) level, beside,
                        side.getOpposite(), stored()));
            }
        }
    }

    /** Moves as much of a stack of fuel in as there is room for. */
    public void feed(ItemStack stack) {
        ItemStack there = fuel.get(0);
        if (!isFuel(stack)
                || !there.isEmpty() && !ItemStack.isSameItemSameComponents(there, stack)) {
            return;
        }
        int moved = Math.min(stack.getCount(), stack.getMaxStackSize() - there.getCount());
        if (moved > 0) {
            fuel.set(0, stack.copyWithCount(there.getCount() + moved));
            stack.shrink(moved);
            setChanged();
        }
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return fuel.get(0).isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return fuel.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack taken = ContainerHelper.removeItem(fuel, slot, count);
        setChanged();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(fuel, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        fuel.set(slot, stack);
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return !isRemoved() && player.blockPosition().closerThan(worldPosition, 8);
    }

    @Override
    public void clearContent() {
        fuel.clear();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return isFuel(stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return SLOT;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return canPlaceItem(slot, stack);
    }

    /** A hopper takes out only what no longer burns, such as an emptied bucket. */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return !isFuel(stack);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        fuel.clear();
        ContainerHelper.loadAllItems(input, fuel);
        burning = input.getIntOr("burning", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, fuel);
        output.putInt("burning", burning);
    }
}
