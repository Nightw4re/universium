package com.universium.astranavis.neoforge;

import com.universium.astranavis.Registrar;
import com.universium.astranavis.fluid.NavisFluid;
import com.universium.astranavis.fluid.ShipFluid;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/** The loader wants a kind of fluid named for every fluid that is not the game's own. */
final class NeoFluids {
    private final Map<ShipFluid, Supplier<FluidType>> types = new EnumMap<>(ShipFluid.class);

    /** Registers the kinds before the fluids that ask for them. */
    void prepare(Registrar registrar) {
        for (ShipFluid kind : ShipFluid.values()) {
            types.put(kind, registrar.add(NeoForgeRegistries.Keys.FLUID_TYPES, kind.id, key -> new FluidType(
                    FluidType.Properties.create().descriptionId("fluid.astranavis." + kind.id))));
        }
    }

    Fluid create(ShipFluid kind, Supplier<Item> bucket) {
        Supplier<FluidType> type = types.get(kind);
        return new NavisFluid(kind, bucket) {
            @Override
            public FluidType getFluidType() {
                return type.get();
            }
        };
    }
}
