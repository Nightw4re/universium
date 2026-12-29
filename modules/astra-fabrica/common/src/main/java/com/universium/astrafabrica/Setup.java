package com.universium.astrafabrica;

import com.universium.astrafabrica.stellar.StellarFuel;
import com.universium.astrafabrica.stellar.StellarGeneratorBlock;
import com.universium.astrafabrica.stellar.StellarGeneratorBlockEntity;
import com.universium.astrafabrica.core.Suit;
import com.universium.astrafabrica.suit.SuitItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.resources.ResourceKey;
import com.mojang.serialization.Codec;
import com.universium.astrafabrica.archive.ArchiveBlock;
import com.universium.astrafabrica.archive.ArchiveBlockEntity;
import com.universium.astrafabrica.archive.ArchiveMenu;
import com.universium.astrafabrica.archive.RepeaterBlock;
import com.universium.astrafabrica.archive.RepeaterBlockEntity;
import com.universium.astrafabrica.research.ResearchField;
import com.universium.astrafabrica.research.ResearchState;
import com.universium.astrafabrica.tech.TechnologyCard;
import net.minecraft.resources.Identifier;
import com.universium.astrafabrica.fluid.FluidKind;
import com.universium.astrafabrica.fluid.ReservoirBlock;
import com.universium.astrafabrica.fluid.ReservoirBlockEntity;
import com.universium.astrafabrica.fluid.ReservoirContents;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import com.universium.astrafabrica.block.RegrowingBlock;
import com.universium.astrafabrica.machine.MachineBlock;
import com.universium.astrafabrica.machine.MachineBlockEntity;
import com.universium.astrafabrica.machine.MachineKind;
import com.universium.astrafabrica.machine.MachineMenu;
import com.universium.astrafabrica.machine.MachineRecipe;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeType;
import com.universium.astrafabrica.shield.ShieldBlockEntity;
import com.universium.astrafabrica.shield.ShieldBlock;
import com.universium.astrafabrica.shield.ShieldCard;
import com.universium.astrafabrica.motion.ControllerMenu;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import com.universium.astrafabrica.motion.FoldedBlock;
import com.universium.astrafabrica.motion.MovingBlock;
import com.universium.astrafabrica.motion.SpinningBlock;
import net.minecraft.world.level.material.PushReaction;
import com.universium.astrafabrica.drill.Drill;
import com.universium.astrafabrica.motion.ControllerBlock;
import com.universium.astrafabrica.motion.ControllerBlockEntity;
import com.universium.astrafabrica.block.AirBlock;
import com.universium.astrafabrica.block.AmmoStoreBlock;
import com.universium.astrafabrica.block.AmmoStoreBlockEntity;
import com.universium.astrafabrica.block.CannonBlock;
import com.universium.astrafabrica.block.CreativeSourceBlock;
import com.universium.astrafabrica.block.ThermalDynamoBlock;
import com.universium.astrafabrica.block.ThermalDynamoBlockEntity;
import com.universium.astrafabrica.block.EnergyInterfaceBlock;
import com.universium.astrafabrica.block.EnergyInterfaceBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.universium.astrafabrica.turret.Bullet;
import com.universium.astrafabrica.turret.BulletItem;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.AmethystClusterBlock;
import com.universium.astrafabrica.block.BuddingBlock;
import com.universium.astrafabrica.worldgen.BuddingCrystalFeature;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Everything the mod adds to the registries. */
public final class Setup {
    private final Registrar registrar;
    private final List<Supplier<? extends Item>> listed = new ArrayList<>();

    private Setup(Registrar registrar) {
        this.registrar = registrar;
    }

    /** Called once by the entry point of the loader. */
    public static void register(Registrar registrar) {
        new Setup(registrar).all();
    }

    private Supplier<Block> block(String name, Function<BlockBehaviour.Properties, Block> factory) {
        Supplier<Block> block = registrar.add(Registries.BLOCK, name,
                key -> factory.apply(BlockBehaviour.Properties.of().setId(key).strength(3.0F, 6.0F)));
        listed.add(registrar.add(Registries.ITEM, name,
                key -> new BlockItem(block.get(), new Item.Properties().setId(key).useBlockDescriptionPrefix())));
        return block;
    }

