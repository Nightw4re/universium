package com.universium.astraporta.neoforge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.world.FoundCondition;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Now and then replaces what a table gives with one item; for tables of which the game keeps a single item. */
final class FindModifier extends LootModifier {
    private static final MapCodec<FindModifier> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i)
            .and(BuiltInRegistries.ITEM.holderByNameCodec().fieldOf("item").forGetter(m -> m.item))
            .and(Codec.floatRange(0, 1).fieldOf("chance").forGetter(m -> m.chance))
            .apply(i, FindModifier::new));
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, AstraPorta.MOD_ID);

    static {
        TYPES.register("find", () -> CODEC);
    }

    private final Holder<Item> item;
    private final float chance;

    private FindModifier(Optional<Holder<LootItemCondition>> condition, int priority, Holder<Item> item,
                         float chance) {
        super(condition, priority);
        this.item = item;
        this.chance = chance;
    }

    static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (FoundCondition.allows("archaeology") && context.getRandom().nextFloat() < chance) {
            loot.clear();
            loot.add(new ItemStack(item.value()));
        }
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
