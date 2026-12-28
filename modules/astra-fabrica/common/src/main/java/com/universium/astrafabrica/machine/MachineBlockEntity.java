package com.universium.astrafabrica.machine;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.block.CreativeSourceBlock;
import com.universium.astrafabrica.block.EnergyInterfaceBlockEntity;
import com.universium.astrafabrica.block.EnergyStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * A machine works one batch at a time. It starts only when what the batch makes fits into its outputs, which nothing
 * else fills, takes the inputs once and keeps what is to come of them: a reload, a changed recipe or an emptied input
 * changes nothing about a batch under way. Without energy a batch waits where it is.
 */
public class MachineBlockEntity extends BlockEntity implements WorldlyContainer, EnergyStore {
    /** Ticks between two looks for a recipe while nothing has changed. */
    private static final int AGAIN = 40;

    private final MachineKind kind;
    /** The inputs, then the outputs. */
    private final NonNullList<ItemStack> items;
    private long energy;
    /** What the batch under way makes; empty when there is none. */
    private final List<ItemStack> making = new ArrayList<>();
    private int power;
    private int time;
    private int left;
    private boolean changed = true;

    public MachineBlockEntity(MachineKind kind, BlockPos pos, BlockState state) {
        super(Content.machines.get(kind).get(), pos, state);
        this.kind = kind;
        items = NonNullList.withSize(kind.inputs + kind.outputs, ItemStack.EMPTY);
    }

    public MachineKind kind() {
        return kind;
    }

    /** Ticks done and ticks of the whole batch; both nought while there is none. */
    public int done() {
        return time - left;
    }

    public int time() {
        return time;
    }

    public MenuProvider menus() {
        return new SimpleMenuProvider((id, inventory, player) -> new MachineMenu(id, inventory, this),
                Component.translatable("block.astrafabrica." + kind.block));
    }

    void tick() {
        ServerLevel level = (ServerLevel) this.level;
        if (making.isEmpty() && (changed || level.getGameTime() % AGAIN == 0)) {
            changed = false;
            start(level);
        }
        if (making.isEmpty()) {
            return;
        }
        if (energy < power) {
            draw(level, power - energy);
        }
        if (energy < power) {
            return;
        }
        energy -= power;
        if (--left <= 0) {
            finish();
        }
        setChanged();
    }

    private void start(ServerLevel level) {
        List<ItemStack> places = items.subList(0, kind.inputs);
        for (RecipeHolder<?> holder : level.getServer().getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof MachineRecipe recipe) || recipe.kind() != kind) {
                continue;
            }
            int[] takes = recipe.takes(places);
            if (takes == null) {
                continue;
            }
            List<ItemStack> results = recipe.results().stream().map(result -> result.create()).toList();
            if (!fits(results)) {
                continue;
            }
            for (int i = 0; i < takes.length; i++) {
                if (takes[i] > 0) {
                    places.get(i).shrink(takes[i]);
                }
            }
            making.addAll(results);
            power = recipe.power();
            time = recipe.time();
            left = time;
            setChanged();
            return;
        }
    }

    /** Whether all of them would go into the outputs together. */
    private boolean fits(List<ItemStack> results) {
        List<ItemStack> room = new ArrayList<>(items.subList(kind.inputs, items.size()).stream()
                .map(ItemStack::copy).toList());
        return results.stream().allMatch(result -> put(room, result.copy()));
    }

    /** Puts a stack into the places, on what is like it first. False when some of it is left over. */
    private static boolean put(List<ItemStack> places, ItemStack stack) {
        for (ItemStack there : places) {
            if (!there.isEmpty() && ItemStack.isSameItemSameComponents(there, stack)) {
                int moved = Math.min(stack.getCount(), there.getMaxStackSize() - there.getCount());
                there.grow(moved);
                stack.shrink(moved);
            }
        }
        for (int i = 0; i < places.size() && !stack.isEmpty(); i++) {
            if (places.get(i).isEmpty()) {
                places.set(i, stack.split(stack.getMaxStackSize()));
            }
        }
        return stack.isEmpty();
    }

    private void finish() {
        List<ItemStack> outputs = items.subList(kind.inputs, items.size());
        // Only the machine fills its outputs, so what fitted at the start fits still.
        making.forEach(result -> put(outputs, result));
        making.clear();
        power = 0;
        time = 0;
        left = 0;
        changed = true;
    }

    /** What the interfaces and sources beside it give, as far as this much. */
    private void draw(ServerLevel level, long missing) {
        for (Direction side : Direction.values()) {
            if (missing <= 0) {
                return;
            }
            BlockPos beside = worldPosition.relative(side);
            if (!level.isLoaded(beside)) {
                continue;
            }
            if (level.getBlockState(beside).getBlock() instanceof CreativeSourceBlock) {
                insert(missing);
                return;
            }
            if (level.getBlockEntity(beside) instanceof EnergyInterfaceBlockEntity port) {
                long taken = insert(Math.min(missing, port.stored()));
                port.store(port.stored() - taken);
                missing -= taken;
            }
        }
    }

    @Override
    public long stored() {
        return energy;
    }

    @Override
    public long capacity() {
        return kind.energy;
    }

    @Override
    public void store(long energy) {
        this.energy = Math.clamp(energy, 0, kind.energy);
        setChanged();
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack taken = ContainerHelper.removeItem(items, slot, count);
        setChanged();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        setChanged();
    }

    @Override
    public void setChanged() {
        changed = true;
        super.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return !isRemoved() && player.blockPosition().closerThan(worldPosition, 8);
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot < kind.inputs;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return IntStream.range(0, items.size()).toArray();
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot >= kind.inputs;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items.clear();
        ContainerHelper.loadAllItems(input, items);
        energy = input.getLongOr("energy", 0);
        making.clear();
        input.read("making", ItemStack.CODEC.listOf()).ifPresent(making::addAll);
        power = input.getIntOr("power", 0);
        time = input.getIntOr("time", 0);
        left = input.getIntOr("left", 0);
        changed = true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items);
        output.putLong("energy", energy);
        if (!making.isEmpty()) {
            output.store("making", ItemStack.CODEC.listOf(), List.copyOf(making));
            output.putInt("power", power);
            output.putInt("time", time);
            output.putInt("left", left);
        }
    }
}
