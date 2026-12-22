package com.universium.additum;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Status effects a companion gives its owner. The server applies them from its own definitions. They are marked
 * ambient and without particles, which tells them apart from potions; a potion is never touched.
 */
final class Bonuses {
    private static final int DURATION = 400;
    private static final Map<UUID, Set<Holder<MobEffect>>> GIVEN = new HashMap<>();

    static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide() && player.tickCount % 20 == 0) update(player);
    }

    /** Server side. */
    static void update(Player player) {
        Map<Holder<MobEffect>, Integer> wanted = new HashMap<>();
        if (!player.isSpectator()) {
            for (Companion companion : Definitions.local().companions) {
                if (companion.bonus.isEmpty() || !has(player, companion)) continue;
                for (Companion.Bonus bonus : companion.bonus) {
                    BuiltInRegistries.MOB_EFFECT.get(Identifier.parse(bonus.effect))
                            .ifPresent(effect -> wanted.merge(effect, bonus.amplifier, Math::max));
                }
            }
        }
        wanted.forEach((effect, amplifier) -> {
            MobEffectInstance current = player.getEffect(effect);
            if (current == null || ours(current)) {
                player.addEffect(new MobEffectInstance(effect, DURATION, amplifier, true, false, true));
            }
        });
        // Take back at once what the player no longer carries the companion for.
        Set<Holder<MobEffect>> given = GIVEN.computeIfAbsent(player.getUUID(), id -> new HashSet<>());
        for (Holder<MobEffect> effect : given) {
            MobEffectInstance current = player.getEffect(effect);
            if (!wanted.containsKey(effect) && current != null && ours(current)) player.removeEffect(effect);
        }
        given.clear();
        given.addAll(wanted.keySet());
    }

    static boolean ours(MobEffectInstance effect) {
        return effect.isAmbient() && !effect.isVisible() && !effect.isInfiniteDuration()
                && effect.getDuration() <= DURATION;
    }

    /** True when the companion is with the player, by the rule of its "show". */
    static boolean has(Player player, Companion companion) {
        if (!companion.needsItem()) return true;
        Predicate<ItemStack> own = stack -> GenericItem.active(stack, companion);
        if (own.test(player.getMainHandItem()) || own.test(player.getOffhandItem())) return true;
        return companion.show.equals("inventory") && player.getInventory().contains(own);
    }
}
