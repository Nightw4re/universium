package com.universium.webcraft.exporter;

import com.google.gson.JsonObject;
import mezz.jei.api.ingredients.ITypedIngredient;

/** JEI has no Forge build for this Minecraft version, so there are no fluid ingredients to read. */
final class LoaderJei {
    private LoaderJei() {}

    static JsonObject fluid(ITypedIngredient<?> ingredient, MachineRecipeMaterials materials) {
        return null;
    }
}
