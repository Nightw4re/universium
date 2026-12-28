package com.universium.astrafabrica.neoforge;

import com.universium.astrafabrica.Registrar;
import com.universium.astrafabrica.fluid.AstraFluid;
import com.universium.astrafabrica.fluid.FluidKind;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/** The loader wants a kind of fluid named for every fluid that is not the game's own. */
final class NeoFluids {
    private final Map<FluidKind, Supplier<FluidType>> types = new EnumMap<>(FluidKind.class);

    /** Registers the kinds before the fluids that ask for them. */
    void prepare(Registrar registrar) {
        for (FluidKind kind : FluidKind.values()) {
            types.put(kind, registrar.add(NeoForgeRegistries.Keys.FLUID_TYPES, kind.id, key -> new FluidType(
                    FluidType.Properties.create().descriptionId("fluid.astrafabrica." + kind.id))));
        }
    }

    Fluid create(FluidKind kind, Supplier<Item> bucket) {
        Supplier<FluidType> type = types.get(kind);
        return new AstraFluid(kind, bucket) {
            @Override
            public FluidType getFluidType() {
                return type.get();
            }
        };
    }
}
