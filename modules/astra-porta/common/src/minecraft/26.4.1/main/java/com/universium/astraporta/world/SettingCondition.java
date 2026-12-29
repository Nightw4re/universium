package com.universium.astraporta.world;

import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/** A loot condition that reads a setting. This version asks whether a condition is constant. */
interface SettingCondition extends LootItemCondition {
    /** Never known ahead: a server setting can change at any time. */
    @Override
    default Boolean constantValue(ConstantConditionEvaluationContext context) {
        return null;
    }

    /** A setting refers to nothing else of the data. */
    @Override
    default void validate(ValidationContext context) {
    }
}
