package com.universium.astrafabrica;

import com.universium.astrafabrica.stellar.StellarFuel;
import com.universium.astrafabrica.stellar.StellarGeneratorBlockEntity;
import com.universium.astrafabrica.archive.ArchiveBlockEntity;
import com.universium.astrafabrica.archive.RepeaterBlockEntity;
import com.universium.astrafabrica.archive.ArchiveMenu;
import com.universium.astrafabrica.research.ResearchField;
import com.universium.astrafabrica.research.ResearchState;
import com.universium.astrafabrica.fluid.FluidKind;
import com.universium.astrafabrica.fluid.ReservoirBlockEntity;
import com.universium.astrafabrica.fluid.ReservoirContents;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.level.material.Fluid;
import com.universium.astrafabrica.machine.MachineBlockEntity;
import com.universium.astrafabrica.machine.MachineKind;
import com.universium.astrafabrica.machine.MachineMenu;
import com.universium.astrafabrica.machine.MachineRecipe;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import java.util.EnumMap;
import com.universium.astrafabrica.motion.ControllerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import com.universium.astrafabrica.motion.ControllerBlockEntity;
import com.universium.astrafabrica.block.AmmoStoreBlockEntity;
import com.universium.astrafabrica.block.EnergyInterfaceBlockEntity;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** What the mod adds, once the loader has registered it. */
public final class Content {
    /** Holds what is picked around it, where that does not reach the controller. */
    public static Supplier<Block> receiver;
    public static Supplier<BlockEntityType<EnergyInterfaceBlockEntity>> energyInterface;
    public static Supplier<BlockEntityType<com.universium.astrafabrica.block.ThermalDynamoBlockEntity>> dynamo;
    public static Supplier<BlockEntityType<com.universium.astrafabrica.shield.ShieldBlockEntity>> shield;
    public static Supplier<BlockEntityType<AmmoStoreBlockEntity>> ammoStore;
    public static Supplier<Block> arrowCannon;

    /**
     * Blocks and items that used to be of Astra Navis, by the path of their old id, and what they are now. Loaders make
     * the old ids aliases, so that worlds keep what was built and stored.
     */
    public static final Map<String, String> FROM_NAVIS = Map.of(
            "energy_interface", "energy_interface",
            "oxygen_generator", "oxygen_generator",
            "containment_shield", "containment_shield",
            "creative_reactor", "creative_energy_source",
            // The reactors of its earliest builds.
            "reactor", "energy_interface",
            "cannon", "cannon",
            "arrow_cannon", "arrow_cannon",
            "ammunition_store", "ammunition_store",
            "heavy_reactor", "energy_interface");

    public static Supplier<Item> drill;
    public static Supplier<Item> capacityCard;
    public static Supplier<Item> rechargeCard;
    public static Supplier<MenuType<com.universium.astrafabrica.screen.ShieldMenu>> shieldMenu;
    public static Supplier<Item> ironBullet;
    public static Supplier<net.minecraft.world.entity.EntityType<com.universium.astrafabrica.turret.Bullet>> bullet;
    public static Supplier<net.minecraft.sounds.SoundEvent> bulletShot;
    public static Supplier<Block> movingPart;
    public static Supplier<Block> folded;
    /** Only ever in a client's level, under a spinning model. */
    public static Supplier<Block> spinning;
    public static Supplier<MenuType<ControllerMenu>> controllerMenu;
    public static Supplier<MenuType<com.universium.astrafabrica.screen.DeviceMenu>> deviceMenu;
    public static Supplier<BlockEntityType<ControllerBlockEntity>> controller;

    /** Items that used to be of Astra Navis and are no blocks, by the path of their old id. */
    public static final Map<String, String> ITEMS_FROM_NAVIS = Map.of("assembly_drill", "assembly_drill");

    public static final Map<MachineKind, Supplier<BlockEntityType<MachineBlockEntity>>> machines =
            new EnumMap<>(MachineKind.class);
    public static final Map<MachineKind, Supplier<MenuType<MachineMenu>>> machineMenus = new EnumMap<>(MachineKind.class);
    public static final Map<MachineKind, Supplier<RecipeType<MachineRecipe>>> machineRecipes =
            new EnumMap<>(MachineKind.class);
    public static final Map<MachineKind, Supplier<RecipeSerializer<MachineRecipe>>> machineSerializers =
            new EnumMap<>(MachineKind.class);
    public static Supplier<RecipeBookCategory> machineCategory;

    public static final Map<FluidKind, Supplier<Fluid>> fluids = new EnumMap<>(FluidKind.class);
    public static Supplier<BlockEntityType<ReservoirBlockEntity>> reservoir;
    public static Supplier<DataComponentType<ReservoirContents>> reservoirContents;

    public static Supplier<Item> technologyCard;
    public static Supplier<DataComponentType<Identifier>> technology;

    public static Supplier<Item> blankCard;

    public static Supplier<RecipeType<ResearchField>> researchRecipes;
    public static Supplier<RecipeSerializer<ResearchField>> researchSerializer;
    public static Supplier<DataComponentType<ResearchState>> research;

    public static Supplier<BlockEntityType<ArchiveBlockEntity>> archive;
    public static Supplier<BlockEntityType<RepeaterBlockEntity>> repeater;
    public static Supplier<MenuType<ArchiveMenu>> archiveMenu;

    public static Supplier<DataComponentType<Integer>> suitAir;
    public static Supplier<DataComponentType<Integer>> suitEnergy;

    public static Supplier<BlockEntityType<StellarGeneratorBlockEntity>> stellarGenerator;
    public static Supplier<RecipeType<StellarFuel>> stellarFuels;
    public static Supplier<RecipeSerializer<StellarFuel>> stellarSerializer;

    private Content() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(AstraFabrica.MOD_ID, path);
    }

    public static Identifier navisId(String path) {
        return Identifier.fromNamespaceAndPath("astranavis", path);
    }
}
