package com.universium.astraporta.forge;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.world.Finds;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** Archaeology yields one item, so a find replaces it instead of being added beside it. */
final class FindModifier extends LootModifier {
    private static final MapCodec<FindModifier> CODEC =
            RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, FindModifier::new));
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> TYPES =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, AstraPorta.MOD_ID);

    static {
        TYPES.register("dig", () -> CODEC);
    }

    private FindModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    static void register(BusGroup modBus) {
        TYPES.register(modBus);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(LootTable table, ObjectArrayList<ItemStack> loot,
                                                 LootContext context) {
        Finds.dig(context.getQueriedLootTableId(), context.getRandom(), loot);
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
