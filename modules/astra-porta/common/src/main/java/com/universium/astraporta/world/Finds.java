package com.universium.astraporta.world;

import com.universium.astraporta.AstraPorta;
import java.util.List;
import java.util.Map;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

/**
 * Where writings about gates are found: chests of ruins and dungeons, shipwrecks and fishing. A data pack that
 * replaces one of these tables replaces the pool too. Archaeology is a loot modifier in the data of the mod.
 */
public final class Finds {
    private record Find(String item, float chance) {
    }

    /**
     * Archaeology keeps a single item of its table, so there a find replaces what was dug up. NeoForge does this with
     * the loot modifiers in its data, the other loaders with {@link #dig}.
     */
    private static final Map<String, Find> DIGS = Map.of(
            "archaeology/ocean_ruin_cold", new Find("address_fragment", 0.05F),
            "archaeology/trail_ruins_rare", new Find("address_fragment", 0.2F));

    private static final Map<String, Find> FINDS = Map.ofEntries(
            Map.entry("chests/simple_dungeon", new Find("address_scroll", 0.15F)),
            Map.entry("chests/stronghold_library", new Find("expedition_journal", 0.3F)),
            Map.entry("chests/shipwreck_map", new Find("expedition_journal", 0.2F)),
            Map.entry("chests/shipwreck_treasure", new Find("address_scroll", 0.15F)),
            Map.entry("chests/desert_pyramid", new Find("address_fragment", 0.25F)),
            Map.entry("chests/jungle_temple", new Find("address_fragment", 0.25F)),
            Map.entry("chests/ancient_city", new Find("data_crystal", 0.2F)),
            Map.entry("chests/end_city_treasure", new Find("data_crystal", 0.15F)),
            Map.entry("gameplay/fishing/treasure", new Find("address_scroll", 0.1F)));

    private Finds() {
    }

    /** The pool to add to this table, or null. */
    public static LootPool.@Nullable Builder pool(Identifier table) {
        Find find = table.getNamespace().equals("minecraft") ? FINDS.get(table.getPath()) : null;
        return find == null ? null : LootPool.lootPool()
                .when(LootItemRandomChanceCondition.randomChance(find.chance()))
                .when(() -> new FoundCondition(table.getPath().startsWith("gameplay/fishing") ? "fishing" : "loot"))
                .add(LootItem.lootTableItem(BuiltInRegistries.ITEM.getValue(
                        Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, find.item()))));
    }

    public static void dig(Identifier table, RandomSource random, List<ItemStack> drops) {
        Find find = table.getNamespace().equals("minecraft") ? DIGS.get(table.getPath()) : null;
        if (find != null && FoundCondition.allows("archaeology") && random.nextFloat() < find.chance()) {
            drops.clear();
            drops.add(new ItemStack(BuiltInRegistries.ITEM.getValue(
                    Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, find.item()))));
        }
    }
}
