package com.universium.astrafabrica.stellar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.machine.MachineInput;
import com.universium.astrafabrica.machine.MachineRecipe;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/** What the stellar generator burns, as data: so much of a fluid gives so much FE a tick for so long. */
public record StellarFuel(MachineRecipe.FluidAmount fluid, int power, int time) implements Recipe<MachineInput> {
    public static RecipeSerializer<StellarFuel> serializer() {
        MapCodec<StellarFuel> codec = RecordCodecBuilder.mapCodec(fields -> fields.group(
                MachineRecipe.FluidAmount.CODEC.fieldOf("fluid").forGetter(StellarFuel::fluid),
                Codec.intRange(1, 1_000_000).fieldOf("power").forGetter(StellarFuel::power),
                Codec.intRange(1, 1_000_000).fieldOf("time").forGetter(StellarFuel::time)
        ).apply(fields, StellarFuel::new));
        return new RecipeSerializer<>(codec, ByteBufCodecs.fromCodecWithRegistries(codec.codec()));
    }

    @Override
    public boolean matches(MachineInput input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(MachineInput input) {
        return ItemStack.EMPTY;
    }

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
    public RecipeSerializer<StellarFuel> getSerializer() {
        return Content.stellarSerializer.get();
    }

    @Override
    public RecipeType<StellarFuel> getType() {
        return Content.stellarFuels.get();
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
