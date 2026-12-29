package com.universium.astrafabrica.research;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.core.Research;
import com.universium.astrafabrica.machine.MachineBlockEntity;
import com.universium.astrafabrica.machine.MachineKind;
import com.universium.astrafabrica.machine.MachineRecipe;
import com.universium.astrafabrica.tech.TechnologyCard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.DoubleSupplier;
import java.util.stream.Collectors;

/**
 * The research laboratory. An attempt takes its samples once and draws its result at that moment; breaking the block,
 * a reload or a changed field alter neither. The samples are gone from the start, so nothing gives them back.
 */
public class ResearchBlockEntity extends MachineBlockEntity {
    private @Nullable Identifier field;
    private final Map<Identifier, Integer> failures = new LinkedHashMap<>();
    private final Set<Identifier> known = new LinkedHashSet<>();
    private ResearchState.@Nullable Attempt attempt;
    /** Whether the next attempts make a thing instead of a card. */
    private boolean prototype;
    /** Where the rolls come from; a test puts its own here. */
    public @Nullable DoubleSupplier rolls;

    public ResearchBlockEntity(BlockPos pos, BlockState state) {
        super(MachineKind.LABORATORY, pos, state);
    }

    private record Fields(List<Identifier> order, Map<Identifier, ResearchField> fields, Set<Identifier> used) {
    }

    private static final Map<RecipeManager, Fields> FIELDS = new WeakHashMap<>();

    /** The fields of the data in one order, and the technologies some recipe asks for. */
    private static Fields fields(RecipeManager manager) {
        return FIELDS.computeIfAbsent(manager, key -> {
            Map<Identifier, ResearchField> fields = new LinkedHashMap<>();
            manager.getRecipes().stream()
                    .filter(holder -> holder.value() instanceof ResearchField)
                    .sorted(Comparator.<RecipeHolder<?>, Identifier>comparing(holder -> holder.id().identifier()))
                    .forEach(holder -> fields.put(holder.id().identifier(), (ResearchField) holder.value()));
            Set<Identifier> used = manager.getRecipes().stream()
                    .map(holder -> holder.value() instanceof MachineRecipe recipe ? recipe.card() : Optional.<Identifier>empty())
                    .flatMap(Optional::stream).collect(Collectors.toSet());
            return new Fields(List.copyOf(fields.keySet()), fields, used);
        });
    }

    /** Whether the laboratory, and later an archive, has this technology already. */
    public boolean found(Identifier technology) {
        return known.contains(technology) || archived().contains(technology);
    }

    private List<ResearchField.Card> candidates(Fields all, ResearchField chosen) {
        return chosen.cards().stream()
                .filter(card -> all.used().contains(card.technology()) && !found(card.technology())).toList();
    }

    public @Nullable Identifier field() {
        return attempt != null ? attempt.field() : field;
    }

    public @Nullable ResearchField chosen() {
        Identifier id = field();
        return id == null || !(level instanceof ServerLevel server) ? null
                : fields(server.getServer().getRecipeManager()).fields().get(id);
    }

    /** The cards an attempt in the chosen field can give now. */
    public List<Identifier> possible() {
        ResearchField chosen = chosen();
        return chosen == null ? List.of()
                : candidates(fields(((ServerLevel) level).getServer().getRecipeManager()), chosen).stream()
                .map(ResearchField.Card::technology).toList();
    }

    public int failures() {
        Identifier id = field();
        return id == null ? 0 : failures.getOrDefault(counter(id, prototype()), 0);
    }

    /** Prototypes count their failures apart from cards. */
    private static Identifier counter(Identifier field, boolean prototype) {
        return prototype ? field.withSuffix("/prototype") : field;
    }

    /** What the chosen field can make here: the listed things that are installed. */
    public List<ResearchField.Prototype> prototypes() {
        ResearchField chosen = chosen();
        return chosen == null ? List.of() : chosen.prototypes().stream()
                .filter(one -> BuiltInRegistries.ITEM.containsKey(one.item())).toList();
    }

    /** Whether the next attempt, or the one under way, makes a prototype. */
    public boolean prototype() {
        return attempt != null ? attempt.prototype() : prototype && !prototypes().isEmpty();
    }

    /** Switches between cards and prototypes, where the field has any; an attempt under way keeps its own. */
    public boolean switchMode() {
        if (attempt != null || prototypes().isEmpty()) {
            return false;
        }
        prototype = !prototype();
        setChanged();
        return true;
    }

    /** Goes to the next field or the one before; an attempt under way keeps its own. */
    public void choose(int step) {
        if (attempt != null || !(level instanceof ServerLevel server)) {
            return;
        }
        List<Identifier> order = fields(server.getServer().getRecipeManager()).order();
        if (order.isEmpty()) {
            return;
        }
        int at = field == null ? (step > 0 ? -1 : 0) : order.indexOf(field);
        field = order.get(Math.floorMod(at + step, order.size()));
        setChanged();
    }