    /**
     * Sounds and takes a tool as the ore of the game it is like. Mined with diamond as the tags say; where it grows is
     * up to data, see the biome tags has_..._ore.
     */
    private void ore(String name, Block like) {
        Supplier<Block> ore = registrar.add(Registries.BLOCK, name,
                key -> new Block(BlockBehaviour.Properties.ofFullCopy(like).setId(key)));
        listed.add(registrar.add(Registries.ITEM, name,
                key -> new BlockItem(ore.get(), new Item.Properties().setId(key).useBlockDescriptionPrefix())));
    }

    /** A fluid and its bucket. */
    private void fluid(FluidKind kind) {
        // The two ask for each other: the bucket is registered after the fluid and looked up when asked.
        List<Supplier<Item>> bucket = new ArrayList<>(1);
        Supplier<Fluid> fluid = registrar.add(Registries.FLUID, kind.id,
                key -> registrar.fluid(kind, () -> bucket.get(0).get()));
        Content.fluids.put(kind, fluid);
        bucket.add(registrar.add(Registries.ITEM, kind.id + "_bucket", key -> new BucketItem(fluid.get(),
                new Item.Properties().setId(key).craftRemainder(Items.BUCKET).stacksTo(1))));
        listed.add(bucket.get(0));
    }

    /** A material found in the world: its blocks, and the item where that is not the block itself. */
    private void source(Source source) {
        Supplier<Item> item = source.item.equals(source.block) ? null : registrar.add(Registries.ITEM, source.item,
                key -> new Item(new Item.Properties().setId(key)));
        for (String name : source.blocks()) {
            switch (source.form) {
                case CRYSTAL -> {
                }
                case VEIN, RARE -> ore(name, name.equals(source.block)
                        ? source.item.equals(source.block) ? Blocks.PACKED_ICE : Blocks.IRON_ORE
                        : Blocks.DEEPSLATE_IRON_ORE);
                case POCKET -> ore(name, source == Source.SILICA_SAND ? Blocks.SAND : Blocks.CALCITE);
                case REGROWS -> {
                    Supplier<Block> block = registrar.add(Registries.BLOCK, name, key -> new RegrowingBlock(item,
                            BlockBehaviour.Properties.of().setId(key).noCollision().instabreak().noOcclusion()));
                    listed.add(registrar.add(Registries.ITEM, name,
                            key -> new BlockItem(block.get(), new Item.Properties().setId(key)
                                    .useBlockDescriptionPrefix())));
                }
            }
        }
        if (source.form == Source.Form.CRYSTAL) {
            crystal(source);
        }
        if (item != null) {
            listed.add(item);
        }
    }

    /** What grows a crystal and its four stages, each like the amethyst of the game at that stage. */
    private void crystal(Source source) {
        List<Supplier<Block>> stages = new ArrayList<>();
        float[][] sizes = {{3, 8}, {4, 10}, {5, 10}, {7, 10}};
        Block[] likes = {Blocks.SMALL_AMETHYST_BUD, Blocks.MEDIUM_AMETHYST_BUD, Blocks.LARGE_AMETHYST_BUD,
                Blocks.AMETHYST_CLUSTER};
        Supplier<Block> budding = registrar.add(Registries.BLOCK, source.budding(), key -> new BuddingBlock(stages,
                BlockBehaviour.Properties.ofFullCopy(Blocks.BUDDING_AMETHYST).setId(key)));
        listed.add(registrar.add(Registries.ITEM, source.budding(),
                key -> new BlockItem(budding.get(), new Item.Properties().setId(key).useBlockDescriptionPrefix())));
        for (int stage = 0; stage < sizes.length; stage++) {
            String name = source.stages().get(stage);
            float[] size = sizes[stage];
            Block like = likes[stage];
            Supplier<Block> block = registrar.add(Registries.BLOCK, name, key -> new AmethystClusterBlock(size[0],
                    size[1], BlockBehaviour.Properties.ofFullCopy(like).requiresCorrectToolForDrops().setId(key)));
            stages.add(block);
            listed.add(registrar.add(Registries.ITEM, name,
                    key -> new BlockItem(block.get(), new Item.Properties().setId(key).useBlockDescriptionPrefix())));
        }
    }

