package com.universium.astrafabrica;

import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * The recipes of the machines, which a client is not told of by the game itself: the server sends the types named here,
 * and the client keeps what came, for a recipe viewer to show.
 */
public final class SyncedRecipes {
    private static volatile List<RecipeHolder<?>> received = List.of();

    private SyncedRecipes() {
    }

    public static List<RecipeType<?>> types() {
        List<RecipeType<?>> types = new ArrayList<>();
        Content.machineRecipes.values().forEach(type -> types.add(type.get()));
        types.add(Content.researchRecipes.get());
        types.add(Content.stellarFuels.get());
        return types;
    }

    public static List<RecipeSerializer<?>> serializers() {
        List<RecipeSerializer<?>> serializers = new ArrayList<>();
        Content.machineSerializers.values().forEach(serializer -> serializers.add(serializer.get()));
        serializers.add(Content.researchSerializer.get());
        serializers.add(Content.stellarSerializer.get());
        return serializers;
    }

    /** Keeps those of what a server sent that are of our types, those of other mods' data among them. */
    public static void receive(Collection<RecipeHolder<?>> recipes) {
        List<RecipeType<?>> ours = types();
        received = recipes.stream().filter(holder -> ours.contains(holder.value().getType())).toList();
    }

    @SuppressWarnings("unchecked")
    public static <T extends net.minecraft.world.item.crafting.Recipe<?>> List<RecipeHolder<T>> of(RecipeType<T> type) {
        return received.stream().filter(holder -> holder.value().getType() == type)
                .map(holder -> (RecipeHolder<T>) holder).toList();
    }
}