    public void choose(Identifier id) {
        if (attempt == null) {
            field = id;
            setChanged();
        }
    }

    @Override
    protected void start(ServerLevel level) {
        Fields all = fields(level.getServer().getRecipeManager());
        ResearchField chosen = field == null ? null : all.fields().get(field);
        if (chosen == null) {
            status = Status.NO_FIELD;
            return;
        }
        boolean thing = prototype();
        List<Identifier> ids;
        int[] weights;
        if (thing) {
            ids = prototypes().stream().map(ResearchField.Prototype::item).toList();
            weights = prototypes().stream().mapToInt(ResearchField.Prototype::weight).toArray();
        } else {
            List<ResearchField.Card> candidates = candidates(all, chosen);
            ids = candidates.stream().map(ResearchField.Card::technology).toList();
            weights = candidates.stream().mapToInt(ResearchField.Card::weight).toArray();
        }
        if (ids.isEmpty()) {
            status = Status.ALL_KNOWN;
            return;
        }
        List<MachineRecipe.Amount> needed = new ArrayList<>(chosen.samples());
        needed.add(new MachineRecipe.Amount(Ingredient.of(BuiltInRegistries.ITEM.getValue(Content.id("lab_sample"))),
                1, false));
        if (!thing) {
            needed.add(new MachineRecipe.Amount(Ingredient.of(Content.blankCard.get()), 1, false));
        }
        List<ItemStack> places = items.subList(0, kind.inputs);
        int[] takes = MachineRecipe.takes(needed, places);
        int[] drains = MachineRecipe.drains(chosen.fluid().map(List::of).orElse(List.of()), tanks());
        if (takes == null || drains == null) {
            status = Status.NO_SAMPLES;
            return;
        }
        // Success or not, the output has to be empty: what fits beside something would tell the result.
        if (!items.get(kind.inputs).isEmpty()) {
            status = Status.NO_ROOM;
            return;
        }
        for (int i = 0; i < drains.length; i++) {
            if (drains[i] > 0) {
                tanks().take(i, tanks().held(i).fluid(), drains[i], false);
            }
        }
        for (int i = 0; i < takes.length; i++) {
            if (takes[i] > 0) {
                places.get(i).shrink(takes[i]);
            }
        }
        DoubleSupplier roll = rolls != null ? rolls : level.getRandom()::nextDouble;
        int drawn = Research.draw(chosen.chance(), failures.getOrDefault(counter(field, thing), 0),
                roll.getAsDouble(), roll.getAsDouble(), weights);
        resume(new ResearchState.Attempt(UUID.randomUUID(), field,
                drawn < 0 ? Optional.empty() : Optional.of(ids.get(drawn)), chosen.power(), chosen.time(),
                chosen.time(), thing));
        status = Status.WORKING;
        setChanged();
    }

    private void resume(ResearchState.Attempt one) {
        attempt = one;
        making.clear();
        if (!one.prototype()) {
            making.add(one.card().map(TechnologyCard::of).orElseGet(() -> new ItemStack(Content.blankCard.get())));
        } else if (one.card().isPresent()) {
            // A plain thing, with nothing of anybody in it.
            making.add(new ItemStack(BuiltInRegistries.ITEM.getValue(one.card().get())));
        }
        power = one.power();
        time = one.time();
        left = one.left();
    }

    @Override
    protected void finish() {
        super.finish();
        if (attempt == null) {
            return;
        }
        Identifier counter = counter(attempt.field(), attempt.prototype());
        if (attempt.card().isPresent()) {
            if (!attempt.prototype()) {
                known.add(attempt.card().get());
            }
            failures.remove(counter);
        } else {
            failures.merge(counter, 1, Integer::sum);
        }
        attempt = null;
    }

    private ResearchState state() {
        return new ResearchState(Optional.ofNullable(field), Map.copyOf(failures), List.copyOf(known),
                Optional.ofNullable(attempt).map(one -> new ResearchState.Attempt(one.id(), one.field(), one.card(),
                        one.power(), one.time(), left, one.prototype())), prototype);
    }

    private void restore(ResearchState state) {
        field = state.field().orElse(null);
        failures.clear();
        failures.putAll(state.failures());
        known.clear();
        known.addAll(state.known());
        attempt = null;
        prototype = state.prototype();
        state.attempt().ifPresent(this::resume);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.read("research", ResearchState.CODEC).ifPresent(this::restore);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("research", ResearchState.CODEC, state());
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        ResearchState state = components.get(Content.research.get());
        if (state != null) {
            restore(state);
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        ResearchState state = state();
        if (state.field().isPresent() || !state.failures().isEmpty() || !state.known().isEmpty()
                || state.attempt().isPresent() || state.prototype()) {
            components.set(Content.research.get(), state);
        }
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        output.discard("research");
    }
}
