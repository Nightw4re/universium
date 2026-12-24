package com.universium.astraporta.neoforge;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Content;
import com.universium.astraporta.block.CamoEntity;
import com.universium.astraporta.block.ControllerBlock;
import com.universium.astraporta.block.ControllerEntity;
import com.universium.astraporta.block.CoreBlock;
import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.block.GateBlock;
import com.universium.astraporta.block.InterfaceBlock;
import com.universium.astraporta.gate.GateRef;
import com.universium.astraporta.gate.Upgrade;
import com.universium.astraporta.item.AccessCardItem;
import com.universium.astraporta.item.TabletItem;
import com.universium.astraporta.item.WritingItem;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Everything the mod adds to the registries. */
public final class Registration {
    private static final String ID = AstraPorta.MOD_ID;
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, ID);
    private static final DeferredRegister<TicketType> TICKETS = DeferredRegister.create(Registries.TICKET_TYPE, ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final List<Supplier<? extends Item>> LISTED = new ArrayList<>();

    private static BlockBehaviour.Properties gate(BlockBehaviour.Properties properties) {
        // Not indestructible, only sturdy. Pistons must not move parts of a gate.
        return properties.strength(5.0F, 12.0F).pushReaction(PushReaction.IMMOVEABLE).noOcclusion()
                .lightLevel(state -> state.getValue(GateBlock.ACTIVE) ? 10 : 0);
    }

    private static <B extends Block> DeferredBlock<B> block(String name,
            java.util.function.Function<BlockBehaviour.Properties, B> factory,
            java.util.function.UnaryOperator<BlockBehaviour.Properties> properties) {
        DeferredBlock<B> block = BLOCKS.registerBlock(name, factory, properties);
        LISTED.add(ITEMS.registerSimpleBlockItem(block));
        return block;
    }

    private static <I extends Item> DeferredItem<I> item(String name,
            java.util.function.Function<Item.Properties, I> factory,
            java.util.function.UnaryOperator<Item.Properties> properties) {
        DeferredItem<I> item = ITEMS.registerItem(name, factory, properties);
        LISTED.add(item);
        return item;
    }

    private static final DeferredBlock<GateBlock> FRAME = block("portal_frame", GateBlock::new, Registration::gate);
    private static final DeferredBlock<GateBlock> NODE = block("portal_node", GateBlock::new, Registration::gate);
    private static final DeferredBlock<CoreBlock> CORE = block("portal_core", CoreBlock::new, Registration::gate);
    private static final DeferredBlock<InterfaceBlock> INTERFACE =
            block("portal_interface", InterfaceBlock::new, Registration::gate);
    private static final DeferredBlock<ControllerBlock> CONTROLLER = block("portal_controller", ControllerBlock::new,
            properties -> properties.strength(3.0F).noOcclusion());

    private static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoreEntity>> CORE_ENTITY =
            ENTITIES.register("portal_core", () -> new BlockEntityType<>(CoreEntity::new, Set.of(CORE.get())));
    private static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CamoEntity>> CAMO_ENTITY =
            ENTITIES.register("camouflage", () -> new BlockEntityType<>(CamoEntity::new,
                    Set.of(FRAME.get(), NODE.get(), INTERFACE.get())));
    private static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ControllerEntity>> CONTROLLER_ENTITY =
            ENTITIES.register("portal_controller",
                    () -> new BlockEntityType<>(ControllerEntity::new, Set.of(CONTROLLER.get())));

    private static final DeferredHolder<DataComponentType<?>, DataComponentType<GateRef>> GATE_REF =
            COMPONENTS.register("gate", () -> DataComponentType.<GateRef>builder()
                    .persistent(GateRef.CODEC).networkSynchronized(GateRef.STREAM_CODEC).build());
    private static final DeferredHolder<TicketType, TicketType> TICKET = TICKETS.register("connection",
            () -> new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION
                    | TicketType.FLAG_KEEP_DIMENSION_ACTIVE));

    static {
        Map<Upgrade, Supplier<Item>> upgrades = new EnumMap<>(Upgrade.class);
        for (Upgrade upgrade : Upgrade.values()) {
            upgrades.put(upgrade, item(upgrade.id, Item::new, p -> p)::get);
        }
        Content.upgrades = upgrades;
        DeferredItem<TabletItem> tablet = item("portal_tablet", TabletItem::new, p -> p.stacksTo(1));
        DeferredItem<AccessCardItem> card = item("access_card", AccessCardItem::new, p -> p.stacksTo(1));
        item("address_scroll", p -> new WritingItem(p, false), p -> p);
        item("expedition_journal", p -> new WritingItem(p, false), p -> p);
        item("data_crystal", p -> new WritingItem(p, false), p -> p);
        item("address_fragment", p -> new WritingItem(p, true), p -> p);
        Content.accessCard = card::get;
        TABS.register("items", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + ID))
                .icon(() -> new ItemStack(CORE.get()))
                .displayItems((parameters, output) -> LISTED.forEach(entry -> output.accept(entry.get())))
                .build());

        Content.frame = FRAME::get;
        Content.node = NODE::get;
        Content.core = CORE::get;
        Content.gateInterface = INTERFACE::get;
        Content.controller = CONTROLLER::get;
        Content.coreEntity = CORE_ENTITY;
        Content.camoEntity = CAMO_ENTITY;
        Content.controllerEntity = CONTROLLER_ENTITY;
        Content.gateRef = GATE_REF;
        Content.ticket = TICKET;
    }

    private Registration() {
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        TICKETS.register(modBus);
        TABS.register(modBus);
    }
}
