package com.universium.astrafabrica.machine;

import net.minecraft.resources.Identifier;
import com.universium.astrafabrica.fluid.Tanks;
import com.mojang.serialization.DataResult;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.codec.HolderSetCodec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.material.Fluid;
import java.util.Optional;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.universium.astrafabrica.Content;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A recipe of a machine: how much of what it takes, what comes of it, the energy of each tick and how many ticks. Other
 * mods give their parts such recipes in data alone, as {@code astrafabrica:pressing} and the like.
 */
public record MachineRecipe(MachineKind kind, List<Amount> items, List<FluidAmount> fluids,
                            List<ItemStackTemplate> results, Optional<FluidResult> fluidResult,
                            Optional<Identifier> card, int power, int time) implements Recipe<MachineInput> {
    /** So much of one fluid, or of any of a tag, in thousandths of a bucket. */
    public record FluidAmount(HolderSet<Fluid> fluid, int amount) {
        public static final Codec<FluidAmount> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                HolderSetCodec.create(Registries.FLUID, BuiltInRegistries.FLUID.holderByNameCodec(), false).fieldOf("fluid").forGetter(FluidAmount::fluid),
                Codec.intRange(1, 8000).fieldOf("amount").forGetter(FluidAmount::amount)
        ).apply(fields, FluidAmount::new));

        public boolean test(Fluid there) {
            return fluid.contains(there.builtInRegistryHolder());
        }
    }

    /** The fluid a batch makes. */
    public record FluidResult(Fluid fluid, int amount) {
        static final Codec<FluidResult> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                BuiltInRegistries.FLUID.byNameCodec().fieldOf("fluid").forGetter(FluidResult::fluid),
                Codec.intRange(1, 8000).fieldOf("amount").forGetter(FluidResult::amount)
        ).apply(fields, FluidResult::new));
    }

    /** So many of one ingredient; what is kept has to lie there and is not used up, as the template of a scan. */
    public record Amount(Ingredient item, int count, boolean keep) {
        public static final Codec<Amount> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                Ingredient.CODEC.fieldOf("item").forGetter(Amount::item),
                Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(Amount::count),
                Codec.BOOL.optionalFieldOf("keep", false).forGetter(Amount::keep)
        ).apply(fields, Amount::new));
    }

    public static RecipeSerializer<MachineRecipe> serializer(MachineKind kind) {
        MapCodec<MachineRecipe> codec = RecordCodecBuilder.<MachineRecipe>mapCodec(fields -> fields.group(
                Amount.CODEC.listOf(0, kind.inputs).optionalFieldOf("items", List.of()).forGetter(MachineRecipe::items),
                FluidAmount.CODEC.listOf(0, Math.max(kind.fluidInputs, 0)).optionalFieldOf("fluids", List.of())
                        .forGetter(MachineRecipe::fluids),
                ItemStackTemplate.CODEC.listOf(0, kind.outputs).optionalFieldOf("results", List.of())
                        .forGetter(MachineRecipe::results),
                FluidResult.CODEC.optionalFieldOf("fluid_result").forGetter(MachineRecipe::fluidResult),
                Identifier.CODEC.optionalFieldOf("card").forGetter(MachineRecipe::card),
                Codec.intRange(0, 100_000).fieldOf("power").forGetter(MachineRecipe::power),
                Codec.intRange(1, 32_000).fieldOf("time").forGetter(MachineRecipe::time)
        ).apply(fields, (items, fluids, results, fluidResult, card, power, time) -> new MachineRecipe(kind, items,
                fluids, results, fluidResult, card, power, time))).validate(recipe -> recipe.sound());
        return new RecipeSerializer<>(codec, ByteBufCodecs.fromCodecWithRegistries(codec.codec()));
    }

    private DataResult<MachineRecipe> sound() {
        if (items.isEmpty() && fluids.isEmpty()) {
            return DataResult.error(() -> "a recipe of a machine takes something");
        }
        if (results.isEmpty() && fluidResult.isEmpty()) {
            return DataResult.error(() -> "a recipe of a machine makes something");
        }
        if (fluidResult.isPresent() && kind.fluidOutputs == 0) {
            return DataResult.error(() -> "this machine has no tank for a fluid it would make");
        }
        if (card.isPresent() && kind.cards == 0) {
            return DataResult.error(() -> "this machine has no place for a technology card");
        }
        return DataResult.success(this);
    }

    /**
     * How much to take from each filled tank for one batch, or null when what they hold is not enough.
     */
    public int @Nullable [] drains(Tanks tanks) {
        return drains(fluids, tanks);
    }

    /** As {@link #drains(Tanks)}, for any amounts of fluids. */
    public static int @Nullable [] drains(List<FluidAmount> fluids, Tanks tanks) {
        int[] taken = new int[tanks.inputs()];
        for (FluidAmount amount : fluids) {
            boolean found = false;
            for (int i = 0; i < tanks.inputs() && !found; i++) {
                Tanks.Held there = tanks.held(i);
                if (!there.isEmpty() && amount.test(there.fluid()) && there.amount() - taken[i] >= amount.amount()) {
                    taken[i] += amount.amount();
                    found = true;
                }
            }
            if (!found) {
                return null;
            }
        }
        return taken;
    }

    /** As {@link #takes}, with nothing taken from the places of what is kept. */
    public int @Nullable [] uses(List<ItemStack> places) {
        int[] taken = takes(places);
        if (taken == null) {
            return null;
        }
        int[] kept = new int[places.size()];
        for (Amount amount : items) {
            int missing = amount.keep() ? amount.count() : 0;
            for (int i = 0; i < places.size() && missing > 0; i++) {
                if (amount.item().test(places.get(i))) {
                    int some = Math.min(missing, taken[i] - kept[i]);
                    kept[i] += Math.max(some, 0);
                    missing -= Math.max(some, 0);
                }
            }
        }
        for (int i = 0; i < taken.length; i++) {
            taken[i] -= kept[i];
        }
        return taken;
    }

    /**
     * How many to take from each place for one batch, or null when what lies there is not enough. Several places may
     * hold the same thing, and one place is not counted for two ingredients.
     */
    public int @Nullable [] takes(List<ItemStack> places) {
        return takes(items, places);
    }

    /** As {@link #takes(List)}, for any amounts of items. */
    public static int @Nullable [] takes(List<Amount> items, List<ItemStack> places) {
        int[] taken = new int[places.size()];
        for (Amount amount : items) {
            int missing = amount.count();
            for (int i = 0; i < places.size() && missing > 0; i++) {
                ItemStack there = places.get(i);
                if (!there.isEmpty() && amount.item().test(there)) {
                    int some = Math.min(missing, there.getCount() - taken[i]);
                    taken[i] += some;
                    missing -= some;
                }
            }
            if (missing > 0) {
                return null;
            }
        }
        return taken;
    }

    @Override
    public boolean matches(MachineInput input, Level level) {
        return takes(input.items()) != null;
    }

    @Override
    public ItemStack assemble(MachineInput input) {
        return results.isEmpty() ? ItemStack.EMPTY : results.get(0).create();
    }

    /** Not of the recipe book, which is of crafting tables and furnaces. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return "";
    }

    @Override
    public RecipeSerializer<MachineRecipe> getSerializer() {
        return Content.machineSerializers.get(kind).get();
    }

    @Override
    public RecipeType<MachineRecipe> getType() {
        return Content.machineRecipes.get(kind).get();
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return Content.machineCategory.get();
    }
}
