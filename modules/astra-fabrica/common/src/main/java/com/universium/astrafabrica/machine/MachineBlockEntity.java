package com.universium.astrafabrica.machine;

import net.minecraft.world.level.material.Fluid;
import java.util.Collections;
import java.util.LinkedHashMap;
import com.universium.astrafabrica.archive.ArchiveNetwork;
import com.universium.astrafabrica.archive.Owner;
import java.util.Set;
import com.universium.astrafabrica.tech.TechnologyCard;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleContainer;
import org.jspecify.annotations.Nullable;
import java.util.Comparator;
import com.universium.astrafabrica.fluid.FluidStore;
import com.universium.astrafabrica.fluid.Tanks;
import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.Containers;
import net.minecraft.world.item.crafting.RecipeManager;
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
public class MachineBlockEntity extends BlockEntity implements WorldlyContainer, EnergyStore, FluidStore {
    /** Ticks between two looks for a recipe while nothing has changed. */
    private static final int AGAIN = 40;

    /** What each tank of a machine holds: eight buckets. */
    public static final int TANK = 8 * Tanks.BUCKET;

    protected final MachineKind kind;
    /** The inputs, then the outputs. */
    protected final NonNullList<ItemStack> items;
    /** Kept apart from the rest, where no pipe or hopper reaches. */
    private final SimpleContainer cards;
    private final Tanks tanks;
    /** The fluid the batch under way makes; empty when it makes none. */
    private Tanks.Held pouring = Tanks.Held.NOTHING;
    private long energy;
    /** What the batch under way took and what it makes; both empty when there is none. */
    private final List<ItemStack> taken = new ArrayList<>();
    protected final List<ItemStack> making = new ArrayList<>();
    protected int power;
    protected int time;
    protected int left;
    private boolean changed = true;

