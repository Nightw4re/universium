package com.universium.astranavis.neoforge;

import com.universium.astranavis.Registrar;
import com.universium.astranavis.fluid.NavisFluid;
import com.universium.astranavis.fluid.ShipFluid;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;

import java.util.function.Supplier;

/** A fluid of this version tells what it is by its properties. */
final class NeoFluids {
    void prepare(Registrar registrar) {
    }

    Fluid create(ShipFluid kind, Supplier<Item> bucket) {
        Fluid.Properties properties = NavisFluid.properties(kind);
        properties.getExtendedProperties().descriptionId("fluid.astranavis." + kind.id);
        return new NavisFluid(kind, bucket, properties) {
        };
    }
}