    /** As armour, without wearing out: the game takes durability from armour, and a suit is not to be lost so. */
    private static ItemAttributeModifiers protects(String name, EquipmentSlot slot, int armour, int toughness) {
        EquipmentSlotGroup worn = EquipmentSlotGroup.bySlot(slot);
        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder().add(Attributes.ARMOR,
                new AttributeModifier(Content.id(name), armour, AttributeModifier.Operation.ADD_VALUE), worn);
        if (toughness > 0) {
            builder.add(Attributes.ARMOR_TOUGHNESS,
                    new AttributeModifier(Content.id(name), toughness, AttributeModifier.Operation.ADD_VALUE), worn);
        }
        return builder.build();
    }

    private void suit(String name, Suit suit, EquipmentSlot slot, int armour, int toughness) {
        ResourceKey<EquipmentAsset> looks = ResourceKey.create(EquipmentAssets.ROOT_ID, Content.id(name));
        listed.add(registrar.add(Registries.ITEM, name, key -> new SuitItem(new Item.Properties().setId(key).stacksTo(1)
                .component(DataComponents.EQUIPPABLE, Equippable.builder(slot).setAsset(looks).build())
                .attributes(protects(name, slot, armour, toughness)), suit)));
    }

    /** A machine that works recipes: its block, what it keeps, its window and its kind of recipe. */
    private void machine(MachineKind kind) {
        Supplier<Block> block = block(kind.block, properties -> new MachineBlock(kind, properties));
        Content.machines.put(kind, registrar.add(Registries.BLOCK_ENTITY_TYPE, kind.block,
                key -> new BlockEntityType<>(kind::create,
                        Set.of(block.get()))));
        Content.machineMenus.put(kind, registrar.add(Registries.MENU, kind.block,
                key -> new MenuType<>((id, inventory) -> new MachineMenu(kind, id, inventory),
                        FeatureFlags.DEFAULT_FLAGS)));
        if (kind == MachineKind.LABORATORY) {
            // Its recipes are fields of research, of a class of their own.
            Content.researchRecipes = registrar.add(Registries.RECIPE_TYPE, kind.recipes,
                    key -> new RecipeType<ResearchField>() {
                        @Override
                        public String toString() {
                            return key.identifier().toString();
                        }
                    });
            Content.researchSerializer = registrar.add(Registries.RECIPE_SERIALIZER, kind.recipes,
                    key -> ResearchField.serializer());
            Content.research = registrar.add(Registries.DATA_COMPONENT_TYPE, "research",
                    key -> DataComponentType.<ResearchState>builder().persistent(ResearchState.CODEC)
                            .networkSynchronized(ResearchState.STREAM_CODEC).build());
            return;
        }
        Content.machineRecipes.put(kind, registrar.add(Registries.RECIPE_TYPE, kind.recipes,
                key -> new RecipeType<MachineRecipe>() {
                    @Override
                    public String toString() {
                        return key.identifier().toString();
                    }
                }));
        Content.machineSerializers.put(kind, registrar.add(Registries.RECIPE_SERIALIZER, kind.recipes,
                key -> MachineRecipe.serializer(kind)));
    }

    private Supplier<Item> bullet(String name, float damage) {
        Supplier<Item> item = registrar.add(Registries.ITEM, name,
                key -> new BulletItem(new Item.Properties().setId(key), damage));
        listed.add(item);
        return item;
    }

    /** A card for an energy shield, which says under its name what it does. */
    private Supplier<Item> card(String name, ShieldCard.Raises raises, int strength) {
        String use = "item.astrafabrica." + switch (raises) {
            case CAPACITY -> "capacity";
            case RECHARGE -> "recharge";
            case SPELLS -> "warding";
        } + "_card.use";
        Supplier<Item> item = registrar.add(Registries.ITEM, name, key -> new ShieldCard(new Item.Properties().setId(key)
                .component(DataComponents.LORE, new ItemLore(List.of(Component.translatable(use, strength)))), raises,
                strength));
        listed.add(item);
        return item;
    }

