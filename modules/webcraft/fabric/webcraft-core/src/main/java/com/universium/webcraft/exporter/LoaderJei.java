package com.universium.webcraft.exporter;

import com.google.gson.JsonObject;
import mezz.jei.api.fabric.constants.FabricTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRendering;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;

/** Reads JEI's fluid ingredients; apart from LoaderCompat so that the exporter runs without JEI. */
final class LoaderJei {
    private LoaderJei() {}

    static JsonObject fluid(ITypedIngredient<?> ingredient, MachineRecipeMaterials materials) {
        var fluid = ingredient.getIngredient(FabricTypes.FLUID_STACK).filter(stack -> stack.getAmount() > 0);
        return fluid.map(stack -> {
            var variant = FluidVariant.of(stack.getFluidVariant().getFluid());
            long millibuckets = stack.getAmount() / (FluidConstants.BUCKET / 1000);
            return materials.fluid(variant.getFluid(), FluidVariantAttributes.getName(variant), millibuckets,
                    model -> FluidVariantRendering.getColor(variant) | 0xff000000);
        }).orElse(null);
    }
}
