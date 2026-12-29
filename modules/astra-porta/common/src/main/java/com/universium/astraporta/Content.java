package com.universium.astraporta;

import com.universium.astraporta.block.BatteryEntity;
import com.universium.astraporta.block.CamoEntity;
import com.universium.astraporta.block.ConsoleEntity;
import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.gate.GateRef;
import com.universium.astraporta.gate.Upgrade;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** What the loader registered; it fills these before the game uses them. */
public final class Content {
    public static Supplier<net.minecraft.world.inventory.MenuType<com.universium.astraporta.ui.CoreMenu>> coreMenu;
    /**
     * The creative energy source moved to Astra Fabrica. Loaders keep the old id of the block and item pointing there,
     * so that where Fabrica is installed, worlds keep what was placed and stored. Porta does not need that mod.
     */
    public static final Identifier SOURCE_WAS = Identifier.fromNamespaceAndPath("astraporta", "creative_energy_source");
    public static final Identifier SOURCE_NOW = Identifier.fromNamespaceAndPath("astrafabrica", "creative_energy_source");

    public static Supplier<Block> frame;
    public static Supplier<Block> node;
    public static Supplier<Block> core;
    public static Supplier<Block> gateInterface;
    public static Supplier<Block> console;
    public static Supplier<Block> battery;
    public static Supplier<Block> damagedCore;
    public static Supplier<BlockEntityType<BatteryEntity>> batteryEntity;
    public static Supplier<DataComponentType<Long>> storedEnergy;
    public static Supplier<BlockEntityType<CoreEntity>> coreEntity;
    public static Supplier<BlockEntityType<CamoEntity>> camoEntity;
    public static Supplier<BlockEntityType<ConsoleEntity>> consoleEntity;
    /** The identity carried by a Core item. */
    public static Supplier<DataComponentType<GateRef>> gateRef;
    public static Supplier<TicketType> ticket;
    public static Map<Upgrade, Supplier<Item>> upgrades;
    public static Supplier<Item> accessCard;

    private Content() {
    }
}
