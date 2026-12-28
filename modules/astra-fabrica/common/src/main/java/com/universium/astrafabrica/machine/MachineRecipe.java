package com.universium.astrafabrica.machine;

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
public record MachineRecipe(MachineKind kind, List<Amount> items, List<ItemStackTemplate> results, int power,
                            int time) implements Recipe<MachineInput> {
    /** So many of one ingredient. */
    public record Amount(Ingredient item, int count) {
        static final Codec<Amount> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                Ingredient.CODEC.fieldOf("item").forGetter(Amount::item),
                Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(Amount::count)
        ).apply(fields, Amount::new));
    }

    public static RecipeSerializer<MachineRecipe> serializer(MachineKind kind) {
        MapCodec<MachineRecipe> codec = RecordCodecBuilder.mapCodec(fields -> fields.group(
                Amount.CODEC.listOf(1, kind.inputs).fieldOf("items").forGetter(MachineRecipe::items),
                ItemStackTemplate.CODEC.listOf(1, kind.outputs).fieldOf("results").forGetter(MachineRecipe::results),
                Codec.intRange(0, 100_000).fieldOf("power").forGetter(MachineRecipe::power),
                Codec.intRange(1, 72_000).fieldOf("time").forGetter(MachineRecipe::time)
        ).apply(fields, (items, results, power, time) -> new MachineRecipe(kind, items, results, power, time)));
        return new RecipeSerializer<>(codec, ByteBufCodecs.fromCodecWithRegistries(codec.codec()));
    }

    /**
     * How many to take from each place for one batch, or null when what lies there is not enough. Several places may
     * hold the same thing, and one place is not counted for two ingredients.
     */
    public int @Nullable [] takes(List<ItemStack> places) {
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
        return results.get(0).create();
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
