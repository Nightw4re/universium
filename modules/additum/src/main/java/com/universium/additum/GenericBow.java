package com.universium.additum;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;

/** Every bow of the mod: the game's bow, with the name, durability and looks of its definition. */
final class GenericBow extends BowItem {
    GenericBow(Properties properties) {
        super(properties);
    }

    /**
     * Never merged in the crafting grid: the game would make a fresh stack of the generic item, without its
     * definition, name or enchantments, and would merge two different things of this mod just as well.
     */
    @Override
    public boolean isCombineRepairable(ItemStack stack) {
        return false;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
        Stamp.apply(Definitions.local(), stack, level.registryAccess());
    }
}
