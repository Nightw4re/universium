package com.universium.astraporta;

import com.universium.astraporta.ui.CoreMenu;
import com.universium.astraporta.block.BatteryBlock;
import com.universium.astraporta.block.BatteryEntity;
import com.universium.astraporta.block.CamoEntity;
import com.universium.astraporta.block.ConsoleBlock;
import com.universium.astraporta.block.ConsoleEntity;
import com.universium.astraporta.block.CoreBlock;
import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.block.GateBlock;
import com.universium.astraporta.block.InterfaceBlock;
import com.universium.astraporta.gate.GateRef;
import com.universium.astraporta.gate.Upgrade;
import com.universium.astraporta.item.AccessCardItem;
import com.universium.astraporta.item.CoreItem;
import com.universium.astraporta.item.TabletItem;
import com.universium.astraporta.item.WritingItem;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import com.universium.astraporta.world.FinishedGates;
import com.universium.astraporta.world.FoundCondition;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

/** Everything the mod adds to the registries. */
public final class Setup {
    private final Registrar registrar;
    private final List<Supplier<? extends Item>> listed = new ArrayList<>();

    private Setup(Registrar registrar) {
        this.registrar = registrar;
    }

    /** Called once by the entry point of the loader, which also fills {@link Content}. */
    public static void register(Registrar registrar) {
        new Setup(registrar).all();
    }

    private static BlockBehaviour.Properties gate(BlockBehaviour.Properties properties) {
        // Not indestructible, only sturdy. Pistons must not move parts of a gate.
        return properties.strength(50.0F, 1200.0F).pushReaction(PushReaction.IMMOVEABLE).noOcclusion()
                .lightLevel(state -> state.getValue(GateBlock.LIGHT));
    }

    private <B extends Block> Supplier<B> block(String name, Function<BlockBehaviour.Properties, B> factory,
                                                UnaryOperator<BlockBehaviour.Properties> properties) {
        Supplier<B> block = registrar.add(Registries.BLOCK, name,
                key -> factory.apply(properties.apply(BlockBehaviour.Properties.of().setId(key))));
        listed.add(registrar.add(Registries.ITEM, name,
                key -> new BlockItem(block.get(), new Item.Properties().setId(key).useBlockDescriptionPrefix())));
        return block;
    }

    private <I extends Item> Supplier<I> item(String name, Function<Item.Properties, I> factory,
                                              UnaryOperator<Item.Properties> properties) {
        Supplier<I> item = registrar.add(Registries.ITEM, name,
                key -> factory.apply(properties.apply(new Item.Properties().setId(key))));
        listed.add(item);
        return item;
    }

    private void all() {
        Supplier<GateBlock> frame = block("portal_frame", GateBlock::new, Setup::gate);
        Supplier<GateBlock> node = block("portal_node", GateBlock::new, Setup::gate);
        Supplier<CoreBlock> core = registrar.add(Registries.BLOCK, "portal_core",
                key -> new CoreBlock(gate(BlockBehaviour.Properties.of().setId(key))));
        listed.add(registrar.add(Registries.ITEM, "portal_core",
                key -> new CoreItem(core.get(), new Item.Properties().setId(key).useBlockDescriptionPrefix()
                        .stacksTo(1).fireResistant())));
        Supplier<InterfaceBlock> gateInterface = block("portal_interface", InterfaceBlock::new, Setup::gate);
        Supplier<ConsoleBlock> console = block("dialing_console", ConsoleBlock::new,
                properties -> properties.strength(3.0F).noOcclusion());
        Supplier<BatteryBlock> battery = block("gate_battery", BatteryBlock::new,
                properties -> properties.strength(3.0F).requiresCorrectToolForDrops());
        // Not a gate block: it does nothing until it is made into a Core again.
        Supplier<Block> damaged = registrar.add(Registries.BLOCK, "damaged_portal_core",
                key -> new Block(BlockBehaviour.Properties.of().setId(key).strength(3.0F)));
        listed.add(registrar.add(Registries.ITEM, "damaged_portal_core",
                key -> new BlockItem(damaged.get(), new Item.Properties().setId(key).useBlockDescriptionPrefix()
                        .stacksTo(1).fireResistant())));
        item("gate_stabilizer", Item::new, p -> p);

        Content.frame = frame::get;
        Content.node = node::get;
        Content.core = core::get;
        Content.gateInterface = gateInterface::get;
        Content.console = console::get;
        Content.coreEntity = registrar.add(Registries.BLOCK_ENTITY_TYPE, "portal_core",
                key -> registrar.blockEntityType(CoreEntity::new, Set.of(core.get())));
        Content.camoEntity = registrar.add(Registries.BLOCK_ENTITY_TYPE, "camouflage",
                key -> registrar.blockEntityType(CamoEntity::new,
                        Set.of(frame.get(), node.get(), gateInterface.get())));
        Content.consoleEntity = registrar.add(Registries.BLOCK_ENTITY_TYPE, "dialing_console",
                key -> registrar.blockEntityType(ConsoleEntity::new, Set.of(console.get())));
        Content.battery = battery::get;
        Content.damagedCore = damaged::get;
        Content.batteryEntity = registrar.add(Registries.BLOCK_ENTITY_TYPE, "gate_battery",
                key -> registrar.blockEntityType(BatteryEntity::new, Set.of(battery.get())));
        Content.storedEnergy = registrar.add(Registries.DATA_COMPONENT_TYPE, "stored_energy",
                key -> DataComponentType.<Long>builder().persistent(BatteryEntity.CODEC)
                        .networkSynchronized(ByteBufCodecs.VAR_LONG).build());
        Content.gateRef = registrar.add(Registries.DATA_COMPONENT_TYPE, "gate",
                key -> DataComponentType.<GateRef>builder()
                        .persistent(GateRef.CODEC).networkSynchronized(GateRef.STREAM_CODEC).build());
        registrar.add(Registries.LOOT_CONDITION_TYPE, "found", key -> FoundCondition.CODEC);
        registrar.add(Registries.STRUCTURE_PROCESSOR, "finished_gates", key -> FinishedGates.CODEC);
        Content.ticket = registrar.add(Registries.TICKET_TYPE, "connection",
                key -> new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION
                        | TicketType.FLAG_KEEP_DIMENSION_ACTIVE));

        Content.coreMenu = registrar.add(Registries.MENU, "portal_core",
                key -> registrar.menuType(CoreMenu::new));

        Map<Upgrade, Supplier<Item>> upgrades = new EnumMap<>(Upgrade.class);
        for (Upgrade upgrade : Upgrade.values()) {
            upgrades.put(upgrade, item(upgrade.id, Item::new, p -> p)::get);
            if (upgrade == Upgrade.VISION && !AstraPorta.platform().viewsAvailable()) {
                listed.removeLast();
            }
        }
        Content.upgrades = upgrades;
        item("portal_tablet", TabletItem::new, p -> p.stacksTo(1));
        Content.accessCard = item("access_card", AccessCardItem::new, p -> p.stacksTo(1))::get;
        item("address_scroll", p -> new WritingItem(p, false), p -> p);
        item("expedition_journal", p -> new WritingItem(p, false), p -> p);
        item("data_crystal", p -> new WritingItem(p, false), p -> p);
        item("address_fragment", p -> new WritingItem(p, true), p -> p);
        registrar.add(Registries.CREATIVE_MODE_TAB, "items", key -> registrar.tab(
                Component.translatable("itemGroup." + AstraPorta.MOD_ID), () -> new ItemStack(core.get()), listed));
    }
}
