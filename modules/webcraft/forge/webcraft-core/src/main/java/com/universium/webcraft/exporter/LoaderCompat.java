package com.universium.webcraft.exporter;

import com.mojang.datafixers.util.Either;
import com.universium.webcraft.loader.mixin.IngredientAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.multiplayer.SessionSearchTrees;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.List;

/** The client features the exporter takes from its mod loader rather than from Minecraft. */
final class LoaderCompat {
    private LoaderCompat() {}

    static boolean isCustom(Ingredient ingredient) {
        return !ingredient.isVanilla();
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

    static Model<?> armorModel(ItemStack stack, EquipmentClientInfo.LayerType type, HumanoidModel<?> vanilla) {
        var equippable = stack.get(DataComponents.EQUIPPABLE);
        EquipmentSlot slot = equippable == null ? EquipmentSlot.CHEST : equippable.slot();
        return IClientItemExtensions.of(stack).getGenericArmorModel(new AvatarRenderState(), stack, slot, vanilla);
    }

    /** Forge has no hook that renames the texture of an equipment layer. */
    static Identifier armorTexture(ItemStack stack, EquipmentClientInfo.LayerType type, EquipmentClientInfo.Layer layer) {
        return layer.getTextureLocation(type);
    }

    /** The lines the stack returned already went through Forge's tooltip event. */
    static void gatherTooltip(Minecraft minecraft, ItemStack stack, List<Either<FormattedText, TooltipComponent>> elements) {}
}
