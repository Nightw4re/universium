package com.universium.astranavis;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ItemLore;
import com.universium.astranavis.item.ShipShieldCard;
import com.universium.astranavis.block.HeavyBlock;
import net.minecraft.world.level.block.AmethystClusterBlock;
import com.universium.astranavis.block.BuddingCrystalBlock;
import com.universium.astranavis.block.JumpBeaconBlock;
import com.universium.astranavis.block.PowerBankBlock;
import com.universium.astranavis.fluid.ShipFluid;
import com.universium.astranavis.block.HelmBlock;
import com.universium.astranavis.block.ModuleBlock;
import com.universium.astranavis.block.UpgradeBlock;
import com.universium.astranavis.item.UpgradeCard;
import com.universium.astranavis.menu.UpgradeMenu;
import com.universium.astranavis.ship.ShipEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.block.entity.BlockEntityType;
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
        Supplier<Block> block = unlisted(name, factory);
        listed.add(() -> block.get().asItem());
        return block;
    }

    private Supplier<Block> unlisted(String name, Function<BlockBehaviour.Properties, Block> factory) {
        Supplier<Block> block = registrar.add(Registries.BLOCK, name,
                key -> factory.apply(BlockBehaviour.Properties.of().setId(key).strength(3.0F, 6.0F)));
        registrar.add(Registries.ITEM, name,
                key -> new BlockItem(block.get(), new Item.Properties().setId(key).useBlockDescriptionPrefix()));
        return block;
    }

    private void item(String name) {
        listed.add(registrar.add(Registries.ITEM, name, key -> new Item(new Item.Properties().setId(key))));
    }

    private void source(String name, String carried) {
        source(name, carried, Blocks.IRON_ORE);
    }

    private void source(String name, String carried, Block like) {
        Supplier<Block> block = registrar.add(Registries.BLOCK, name,
                key -> new Block(BlockBehaviour.Properties.ofFullCopy(like).setId(key)));
        listed.add(registrar.add(Registries.ITEM, name,
                key -> new BlockItem(block.get(), new Item.Properties().setId(key).useBlockDescriptionPrefix())));
        if (carried != null) {
            item(carried);
        }
    }

    /**
     * A crystal that grows: the budding block, which cannot be taken along, three buds and the grown crystal, which
     * drops what is carried.
     */
    private void crystal(String name, String carried) {
        List<Supplier<Block>> stages = new ArrayList<>();
        stages.add(stage("small_" + name + "_bud", 3, 8, Blocks.SMALL_AMETHYST_BUD, false));
        stages.add(stage("medium_" + name + "_bud", 4, 10, Blocks.MEDIUM_AMETHYST_BUD, false));
        stages.add(stage("large_" + name + "_bud", 5, 10, Blocks.LARGE_AMETHYST_BUD, false));
        stages.add(stage(name + "_crystal", 7, 10, Blocks.AMETHYST_CLUSTER, true));
        Supplier<Block> budding = registrar.add(Registries.BLOCK, "budding_" + name, key -> new BuddingCrystalBlock(
                BlockBehaviour.Properties.ofFullCopy(Blocks.BUDDING_AMETHYST).setId(key), stages));
        listed.add(registrar.add(Registries.ITEM, "budding_" + name,
                key -> new BlockItem(budding.get(), new Item.Properties().setId(key).useBlockDescriptionPrefix())));
        listed.add(registrar.add(Registries.ITEM, name + "_crystal", key -> new BlockItem(stages.get(3).get(),
                new Item.Properties().setId(key).useBlockDescriptionPrefix())));
        item(carried);
    }

    private Supplier<Block> stage(String name, float height, float width, Block like, boolean grown) {
        return registrar.add(Registries.BLOCK, name, key -> {
            BlockBehaviour.Properties properties = BlockBehaviour.Properties.ofFullCopy(like).setId(key);
            return new AmethystClusterBlock(height, width,
                    grown ? properties.requiresCorrectToolForDrops() : properties.noLootTable());
        });
    }

    /** A fluid and its bucket. It lives in tanks and buckets only. */
    private void fluid(ShipFluid kind) {
        // The two ask for each other: the bucket is registered after the fluid and looked up when asked.
        List<Supplier<Item>> bucket = new ArrayList<>(1);
        Supplier<Fluid> fluid = registrar.add(Registries.FLUID, kind.id,
                key -> registrar.fluid(kind, () -> bucket.get(0).get()));
        Content.fluids.put(kind, fluid);
        bucket.add(registrar.add(Registries.ITEM, kind.id + "_bucket", key -> new BucketItem(fluid.get(),
                new Item.Properties().setId(key).craftRemainder(Items.BUCKET).stacksTo(1))));
        listed.add(bucket.get(0));
    }

    private void all() {
        Content.helm = block("helm", HelmBlock::new);
        for (String name : new String[] {"engine", "travel_drive", "gyroscope", "stabiliser"}) {
            ModuleBlock.Aim aim = name.equals("engine") ? ModuleBlock.Aim.LOOK : ModuleBlock.Aim.UP;
            Supplier<Block> plain = block(name, properties -> new UpgradeBlock(properties, aim,
                    name.equals("engine") ? 6 : 4));
            // Kept so that what was built with them is not lost, and offered to nobody.
            unlisted("heavy_" + name, properties -> new HeavyBlock(properties.randomTicks(), aim, plain));
        }
        for (UpgradeCard.Kind kind : UpgradeCard.Kind.values()) {
            for (int tier = 1; tier <= kind.tiers(); tier++) {
                int of = tier;
                listed.add(registrar.add(Registries.ITEM, kind.item(tier), key -> new UpgradeCard(
                        new Item.Properties().setId(key).stacksTo(16), kind, of)));
            }
        }
        // The modules only the larger ships use.
        block("ship_power_bank", properties -> new PowerBankBlock(properties));
        listed.add(registrar.add(Registries.ITEM, "ship_shield_card", key -> new ShipShieldCard(new Item.Properties()
                .setId(key).stacksTo(16).component(DataComponents.LORE, new ItemLore(List.of(
                        Component.translatable("item.astranavis.ship_shield_card.use")))))));
        block("jump_beacon", JumpBeaconBlock::new);
        // Nine of a thing, to keep and to build with.
        block("gravitite_block", Block::new);
        block("raw_caelium_block", Block::new);
        block("raw_unobtanium_block", Block::new);
        block("meteoric_nickel_block", Block::new);
        block("caelium_block", Block::new);
        block("unobtanium_block", Block::new);
        block("meteor_alloy_block", Block::new);
        // What is mined or gathered, and what is carried away from it where that is not the block itself.
        source("caelium_ore", "raw_caelium");
        crystal("gravitite", "gravitite");
        source("phase_salt", null, Blocks.SAND);
        crystal("unobtanium", "raw_unobtanium");
        source("origin_seed_pod", "origin_seed", Blocks.PUMPKIN);
        source("meteoric_nickel_ore", "meteoric_nickel");
        source("void_geode", null);
        // The parts of the assignment that only ships use.
        for (String part : new String[] {"flight_recorder", "caelium_ingot", "lift_chamber", "hull_segment",
                "gravity_lattice", "phase_coupler", "unobtanium_ingot", "singularity_anchor", "meteor_alloy",
                "void_prism", "city_bearing", "drive_segment", "jump_circuit", "inertial_damper",
                "superdense_plate"}) {
            item(part);
        }
        for (ShipFluid kind : ShipFluid.values()) {
            fluid(kind);
        }
        Content.upgradeMenu = registrar.add(Registries.MENU, "upgrade",
                key -> new MenuType<>(UpgradeMenu::new, FeatureFlags.DEFAULT_FLAGS));
        Content.ship = registrar.add(Registries.ENTITY_TYPE, "ship",
                key -> EntityType.Builder.<ShipEntity>of(ShipEntity::new, MobCategory.MISC)
                        .sized(1.0F, 1.0F).noSummon().clientTrackingRange(16).updateInterval(1).build(key));
        registrar.add(Registries.CREATIVE_MODE_TAB, AstraNavis.MOD_ID,
                key -> registrar.tab(Component.translatable("itemGroup.astranavis"),
                        () -> new ItemStack(Content.helm.get()), listed));
    }
}
