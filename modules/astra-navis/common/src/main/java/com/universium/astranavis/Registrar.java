package com.universium.astranavis;

import com.universium.astranavis.fluid.NavisFluid;
import com.universium.astranavis.fluid.ShipFluid;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/** How a mod loader puts things into the registries. */
public interface Registrar {
    /** The supplier answers once the loader has registered the thing. */
    <R, T extends R> Supplier<T> add(ResourceKey<Registry<R>> registry, String name,
                                     Function<ResourceKey<R>, T> create);

    /** A fluid of the mod's own; a loader that asks more of a fluid makes it its way. */
    default Fluid fluid(ShipFluid kind, Supplier<Item> bucket) {
        return new NavisFluid(kind, bucket);
    }

    CreativeModeTab tab(Component title, Supplier<ItemStack> icon, List<Supplier<? extends Item>> items);
}
