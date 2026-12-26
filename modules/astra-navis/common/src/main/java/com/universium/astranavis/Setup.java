package com.universium.astranavis;

import com.universium.astranavis.block.AirBlock;
import com.universium.astranavis.block.AmmoStoreBlock;
import com.universium.astranavis.block.AmmoStoreBlockEntity;
import com.universium.astranavis.block.EnergyInterfaceBlock;
import com.universium.astranavis.block.EnergyInterfaceBlockEntity;
import com.universium.astranavis.block.HelmBlock;
import com.universium.astranavis.block.ModuleBlock;
import com.universium.astranavis.drill.AssemblyDrill;
import com.universium.astranavis.ship.ShipEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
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
        Supplier<Block> block = registrar.add(Registries.BLOCK, name,
                key -> factory.apply(BlockBehaviour.Properties.of().setId(key).strength(3.0F, 6.0F)));
        listed.add(registrar.add(Registries.ITEM, name,
                key -> new BlockItem(block.get(), new Item.Properties().setId(key).useBlockDescriptionPrefix())));
        return block;
    }

    private void all() {
        Content.helm = block("helm", HelmBlock::new);
        Supplier<Block> port = block("energy_interface", EnergyInterfaceBlock::new);
        Content.energyInterface = registrar.add(Registries.BLOCK_ENTITY_TYPE, "energy_interface",
                key -> new BlockEntityType<>(EnergyInterfaceBlockEntity::new, Set.of(port.get())));
        block("engine", properties -> new ModuleBlock(properties, ModuleBlock.Aim.LOOK));
        block("shield_generator", properties -> new ModuleBlock(properties, ModuleBlock.Aim.UP));
        block("cannon", properties -> new ModuleBlock(properties, ModuleBlock.Aim.LOOK));
        block("arrow_cannon", properties -> new ModuleBlock(properties, ModuleBlock.Aim.LOOK));
        Supplier<Block> store = block("ammunition_store", AmmoStoreBlock::new);
        Content.ammoStore = registrar.add(Registries.BLOCK_ENTITY_TYPE, "ammunition_store",
                key -> new BlockEntityType<>(AmmoStoreBlockEntity::new, Set.of(store.get())));
        block("travel_drive", properties -> new ModuleBlock(properties, ModuleBlock.Aim.UP));
        block("oxygen_generator", AirBlock::new);
        block("containment_shield", AirBlock::new);
        block("gyroscope", properties -> new ModuleBlock(properties, ModuleBlock.Aim.UP));
        block("stabiliser", properties -> new ModuleBlock(properties, ModuleBlock.Aim.UP));
        for (String heavy : new String[] {"gyroscope", "stabiliser", "travel_drive"}) {
            block("heavy_" + heavy, properties -> new ModuleBlock(properties, ModuleBlock.Aim.UP));
        }
        block("heavy_engine", properties -> new ModuleBlock(properties, ModuleBlock.Aim.LOOK));
        block("creative_reactor", properties -> new ModuleBlock(properties, ModuleBlock.Aim.UP));
        listed.add(registrar.add(Registries.ITEM, "assembly_drill",
                key -> new AssemblyDrill(new Item.Properties().setId(key).stacksTo(1))));
        Content.ship = registrar.add(Registries.ENTITY_TYPE, "ship",
                key -> EntityType.Builder.<ShipEntity>of(ShipEntity::new, MobCategory.MISC)
                        .sized(1.0F, 1.0F).noSummon().clientTrackingRange(16).updateInterval(1).build(key));
        registrar.add(Registries.CREATIVE_MODE_TAB, AstraNavis.MOD_ID,
                key -> registrar.tab(Component.translatable("itemGroup.astranavis"),
                        () -> new ItemStack(Content.helm.get()), listed));
    }
}
