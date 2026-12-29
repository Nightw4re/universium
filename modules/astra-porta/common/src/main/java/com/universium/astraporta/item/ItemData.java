package com.universium.astraporta.item;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/** What tablets, cards and writings carry, kept in the custom data of the item. */
public final class ItemData {
    private ItemData() {
    }

    public static CompoundTag read(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    public static void write(ItemStack stack, CompoundTag data) {
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
    }

    public static void lore(ItemStack stack, Component... lines) {
        stack.set(DataComponents.LORE, new ItemLore(new ArrayList<>(List.of(lines))));
    }
}
