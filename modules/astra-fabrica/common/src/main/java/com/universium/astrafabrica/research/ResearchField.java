package com.universium.astrafabrica.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.machine.MachineInput;
import com.universium.astrafabrica.machine.MachineKind;
import com.universium.astrafabrica.machine.MachineRecipe;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/**
 * A field of research, as data: what an attempt takes beside the lab sample and the blank card, what it costs, how
 * likely it succeeds and which technologies it can give.
 */
public record ResearchField(List<MachineRecipe.Amount> samples, Optional<MachineRecipe.FluidAmount> fluid,
                            List<Card> cards, float chance, int power, int time, List<Prototype> prototypes)
        implements Recipe<MachineInput> {
    /** A thing a field can give in place of a card; one of a mod that is not installed is left out. */
    public record Prototype(Identifier item, int weight) {
        static final Codec<Prototype> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                Identifier.CODEC.fieldOf("item").forGetter(Prototype::item),
                Codec.intRange(1, 1000).optionalFieldOf("weight", 1).forGetter(Prototype::weight)
        ).apply(fields, Prototype::new));
    }

    /** A technology a field gives, and how likely beside the others of the field. */
    public record Card(Identifier technology, int weight) {
        static final Codec<Card> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                Identifier.CODEC.fieldOf("technology").forGetter(Card::technology),
                Codec.intRange(1, 1000).optionalFieldOf("weight", 1).forGetter(Card::weight)
        ).apply(fields, Card::new));
    }

    public static RecipeSerializer<ResearchField> serializer() {
        MapCodec<ResearchField> codec = RecordCodecBuilder.mapCodec(fields -> fields.group(
                MachineRecipe.Amount.CODEC.listOf(0, MachineKind.LABORATORY.inputs - 2).optionalFieldOf("samples", List.of())
                        .forGetter(ResearchField::samples),
                MachineRecipe.FluidAmount.CODEC.optionalFieldOf("fluid").forGetter(ResearchField::fluid),
                Card.CODEC.listOf(1, 16).fieldOf("cards").forGetter(ResearchField::cards),
                Codec.floatRange(0, 1).fieldOf("chance").forGetter(ResearchField::chance),
                Codec.intRange(0, 30_000).fieldOf("power").forGetter(ResearchField::power),
                Codec.intRange(1, 1_000_000).fieldOf("time").forGetter(ResearchField::time),
                Prototype.CODEC.listOf(0, 16).optionalFieldOf("prototypes", List.of())
                        .forGetter(ResearchField::prototypes)
        ).apply(fields, ResearchField::new));
        return new RecipeSerializer<>(codec, ByteBufCodecs.fromCodecWithRegistries(codec.codec()));
    }

    @Override
    public boolean matches(MachineInput input, Level level) {
        return MachineRecipe.takes(samples, input.items()) != null;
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
    public RecipeSerializer<ResearchField> getSerializer() {
        return Content.researchSerializer.get();
    }

    @Override
    public RecipeType<ResearchField> getType() {
        return Content.researchRecipes.get();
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
