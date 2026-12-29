package com.universium.astraporta.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.universium.astraporta.AstraPorta;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * Passes while the server lets writings be found this way: {@code "loot"}, {@code "fishing"} or
 * {@code "archaeology"}. Asked when the loot is drawn, so the settings need no reload of data.
 */
public record FoundCondition(String source) implements LootItemCondition {
    public static final MapCodec<FoundCondition> CODEC = Codec.STRING.fieldOf("source")
            .xmap(FoundCondition::new, FoundCondition::source);

    public static boolean allows(String source) {
        return switch (source) {
            case "fishing" -> AstraPorta.settings().foundByFishing();
            case "archaeology" -> AstraPorta.settings().foundByArchaeology();
            default -> AstraPorta.settings().foundInLoot();
        };
    }

    @Override
    public MapCodec<FoundCondition> codec() {
        return CODEC;
    }

    @Override
    public boolean test(LootContext context) {
        return allows(source);
    }
}