    private void all() {
        for (String metal : List.of("ferrite", "trinium")) {
            ore(metal + "_ore", Blocks.IRON_ORE);
            ore("deepslate_" + metal + "_ore", Blocks.DEEPSLATE_IRON_ORE);
        }
        for (Source source : Source.values()) {
            source(source);
        }
        registrar.add(Registries.FEATURE_TYPE, "budding_crystal", key -> BuddingCrystalFeature.CODEC);
        for (Storage storage : Storage.ALL) {
            ore(storage.block(), storage.ofIngots() ? Blocks.IRON_BLOCK : Blocks.RAW_IRON_BLOCK);
        }
        Content.blankCard = registrar.add(Registries.ITEM, "blank_data_card",
                key -> new Item(new Item.Properties().setId(key)));
        listed.add(Content.blankCard);
        // What the machines are put together from.
        for (String part : List.of("conductive_wire", "structural_plate", "control_chip",
                "machine_casing", "copper_coil", "power_cell", "field_lens", "servo_motor", "gun_barrel",
                "ferrite_ingot",
                "prism_chip",
                "reinforced_frame",
                "trinium_ingot",
                "trinium_plate",
                "sealed_gasket",
                "pressure_vessel",
                "memory_matrix",
                "navigation_processor",
                "field_coil",
                "oxygen_membrane",
                "crystal_oscillator", "raw_ferrite", "raw_trinium", "asterium_ingot", "hull_seal", "thermal_cell", "shielding_plate", "spatial_plate", "resonance_matrix", "power_relay", "ion_nozzle", "targeting_lens", "storm_capacitor", "comet_cell", "iridium_contact", "reactor_bus", "survey_beacon", "reactor_heart", "orbital_cpu", "precision_actuator", "containment_ring", "archive_crystal", "lab_sample", "superconductor", "fusion_injector")) {
            listed.add(registrar.add(Registries.ITEM, part, key -> new Item(new Item.Properties().setId(key))));
        }
        Supplier<Block> oxygen = block("oxygen_generator", AirBlock::new);
        block("containment_shield", AirBlock::new);
        Supplier<Block> emitter = block("energy_shield", ShieldBlock::new);
        Content.shield = registrar.add(Registries.BLOCK_ENTITY_TYPE, "energy_shield",
                key -> new BlockEntityType<>(ShieldBlockEntity::new, Set.of(emitter.get())));
        Supplier<Block> port = block("energy_interface", EnergyInterfaceBlock::new);
        Content.energyInterface = registrar.add(Registries.BLOCK_ENTITY_TYPE, "energy_interface",
                key -> new BlockEntityType<>(EnergyInterfaceBlockEntity::new, Set.of(port.get())));
        for (FluidKind kind : FluidKind.values()) {
            fluid(kind);
        }
        Content.reservoirContents = registrar.add(Registries.DATA_COMPONENT_TYPE, "reservoir_contents",
                key -> DataComponentType.<ReservoirContents>builder().persistent(ReservoirContents.CODEC)
                        .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(ReservoirContents.CODEC)).build());
        Content.suitAir = registrar.add(Registries.DATA_COMPONENT_TYPE, "suit_air",
                key -> DataComponentType.<Integer>builder().persistent(Codec.INT)
                        .networkSynchronized(ByteBufCodecs.VAR_INT).build());
        Content.suitEnergy = registrar.add(Registries.DATA_COMPONENT_TYPE, "suit_energy",
                key -> DataComponentType.<Integer>builder().persistent(Codec.INT)
                        .networkSynchronized(ByteBufCodecs.VAR_INT).build());
        suit("portable_respirator", Suit.RESPIRATOR, EquipmentSlot.HEAD, 1, 0);
        suit("thermal_mantle", Suit.THERMAL_MANTLE, EquipmentSlot.CHEST, 3, 0);
        suit("shielded_suit", Suit.SHIELDED, EquipmentSlot.CHEST, 6, 1);
        suit("flight_suit", Suit.FLIGHT, EquipmentSlot.CHEST, 4, 0);
        suit("expedition_suit", Suit.EXPEDITION, EquipmentSlot.CHEST, 7, 2);
        Supplier<Block> stellar = block("stellar_generator", StellarGeneratorBlock::new);
        Content.stellarGenerator = registrar.add(Registries.BLOCK_ENTITY_TYPE, "stellar_generator",
                key -> new BlockEntityType<>(StellarGeneratorBlockEntity::new, Set.of(stellar.get())));
        Content.stellarFuels = registrar.add(Registries.RECIPE_TYPE, "stellar_fuel", key -> new RecipeType<StellarFuel>() {
            @Override
            public String toString() {
                return key.identifier().toString();
            }
        });
        Content.stellarSerializer = registrar.add(Registries.RECIPE_SERIALIZER, "stellar_fuel",
                key -> StellarFuel.serializer());
        Supplier<Block> archive = block("blueprint_archive", ArchiveBlock::new);
        Content.archive = registrar.add(Registries.BLOCK_ENTITY_TYPE, "blueprint_archive",
                key -> new BlockEntityType<>(ArchiveBlockEntity::new, Set.of(archive.get())));
        Content.archiveMenu = registrar.add(Registries.MENU, "blueprint_archive",
                key -> new MenuType<>(ArchiveMenu::new, FeatureFlags.DEFAULT_FLAGS));
        Supplier<Block> repeater = block("archive_repeater", RepeaterBlock::new);
        Content.repeater = registrar.add(Registries.BLOCK_ENTITY_TYPE, "archive_repeater",
                key -> new BlockEntityType<>(RepeaterBlockEntity::new, Set.of(repeater.get())));
        Supplier<Block> reservoir = block("fluid_reservoir", properties -> new ReservoirBlock(properties.noOcclusion()));
        Content.reservoir = registrar.add(Registries.BLOCK_ENTITY_TYPE, "fluid_reservoir",
                key -> new BlockEntityType<>(ReservoirBlockEntity::new, Set.of(reservoir.get())));
        Content.technology = registrar.add(Registries.DATA_COMPONENT_TYPE, "technology",
                key -> DataComponentType.<Identifier>builder().persistent(Identifier.CODEC)
                        .networkSynchronized(Identifier.STREAM_CODEC).build());
        Content.technologyCard = registrar.add(Registries.ITEM, "technology_card",
                key -> new TechnologyCard(new Item.Properties().setId(key).stacksTo(1)));
        listed.add(Content.technologyCard);
        Content.machineCategory = registrar.add(Registries.RECIPE_BOOK_CATEGORY, "machines",
                key -> new RecipeBookCategory());
        for (MachineKind kind : MachineKind.values()) {
            machine(kind);
        }
        Supplier<Block> generator = block("thermal_dynamo", ThermalDynamoBlock::new);
        Content.dynamo = registrar.add(Registries.BLOCK_ENTITY_TYPE, "thermal_dynamo",
                key -> new BlockEntityType<>(ThermalDynamoBlockEntity::new, Set.of(generator.get())));
        block("creative_energy_source", CreativeSourceBlock::new);
        block("cannon", CannonBlock::new);
        Content.arrowCannon = block("arrow_cannon", CannonBlock::new);
        Content.receiver = block("motion_receiver", Block::new);
        Supplier<Block> store = block("ammunition_store", AmmoStoreBlock::new);
        Content.ammoStore = registrar.add(Registries.BLOCK_ENTITY_TYPE, "ammunition_store",
                key -> new BlockEntityType<>(AmmoStoreBlockEntity::new, Set.of(store.get())));
        // Whoever sits in a turret has their head among its blocks, which stand at rest: they do not choke on them.
        Supplier<Block> controller = block("motion_controller", properties -> new ControllerBlock(properties
                .isViewBlocking((state, level, pos, box) -> false)
                .isSuffocating((state, level, pos) -> !state.getValue(ControllerBlock.MANNED))));
        Content.controller = registrar.add(Registries.BLOCK_ENTITY_TYPE, "motion_controller",
                key -> new BlockEntityType<>(ControllerBlockEntity::new, Set.of(controller.get())));
        // No item: it is only there while a group moves.
        Content.movingPart = registrar.add(Registries.BLOCK, "moving_part",
                key -> new MovingBlock(BlockBehaviour.Properties.of().setId(key).strength(-1.0F, 3600000.0F)
                        .noLootTable().noOcclusion().pushReaction(PushReaction.IMMOVEABLE)));
        // No item: it is only there while a hidden group is inside.
        Content.folded = registrar.add(Registries.BLOCK, "folded",
                key -> new FoldedBlock(BlockBehaviour.Properties.of().setId(key).strength(1.5F, 6.0F)
                        .noLootTable().noOcclusion().pushReaction(PushReaction.IMMOVEABLE)));
        Content.spinning = registrar.add(Registries.BLOCK, "spinning",
                key -> new SpinningBlock(BlockBehaviour.Properties.of().setId(key).strength(1.5F, 6.0F)
                        .dynamicShape().noLootTable().noOcclusion()
                        .isViewBlocking((state, level, pos, box) -> false).isSuffocating((state, level, pos) -> false)
                        .pushReaction(PushReaction.IMMOVEABLE)));
        Content.controllerMenu = registrar.add(Registries.MENU, "motion_controller",
                key -> new MenuType<>(ControllerMenu::new, FeatureFlags.DEFAULT_FLAGS));
        Content.deviceMenu = registrar.add(Registries.MENU, "device",
                key -> new MenuType<>(com.universium.astrafabrica.screen.DeviceMenu::new, FeatureFlags.DEFAULT_FLAGS));
        Content.shieldMenu = registrar.add(Registries.MENU, "shield",
                key -> new MenuType<>(com.universium.astrafabrica.screen.ShieldMenu::new, FeatureFlags.DEFAULT_FLAGS));
        Content.capacityCard = card("capacity_card", ShieldCard.Raises.CAPACITY, 1);
        card("advanced_capacity_card", ShieldCard.Raises.CAPACITY, 2);
        card("elite_capacity_card", ShieldCard.Raises.CAPACITY, 4);
        card("netherite_capacity_card", ShieldCard.Raises.CAPACITY, 8);
        Content.rechargeCard = card("recharge_card", ShieldCard.Raises.RECHARGE, 1);
        card("advanced_recharge_card", ShieldCard.Raises.RECHARGE, 2);
        card("elite_recharge_card", ShieldCard.Raises.RECHARGE, 4);
        card("netherite_recharge_card", ShieldCard.Raises.RECHARGE, 8);
        card("warding_card", ShieldCard.Raises.SPELLS, 1);
        Content.ironBullet = bullet("iron_bullet", 8);
        bullet("diamond_bullet", 11);
        bullet("netherite_bullet", 14);
        Content.bullet = registrar.add(Registries.ENTITY_TYPE, "bullet",
                key -> EntityType.Builder.<Bullet>of(Bullet::new, MobCategory.MISC).sized(0.25F, 0.25F)
                        .clientTrackingRange(6).updateInterval(10).build(key));
        Content.bulletShot = registrar.add(Registries.SOUND_EVENT, "bullet_shot",
                key -> SoundEvent.createVariableRangeEvent(Content.id("bullet_shot")));
        Content.drill = registrar.add(Registries.ITEM, "assembly_drill",
                key -> new Drill(new Item.Properties().setId(key).stacksTo(1)
                        .component(DataComponents.LORE, Drill.lore(0))));
        listed.add(Content.drill);
        registrar.add(Registries.CREATIVE_MODE_TAB, AstraFabrica.MOD_ID,
                key -> registrar.tab(Component.translatable("itemGroup.astrafabrica"),
                        () -> new ItemStack(oxygen.get()), listed));
    }
}
