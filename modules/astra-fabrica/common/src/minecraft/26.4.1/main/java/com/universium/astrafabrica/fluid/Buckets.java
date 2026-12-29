package com.universium.astrafabrica.fluid;

import net.minecraft.world.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;

/** The bucket of a fluid, which each version of the game tells its own way. */
final class Buckets {
    private Buckets() {
    }

    /** Air when the fluid has none. */
    static Item of(Fluid fluid) {
        return fluid.getBucket() == null ? Items.AIR : BuiltInRegistries.ITEM.getValue(fluid.getBucket());
    }
}
