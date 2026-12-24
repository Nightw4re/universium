package com.universium.astraporta.neoforge;

import com.universium.astraporta.AstraPorta;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.neoforged.neoforge.event.LootTableLoadEvent;

/**
 * Where writings about gates are found: chests of ruins and dungeons, shipwrecks, archaeology and fishing. A data pack
 * that replaces one of these tables replaces the pool too.
 */
final class Loot {
    private record Find(String item, float chance) {
    }

    private static final Map<String, Find> FINDS = Map.ofEntries(
            Map.entry("chests/simple_dungeon", new Find("address_scroll", 0.15F)),
            Map.entry("chests/stronghold_library", new Find("expedition_journal", 0.3F)),
            Map.entry("chests/shipwreck_map", new Find("expedition_journal", 0.2F)),
            Map.entry("chests/shipwreck_treasure", new Find("address_scroll", 0.15F)),
            Map.entry("chests/desert_pyramid", new Find("address_fragment", 0.25F)),
            Map.entry("chests/jungle_temple", new Find("address_fragment", 0.25F)),
            Map.entry("chests/ancient_city", new Find("data_crystal", 0.2F)),
            Map.entry("chests/end_city_treasure", new Find("data_crystal", 0.15F)),
            Map.entry("archaeology/trail_ruins_rare", new Find("address_fragment", 0.2F)),
            Map.entry("archaeology/ocean_ruin_cold", new Find("address_fragment", 0.05F)),
            Map.entry("gameplay/fishing/treasure", new Find("address_scroll", 0.1F)));

    private Loot() {
    }

    static void add(LootTableLoadEvent event) {
        Identifier name = event.getName();
        Find find = name.getNamespace().equals("minecraft") ? FINDS.get(name.getPath()) : null;
        if (find != null) {
            event.getTable().addPool(LootPool.lootPool()
                    .when(LootItemRandomChanceCondition.randomChance(find.chance()))
                    .add(LootItem.lootTableItem(BuiltInRegistries.ITEM.getValue(
                            Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, find.item()))))
                    .build());
        }
    }
}
