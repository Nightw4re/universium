package com.universium.additum;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.DamageResistant;
import net.minecraft.world.item.enchantment.Enchantable;
import net.minecraft.world.item.enchantment.Repairable;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.equipment.EquipmentAssets;

/**
 * Writes a definition's properties onto a stack of a generic item. The server does this; vanilla then carries the
 * result to clients with the stack.
 */
final class Stamp {
    /** A stack of the given definition, or an empty one if the name is unknown. */
    static ItemStack stack(Definitions definitions, String name, HolderLookup.Provider registries) {
        Definitions.Def def = definitions.byName.get(name);
        if (def == null) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(AdditumMod.item(def.kind()));
        stack.set(AdditumMod.DEFINITION.get(), name);
        apply(definitions, stack, registries);
        return stack;
    }

    /** Brings a stack up to date. Damage and enchantments are left alone. */
    static void apply(Definitions definitions, ItemStack stack, HolderLookup.Provider registries) {
        String name = stack.get(AdditumMod.DEFINITION.get());
        Definitions.Def def = name == null ? null : definitions.byName.get(name);
        if (def == null || Integer.valueOf(definitions.revision).equals(stack.get(AdditumMod.REVISION.get()))) return;

        stack.set(AdditumMod.REVISION.get(), definitions.revision);
        stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(AdditumMod.ID, name));
        stack.set(DataComponents.ITEM_NAME, Component.translatableWithFallback("item." + AdditumMod.ID + "." + name,
                def.source().name.getOrDefault("en_us", name)));
        stack.set(DataComponents.RARITY, Rarity.valueOf(def.rarity().toUpperCase(Locale.ROOT)));
        stack.set(DataComponents.MAX_STACK_SIZE, def.kind().equals("block") ? 64 : 1);
        if (def.piece() != null) armor(stack, def, registries);
        if (def.source() instanceof WeaponDef weapon) stack.set(DataComponents.MAX_DAMAGE, weapon.durability);
    }

    private static void armor(ItemStack stack, Definitions.Def def, HolderLookup.Provider registries) {
        ArmorSet set = def.set();
        ArmorSet.Material m = set.material;
        ArmorType type = ArmorType.valueOf(def.kind().toUpperCase(Locale.ROOT));
        Holder<SoundEvent> sound = BuiltInRegistries.SOUND_EVENT.get(Identifier.parse(m.equip_sound))
                .<Holder<SoundEvent>>map(reference -> reference)
                .orElse(SoundEvents.ARMOR_EQUIP_NETHERITE);
        // The equipment asset is intentionally absent: vanilla then draws nothing on the body and our layer does.
        // A set with a "look" names one of the game's, which then draws it.
        var asset = ResourceKey.create(EquipmentAssets.ROOT_ID, set.look != null ? Identifier.parse(set.look)
                : Identifier.fromNamespaceAndPath(AdditumMod.ID, set.id));
        ArmorMaterial material = new ArmorMaterial(m.durability, Map.of(type, def.piece().defense), m.enchantability,
                sound, m.toughness, m.knockback_resistance, ItemTags.REPAIRS_NETHERITE_ARMOR, asset);

        stack.set(DataComponents.MAX_DAMAGE, type.getDurability(m.durability));
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, material.createAttributes(type));
        stack.set(DataComponents.EQUIPPABLE,
                Equippable.builder(type.getSlot()).setEquipSound(sound).setAsset(asset).build());
        stack.set(DataComponents.ENCHANTABLE, new Enchantable(m.enchantability));
        List<Holder<Item>> repair = new ArrayList<>();
        for (String id : set.repair) {
            BuiltInRegistries.ITEM.get(Identifier.parse(id)).ifPresent(repair::add);
        }
        stack.set(DataComponents.REPAIRABLE, new Repairable(HolderSet.direct(repair)));
        if (set.fire_resistant) {
            stack.set(DataComponents.DAMAGE_RESISTANT, new DamageResistant(
                    registries.lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypeTags.IS_FIRE)));
        } else {
            stack.remove(DataComponents.DAMAGE_RESISTANT);
        }
    }
}
