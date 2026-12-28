package com.universium.webcraft.exporter;

import com.mojang.datafixers.util.Either;
import com.google.gson.JsonObject;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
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
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.CreativeModeTabSearchRegistry;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;

/** The client features the exporter takes from its mod loader rather than from Minecraft. */
final class LoaderCompat {
    private LoaderCompat() {}

    /** Whether the ingredient matches by more than a list of items. */
    static boolean isCustom(Ingredient ingredient) {
        return ingredient.isCustom();
    }

    static HolderSet<Item> values(Ingredient ingredient) {
        return ingredient.getValues();
    }

    static void updateSearchTree(SessionSearchTrees trees, HolderLookup.Provider registries, CreativeModeTab tab) {
        if (!tab.hasSearchBar()) return;
        var stacks = List.copyOf(tab.getDisplayItems());
        trees.updateCreativeTooltips(registries, stacks, CreativeModeTabSearchRegistry.getNameSearchKey(tab));
        trees.updateCreativeTags(stacks, CreativeModeTabSearchRegistry.getTagSearchKey(tab));
    }

    static Model<?> armorModel(ItemStack stack, EquipmentClientInfo.LayerType type, HumanoidModel<?> vanilla) {
        return IClientItemExtensions.of(stack).getGenericArmorModel(stack, type, vanilla);
    }

    static Identifier armorTexture(ItemStack stack, EquipmentClientInfo.LayerType type, EquipmentClientInfo.Layer layer) {
        return ClientHooks.getArmorTexture(stack, type, layer, layer.getTextureLocation(type));
    }

    /** Lets tooltip listeners add, remove or cancel elements. */
    static void gatherTooltip(Minecraft minecraft, ItemStack stack, List<Either<FormattedText, TooltipComponent>> elements) {
        var window = minecraft.getWindow();
        var event = new RenderTooltipEvent.GatherComponents(stack, window.getGuiScaledWidth(),
                window.getGuiScaledHeight(), elements, -1);
        NeoForge.EVENT_BUS.post(event);
        if (event.isCanceled()) elements.clear();
    }

    static JsonObject jeiFluid(ITypedIngredient<?> ingredient, MachineRecipeMaterials materials) {
        var fluid = ingredient.getIngredient(NeoForgeTypes.FLUID_STACK).filter(stack -> !stack.isEmpty());
        return fluid.map(stack -> materials.fluid(stack.getFluid(), stack.getHoverName(), stack.getAmount(),
                model -> model.fluidTintSource() == null ? 0xffffffff
                        : model.fluidTintSource().colorAsStack(stack) | 0xff000000)).orElse(null);
    }
}
