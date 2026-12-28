package com.universium.additum;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/** A companion's night vision may be weaker than a potion's: only what is drawn is scaled. */
public final class NightVision {
    /** 1 for potions and everything that is not a companion bonus. */
    public static float strength(LivingEntity entity) {
        MobEffectInstance effect = entity.getEffect(MobEffects.NIGHT_VISION);
        if (effect == null || !Bonuses.ours(effect)) return 1;
        float strength = -1;
        for (Companion companion : Definitions.client().companions) {
            for (Companion.Bonus bonus : companion.bonus) {
                if (bonus.effect.equals("minecraft:night_vision")) strength = Math.max(strength, bonus.strength);
            }
        }
        return strength < 0 ? 1 : strength;
    }
}
