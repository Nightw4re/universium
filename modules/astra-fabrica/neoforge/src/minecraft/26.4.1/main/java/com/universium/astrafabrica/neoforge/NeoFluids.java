package com.universium.astrafabrica.neoforge;

import com.universium.astrafabrica.Registrar;
import com.universium.astrafabrica.fluid.AstraFluid;
import com.universium.astrafabrica.fluid.FluidKind;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;

import java.util.function.Supplier;

/** A fluid of this version tells what it is by its properties. */
final class NeoFluids {
    void prepare(Registrar registrar) {
    }

    Fluid create(FluidKind kind, Supplier<Item> bucket) {
        Fluid.Properties properties = AstraFluid.properties(kind);
        properties.getExtendedProperties().descriptionId("fluid.astrafabrica." + kind.id);
        return new AstraFluid(kind, bucket, properties) {
        };
    }
}