    public MachineBlockEntity(MachineKind kind, BlockPos pos, BlockState state) {
        super(Content.machines.get(kind).get(), pos, state);
        this.kind = kind;
        items = NonNullList.withSize(kind.inputs + kind.outputs, ItemStack.EMPTY);
        cards = new SimpleContainer(kind.cards) {
            @Override
            public void setChanged() {
                super.setChanged();
                MachineBlockEntity.this.setChanged();
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        };
        tanks = new Tanks(kind.fluidInputs, kind.fluidOutputs, TANK, false, this::setChanged);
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

    /** What a machine waits for, or nothing while it works. */
    public enum Status {
        IDLE, WORKING, NO_POWER, NO_CARD, NO_ROOM, NO_FIELD, ALL_KNOWN, NO_SAMPLES, RECIPE_GONE
    }

    protected Status status = Status.IDLE;
    /** The key of the card a recipe lies ready for, while the status says so. */
    private @Nullable Identifier missing;

    public Status status() {
        return status;
    }

    public @Nullable Identifier missingCard() {
        return missing;
    }

    public SimpleContainer cards() {
        return cards;
    }

    /** Who placed the machine, which decides which archives serve it. */
    private @Nullable Owner owner;

    public @Nullable Owner owner() {
        return owner;
    }

    public void own(Owner owner) {
        this.owner = owner;
        setChanged();
    }

    /** Puts a stack into what stands at a place, through its side, and tells how much of it went. Each loader sets it. */
    public interface Pipes {
        int push(ServerLevel level, BlockPos pos, Direction side, ItemStack stack);
    }

    public static Pipes pipes;

    /** As {@link Pipes}, of a fluid in thousandths of a bucket. */
    public interface Pours {
        int pour(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, int amount);
    }

    public static Pours pours;

    /** The face the last batch was handed over through; what it makes goes back that way. */
    private @Nullable Direction returns;

    /** Ticks between two pushes of products. */
    private static final int PUSH = 10;

    private final Face[] faces = new Face[Direction.values().length];
    /** The recipe the machine was told to keep to, and the last one it started. */
    private @Nullable Identifier locked;
    private @Nullable Identifier last;

    /** What is asked without a face is not held back by one. */
    public Face face(@Nullable Direction side) {
        return side == null || faces[side.ordinal()] == null ? Face.BOTH : faces[side.ordinal()];
    }

    public void face(Direction side, Face face) {
        faces[side.ordinal()] = face;
        setChanged();
    }

    public @Nullable Identifier locked() {
        return locked;
    }

    /** Whether the machine can be held to a recipe at all. */
    public boolean locks() {
        return kind == MachineKind.PRESS || kind == MachineKind.PROCESSOR || kind == MachineKind.FABRICATOR;
    }

    /** Holds the machine to the recipe it last worked, or lets it go again. False when there is none to hold to. */
    public boolean toggleLock() {
        if (!locks() || locked == null && last == null) {
            return false;
        }
        locked = locked == null ? last : null;
        setChanged();
        return true;
    }

    private void push(ServerLevel level) {
        for (Direction side : Direction.values()) {
            if (face(side) != Face.OUT && !(side == returns && face(side).out()) || pipes == null) {
                continue;
            }
            BlockPos beside = worldPosition.relative(side);
            if (!level.isLoaded(beside)) {
                continue;
            }
            for (int i = kind.inputs; i < items.size(); i++) {
                ItemStack stack = items.get(i);
                if (stack.isEmpty()) {
                    continue;
                }
                int moved = pipes.push(level, beside, side.getOpposite(), stack.copy());
                if (moved > 0) {
                    stack.shrink(moved);
                    setChanged();
                }
            }
            for (int i = tanks.inputs(); i < tanks.size(); i++) {
                Tanks.Held held = tanks.held(i);
                if (!held.isEmpty()) {
                    int moved = pours.pour(level, beside, side.getOpposite(), held.fluid(), held.amount());
                    if (moved > 0) {
                        tanks.take(i, held.fluid(), moved, false);
                    }
                }
            }
        }
    }

    /** What the archives in reach know for this machine. */
    protected Set<Identifier> archived() {
        return level instanceof ServerLevel server ? ArchiveNetwork.known(server, worldPosition, owner) : Set.of();
    }

    /** Whether a card of the technology is at hand. Asked when a batch starts and not again. */
    public boolean knows(Identifier technology) {
        for (int i = 0; i < cards.getContainerSize(); i++) {
            if (technology.equals(TechnologyCard.keyOf(cards.getItem(i)))) {
                return true;
            }
        }
        return archived().contains(technology);
    }

    @Override
    public Tanks tanks() {
        return tanks;
    }

    public MenuProvider menus() {
        return new SimpleMenuProvider((id, inventory, player) -> new MachineMenu(id, inventory, this),
                Component.translatable("block.astrafabrica." + kind.block));
    }

    /** One tick of work, which the block gives it. */
    public void tick() {
        ServerLevel level = (ServerLevel) this.level;
        if (level.getGameTime() % PUSH == 0) {
            push(level);
        }
        if (time == 0 && (changed || level.getGameTime() % AGAIN == 0)) {
            changed = false;
            start(level);
        }
        if (time == 0) {
            return;
        }
        if (energy < power) {
            draw(level, power - energy);
        }
        if (energy < power) {
            status = Status.NO_POWER;
            return;
        }
        status = Status.WORKING;
        energy -= power;
        if (--left <= 0) {
            finish();
        } else {
            keep();
        }
    }

    /** Has the world save the machine, without a look for recipes: only what lies in it can start a batch. */
    private void keep() {
        super.setChanged();
    }

    protected void start(ServerLevel level) {
        status = Status.IDLE;
        missing = null;
        List<ItemStack> places = items.subList(0, kind.inputs);
        if (kind == MachineKind.SCANNER && copy(places)) {
            return;
        }
        Map<Identifier, MachineRecipe> known = recipes(level.getServer().getRecipeManager(), kind);
        if (locked != null && !known.containsKey(locked)) {
            // Never another recipe in its stead.
            status = Status.RECIPE_GONE;
            return;
        }
        for (var entry : known.entrySet()) {
            MachineRecipe recipe = entry.getValue();
            if (locked != null && !locked.equals(entry.getKey())) {
                continue;
            }
            int[] takes = recipe.uses(places);
            int[] drains = takes == null ? null : recipe.drains(tanks);
            if (drains == null) {
                continue;
            }
            List<ItemStack> results = recipe.results().stream().map(result -> result.create()).toList();
            Tanks.Held fluid = recipe.fluidResult().map(made -> new Tanks.Held(made.fluid(), made.amount()))
                    .orElse(Tanks.Held.NOTHING);
            if (recipe.card().isPresent() && !knows(recipe.card().get())) {
                if (status == Status.IDLE) {
                    status = Status.NO_CARD;
                    missing = recipe.card().get();
                }
                continue;
            }
            if (!fits(results) || !room(fluid)) {
                status = Status.NO_ROOM;
                continue;
            }
            for (int i = 0; i < drains.length; i++) {
                if (drains[i] > 0) {
                    tanks.take(i, tanks.held(i).fluid(), drains[i], false);
                }
            }
            pouring = fluid;
            for (int i = 0; i < takes.length; i++) {
                if (takes[i] > 0) {
                    taken.add(places.get(i).split(takes[i]));
                }
            }
            making.addAll(results);
            last = entry.getKey();
            power = recipe.power();
            time = recipe.time();
            left = time;
            status = Status.WORKING;
            missing = null;
            setChanged();
            return;
        }
    }

    /** What the assignment gives a copy of a card: 125 FE a tick for 40 ticks. */
    private static final int COPY_POWER = 125;
    private static final int COPY_TIME = 40;

    /** A card as the template and a blank one make a second card like it; the first stays. */
    private boolean copy(List<ItemStack> places) {
        Identifier key = null;
        int blank = -1;
        for (int i = 0; i < places.size(); i++) {
            Identifier found = TechnologyCard.keyOf(places.get(i));
            if (found != null) {
                key = found;
            } else if (places.get(i).is(Content.blankCard.get())) {
                blank = i;
            }
        }
        if (key == null || blank < 0) {
            return false;
        }
        List<ItemStack> results = List.of(TechnologyCard.of(key));
        if (!fits(results)) {
            status = Status.NO_ROOM;
            return true;
        }
        taken.add(places.get(blank).split(1));
        making.addAll(results);
        power = COPY_POWER;
        time = COPY_TIME;
        left = time;
        status = Status.WORKING;
        setChanged();
        return true;
    }

    /** The recipes of each kind, looked for once: a reload of data makes a new manager. */
    private static final Map<RecipeManager, Map<MachineKind, Map<Identifier, MachineRecipe>>> RECIPES = new WeakHashMap<>();

    /** In one order every time: what asks for more goes first, then by name. */
    private static Map<Identifier, MachineRecipe> recipes(RecipeManager manager, MachineKind kind) {
        return RECIPES.computeIfAbsent(manager, key -> new EnumMap<>(MachineKind.class))
                .computeIfAbsent(kind, key -> {
                    Map<Identifier, MachineRecipe> found = new LinkedHashMap<>();
                    manager.getRecipes().stream()
                            .filter(holder -> holder.value() instanceof MachineRecipe machine && machine.kind() == key)
                            .sorted(Comparator.<RecipeHolder<?>>comparingInt(holder -> -asks((MachineRecipe) holder.value()))
                                    .thenComparing(holder -> holder.id().identifier()))
                            .forEach(holder -> found.put(holder.id().identifier(), (MachineRecipe) holder.value()));
                    return found;
                });
    }

    private static int asks(MachineRecipe recipe) {
        return recipe.items().size() + recipe.fluids().size();
    }

    /** Whether the tank of what is made takes this much more. */
    private boolean room(Tanks.Held fluid) {
        if (fluid.isEmpty()) {
            return true;
        }
        Tanks.Held there = tanks.held(tanks.inputs());
        return there.isEmpty() ? fluid.amount() <= tanks.capacity()
                : there.fluid() == fluid.fluid() && there.amount() + fluid.amount() <= tanks.capacity();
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

    protected void finish() {
        List<ItemStack> outputs = items.subList(kind.inputs, items.size());
        // Only the machine fills its outputs, so what fitted at the start fits still.
        making.forEach(result -> put(outputs, result));
        making.clear();
        taken.clear();
        if (!pouring.isEmpty()) {
            int out = tanks.inputs();
            tanks.set(out, new Tanks.Held(pouring.fluid(), tanks.held(out).amount() + pouring.amount()));
            pouring = Tanks.Held.NOTHING;
        }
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

    /** Broken mid-batch, the machine gives back what the batch took. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        taken.forEach(stack -> Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack));
        taken.clear();
        Containers.dropContents(level, pos, cards);
        cards.clearContent();
    }

    /** Held to a recipe, a tank takes from pipes only a fluid of that recipe, and each into one tank. */
    @Override
    public boolean wants(int tank, Fluid fluid) {
        if (locked == null) {
            return true;
        }
        if (!(level instanceof ServerLevel server)) {
            return false;
        }
        MachineRecipe recipe = recipes(server.getServer().getRecipeManager(), kind).get(locked);
        if (recipe == null || recipe.fluids().stream().noneMatch(amount -> amount.test(fluid))) {
            return false;
        }
        return !tanks.held(tank).isEmpty() || IntStream.range(0, tanks.inputs())
                .noneMatch(other -> other != tank && tanks.held(other).fluid() == fluid);
    }

    /**
     * Takes a whole batch at once or nothing of it, as an autocrafter of another mod hands it over: only an empty,
     * idle machine, through a face that lets things in, and only what a recipe can start from.
     */
    public boolean deliver(Direction side, List<ItemStack> things, List<Tanks.Held> fluids) {
        if (!(level instanceof ServerLevel server) || time != 0 || !face(side).in()
                || items.subList(0, kind.inputs).stream().anyMatch(stack -> !stack.isEmpty())) {
            return false;
        }
        List<ItemStack> places = new ArrayList<>(Collections.nCopies(kind.inputs, ItemStack.EMPTY));
        if (!things.stream().allMatch(thing -> put(places, thing.copy()))) {
            return false;
        }
        List<Tanks.Held> before = tanks.snapshot();
        for (Tanks.Held fluid : fluids) {
            int left = fluid.amount();
            for (int i = 0; i < tanks.inputs() && left > 0; i++) {
                if (wants(i, fluid.fluid())) {
                    left -= tanks.insert(i, fluid.fluid(), left, false);
                }
            }
            if (left > 0) {
                tanks.restore(before);
                return false;
            }
        }
        // Nothing is taken that would then lie here, out of reach of who handed it over.
        boolean starts = recipes(server.getServer().getRecipeManager(), kind).entrySet().stream()
                .anyMatch(entry -> (locked == null || locked.equals(entry.getKey())) && ready(entry.getValue(), places));
        if (!starts) {
            tanks.restore(before);
            return false;
        }
        for (int i = 0; i < places.size(); i++) {
            items.set(i, places.get(i));
        }
        returns = side;
        setChanged();
        return true;
    }

    /** Whether a batch of the recipe could start on these now, energy aside. */
    private boolean ready(MachineRecipe recipe, List<ItemStack> places) {
        return recipe.uses(places) != null && recipe.drains(tanks) != null
                && (recipe.card().isEmpty() || knows(recipe.card().get()))
                && fits(recipe.results().stream().map(result -> result.create()).toList())
                && room(recipe.fluidResult().map(made -> new Tanks.Held(made.fluid(), made.amount()))
                .orElse(Tanks.Held.NOTHING));
    }

    @Override
    public boolean lets(Direction side, boolean in) {
        return in ? face(side).in() : face(side).out();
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
        keep();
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
        Face face = face(side);
        return IntStream.range(face.in() ? 0 : kind.inputs, face.out() ? items.size() : kind.inputs).toArray();
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return face(side).in() && canPlaceItem(slot, stack) && wanted(slot, stack);
    }

    /**
     * Held to a recipe, pipes and hoppers bring only what it takes, and each thing into one place, so that a part
     * that comes early cannot fill the places of the others.
     */
    private boolean wanted(int slot, ItemStack stack) {
        if (locked == null) {
            return true;
        }
        if (!(level instanceof ServerLevel server)) {
            return false;
        }
        MachineRecipe recipe = recipes(server.getServer().getRecipeManager(), kind).get(locked);
        if (recipe == null || recipe.items().stream().noneMatch(amount -> amount.item().test(stack))) {
            return false;
        }
        return !items.get(slot).isEmpty() || items.subList(0, kind.inputs).stream()
                .noneMatch(there -> !there.isEmpty() && ItemStack.isSameItemSameComponents(there, stack));
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot >= kind.inputs && face(side).out();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        int packed = input.getIntOr("faces", 0);
        for (int side = 0; side < faces.length; side++) {
            faces[side] = Face.values()[packed >> 2 * side & 3];
        }
        returns = input.getInt("returns").map(at -> Direction.values()[at]).orElse(null);
        locked = input.getString("locked").map(Identifier::tryParse).orElse(null);
        last = input.getString("last").map(Identifier::tryParse).orElse(null);
        items.clear();
        ContainerHelper.loadAllItems(input, items);
        energy = input.getLongOr("energy", 0);
        tanks.load(input);
        cards.clearContent();
        owner = input.read("owner", Owner.CODEC).orElse(null);
        input.child("cards").ifPresent(saved -> ContainerHelper.loadAllItems(saved, cards.getItems()));
        pouring = input.read("pouring", Tanks.Held.CODEC).orElse(Tanks.Held.NOTHING);
        taken.clear();
        input.read("taken", ItemStack.CODEC.listOf()).ifPresent(taken::addAll);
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
        int packed = 0;
        for (Direction side : Direction.values()) {
            packed |= face(side).ordinal() << 2 * side.ordinal();
        }
        output.putInt("faces", packed);
        if (returns != null) {
            output.putInt("returns", returns.ordinal());
        }
        if (locked != null) {
            output.putString("locked", locked.toString());
        }
        if (last != null) {
            output.putString("last", last.toString());
        }
        ContainerHelper.saveAllItems(output, items);
        output.putLong("energy", energy);
        if (owner != null) {
            output.store("owner", Owner.CODEC, owner);
        }
        tanks.save(output);
        ContainerHelper.saveAllItems(output.child("cards"), cards.getItems());
        if (time > 0) {
            output.store("taken", ItemStack.CODEC.listOf(), List.copyOf(taken));
            output.store("making", ItemStack.CODEC.listOf(), List.copyOf(making));
            if (!pouring.isEmpty()) {
                output.store("pouring", Tanks.Held.CODEC, pouring);
            }
            output.putInt("power", power);
            output.putInt("time", time);
            output.putInt("left", left);
        }
    }
}
