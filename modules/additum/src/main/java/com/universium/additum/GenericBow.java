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

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
        Stamp.apply(Definitions.local(), stack, level.registryAccess());
    }
}
