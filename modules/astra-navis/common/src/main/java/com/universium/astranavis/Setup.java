package com.universium.astranavis;

import com.universium.astranavis.block.HeavyBlock;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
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

    private void all() {
        Content.helm = block("helm", HelmBlock::new);
        for (String name : new String[] {"engine", "travel_drive", "gyroscope", "stabiliser"}) {
            ModuleBlock.Aim aim = name.equals("engine") ? ModuleBlock.Aim.LOOK : ModuleBlock.Aim.UP;
            Supplier<Block> plain = block(name, properties -> new UpgradeBlock(properties, aim));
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
        // What the helm is made of, after the assignment's parts.
        listed.add(registrar.add(Registries.ITEM, "flight_recorder",
                key -> new Item(new Item.Properties().setId(key))));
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
