package com.universium.webcraft.exporter;

import com.mojang.datafixers.util.Either;
import com.universium.webcraft.fabric.mixin.IngredientAccessor;
import net.fabricmc.fabric.api.recipe.v1.ingredient.FabricIngredient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.multiplayer.SessionSearchTrees;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.List;

/** The client features the exporter takes from its mod loader rather than from Minecraft. */
final class LoaderCompat {
    private LoaderCompat() {}

    static boolean isCustom(Ingredient ingredient) {
        return ((FabricIngredient) (Object) ingredient).getCustomIngredient() != null;
    }

    static HolderSet<Item> values(Ingredient ingredient) {
        return ((IngredientAccessor) (Object) ingredient).webcraft$values();
    }

    static void updateSearchTree(SessionSearchTrees trees, HolderLookup.Provider registries, CreativeModeTab tab) {
        // Minecraft keeps one search tree, for the search tab.
        if (tab.getType() != CreativeModeTab.Type.SEARCH) return;
        var stacks = List.copyOf(tab.getDisplayItems());
        trees.updateCreativeTooltips(registries, stacks);
        trees.updateCreativeTags(stacks);
    }

    /** Custom armor models of other mods are not read on Fabric. */
    static Model<?> armorModel(ItemStack stack, EquipmentClientInfo.LayerType type, HumanoidModel<?> vanilla) {
        return vanilla;
    }

    static Identifier armorTexture(ItemStack stack, EquipmentClientInfo.LayerType type, EquipmentClientInfo.Layer layer) {
        return layer.getTextureLocation(type);
    }

    /** Fabric's tooltip listeners already took part in the lines the stack returned. */
    static void gatherTooltip(Minecraft minecraft, ItemStack stack, List<Either<FormattedText, TooltipComponent>> elements) {}
}
