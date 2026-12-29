package com.universium.webcraft.exporter;

import com.google.gson.JsonObject;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;

/** Reads JEI's fluid ingredients; apart from LoaderCompat so that the exporter runs without JEI. */
final class LoaderJei {
    private LoaderJei() {}

    static JsonObject fluid(ITypedIngredient<?> ingredient, MachineRecipeMaterials materials) {
        var fluid = ingredient.getIngredient(NeoForgeTypes.FLUID_STACK).filter(stack -> !stack.isEmpty());
        return fluid.map(stack -> materials.fluid(stack.getFluid(), stack.getHoverName(), stack.getAmount(),
                model -> model.fluidTintSource() == null ? 0xffffffff
                        : model.fluidTintSource().colorAsStack(stack) | 0xff000000)).orElse(null);
    }
}
