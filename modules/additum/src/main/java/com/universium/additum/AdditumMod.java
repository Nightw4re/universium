package com.universium.additum;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.level.storage.loot.functions.SetComponentsFunction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(AdditumMod.ID)
public final class AdditumMod {
    public static final String ID = "additum";

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, ID);

    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    /** A companion item that has been switched off. */
    static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> OFF =
            COMPONENTS.register("off", () -> DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());
    /** Where a companion was told to wait. */
    static final DeferredHolder<DataComponentType<?>, DataComponentType<Stay>> STAY =
            COMPONENTS.register("stay", () -> DataComponentType.<Stay>builder()
                    .persistent(Stay.CODEC).networkSynchronized(ByteBufCodecs.fromCodec(Stay.CODEC)).build());
    /** Which definition a stack is. */
    static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> DEFINITION =
            COMPONENTS.register("definition", () -> DataComponentType.<String>builder()
                    .persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build());
    /** What a bow's trim was recoloured with, as an item id; absent: the definition's default. */
    static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> TRIM =
            COMPONENTS.register("trim", () -> DataComponentType.<String>builder()
                    .persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build());
    /** Which state of the definitions the stack's properties were taken from. */
    static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> REVISION =
            COMPONENTS.register("revision", () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    static {
        TABS.register("items", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + ID))
                .icon(() -> new ItemStack(Items.ARMOR_STAND))
                // Rebuilt for every world or server, so it lists what that one defines.
                .displayItems((parameters, output) -> {
                    Definitions definitions = Definitions.client();
                    for (String name : definitions.byName.keySet()) {
                        output.accept(Stamp.stack(definitions, name, parameters.holders()));
                    }
                    for (MobDef mob : definitions.mobs.values()) output.accept(Mobs.egg(mob));
                })
                .build());
    }

    private static final Map<String, DeferredHolder<Item, ? extends Item>> GENERIC = new LinkedHashMap<>();

    static {
        for (ArmorType type : List.of(ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS)) {
            generic(type.getName(), properties -> properties.durability(100).equippable(type.getSlot()));
        }
        generic("companion", properties -> properties.stacksTo(1));
        generic("block", properties -> properties);
        GENERIC.put("bow", ITEMS.registerItem("bow", GenericBow::new,
                properties -> properties.durability(384).enchantable(1)));
    }

    static final DeferredBlock<PlacedBlock> PLACED_BLOCK = BLOCKS.registerBlock("placed", PlacedBlock::new,
            properties -> properties.strength(1.0f).noOcclusion().dynamicShape()
                    .lightLevel(state -> state.getValue(PlacedBlock.LIGHT))
                    .pushReaction(PushReaction.IMMOVEABLE));
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PlacedBlockEntity>> PLACED =
            BLOCK_ENTITIES.register("placed",
                    () -> new BlockEntityType<>(PlacedBlockEntity::new, Set.of(PLACED_BLOCK.get())));

    public AdditumMod(IEventBus modBus) {
        try {
            Definitions.useLocal(loadLocal());
        } catch (IOException e) {
            throw new UncheckedIOException("Additum could not read " + configDir(), e);
        }
        COMPONENTS.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        Mobs.register(modBus, ITEMS);
        ITEMS.register(modBus);
        TABS.register(modBus);

        modBus.addListener(AdditumMod::addPacks);
        modBus.addListener(Sync::registerPayloads);
        modBus.addListener(Sync::registerTask);
        NeoForge.EVENT_BUS.addListener(PetSounds::warnUnknown);
        NeoForge.EVENT_BUS.addListener(AdditumMod::addLoot);
        NeoForge.EVENT_BUS.addListener(AdditumMod::addDrops);
        NeoForge.EVENT_BUS.addListener(Sync::prepare);
        NeoForge.EVENT_BUS.addListener(Bonuses::tick);
        NeoForge.EVENT_BUS.addListener(PetState::tick);
        NeoForge.EVENT_BUS.addListener(PetClick::stopped);
        NeoForge.EVENT_BUS.addListener(Sync::stopped);
        NeoForge.EVENT_BUS.addListener(Modifiers::left);
    }

    static Path configDir() {
        return FMLPaths.CONFIGDIR.get().resolve(ID);
    }

    static Definitions loadLocal() throws IOException {
        Definitions.writeDefaults(configDir());
        return Definitions.load(configDir(), configDir().resolve("generated"), true);
    }

    private static void generic(String name, UnaryOperator<Item.Properties> properties) {
        GENERIC.put(name, ITEMS.registerItem(name, GenericItem::new, properties));
    }

    /** The generic item behind a definition kind. */
    static Item item(String kind) {
        return GENERIC.get(kind).get();
    }

    private static void addPacks(AddPackFindersEvent event) {
        PackType type = event.getPackType();
        event.addRepositorySource(consumer -> {
            // Looked up on every reload: what is drawn can come from a server, data is always local.
            Path root = type == PackType.CLIENT_RESOURCES
                    ? Definitions.client().generated.resolve("resources")
                    : Definitions.local().generated.resolve("data");
            PackLocationInfo info = new PackLocationInfo(ID + "/generated", Component.literal("Additum"),
                    PackSource.BUILT_IN, Optional.empty());
            Pack pack = Pack.readMetaAndCreate(info, new PathPackResources.PathResourcesSupplier(root), type,
                    new PackSelectionConfig(true, Pack.Position.TOP, false));
            if (pack == null) throw new IllegalStateException("Additum: invalid generated pack in " + root);
            consumer.accept(pack);
        });
    }

    private static void addLoot(LootTableLoadEvent event) {
        for (Definitions.Def def : Definitions.local().byName.values()) {
            int index = 0;
            for (Obtainable.Loot loot : def.source().loot) {
                if (event.getName().equals(Identifier.parse(loot.table))) {
                    event.getTable().addPool(LootPool.lootPool()
                            .name(ID + ":" + def.name() + "_" + index)
                            .add(LootItem.lootTableItem(item(def.kind()))
                                    .apply(SetComponentsFunction.setComponent(DEFINITION.get(), def.name())))
                            .when(Holder.direct(LootItemRandomChanceCondition.randomChance(loot.chance).build()))
                            .build());
                }
                index++;
            }
        }
    }

    private static void addDrops(LivingDropsEvent event) {
        var entity = event.getEntity();
        Identifier type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        for (Definitions.Def def : Definitions.local().byName.values()) {
            for (Obtainable.Drop drop : def.source().drops) {
                if (type.equals(Identifier.parse(drop.entity)) && entity.getRandom().nextFloat() < drop.chance) {
                    event.getDrops().add(new ItemEntity(entity.level(), entity.getX(), entity.getY(), entity.getZ(),
                            Stamp.stack(Definitions.local(), def.name(), entity.level().registryAccess())));
                }
            }
        }
    }
}
