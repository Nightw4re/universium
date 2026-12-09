package com.universium.webcraft.exporter;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

import java.util.ArrayList;
import java.util.List;

final class DyedItemVariants {
    private DyedItemVariants() {}

    static List<CatalogPreviewVariant> collect(ItemStack item) {
        if (!item.has(DataComponents.DYED_COLOR)) return List.of();
        var variants = new ArrayList<CatalogPreviewVariant>();
        variants.add(variant("undyed", "Undyed", item));
        for (DyeColor dye : DyeColor.values()) {
            var colored = DyedItemColor.applyDyes(item, List.of(dye));
            variants.add(variant(dye.getName(), Component.translatable("color.minecraft." + dye.getName()).getString(), colored));
        }
        return variants;
    }

    private static CatalogPreviewVariant variant(String color, String label, ItemStack stack) {
        return new CatalogPreviewVariant("color/" + color, stack,
                List.of(new CatalogPreviewVariant.Option("color", color, label)));
    }
}
