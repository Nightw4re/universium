package com.universium.astraporta.gametest;

import com.universium.astrafabrica.api.PlayerProperties;
import com.universium.astraporta.Content;
import com.universium.astraporta.api.GateAddresses;
import com.universium.astraporta.connection.Connections;
import com.universium.astraporta.gate.GateRegistry;
import com.universium.astraporta.world.ReservedGates;
import com.universium.astraporta.block.BatteryEntity;
import com.universium.astraporta.gate.GateRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** What assignment 0.2 asks of the mod. */
final class AssignmentGameTests {
    private AssignmentGameTests() {
    }

    /** A destination that asks a property opens only to a player who has it, and to no machine. */
    static void protectedDialing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        GateRecord record = AstraPortaGameTests.gate(helper, 0);
        record.energy.add(record.energy.capacity());
        GateRegistry registry = GateRegistry.get(server);
        Identifier key = Identifier.parse("astraporta_test:protected");
        Identifier property = Identifier.parse("astraporta_test:clearance");
        List<ReservedGates.Definition> before = ReservedGates.definitions();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Set<ServerPlayer> holders = new HashSet<>();
        PlayerProperties.Provider provider = new PlayerProperties.Provider() {
            @Override
            public boolean knows(Identifier asked) {
                return asked.equals(property);
            }

            @Override
            public boolean has(ServerPlayer who, Identifier asked) {
                return holders.contains(who);
            }
        };
        PlayerProperties.provide(provider);
        try {
            ReservedGates.define(Stream.concat(before.stream(), Stream.of(new ReservedGates.Definition(key.toString(),
                    "minecraft:overworld", new BlockPos(9_000, 64, 9_000), "xy",
                    List.of(" NNN ", "N...N", "N...N", "N...F", " FCF "), List.of(), 0, "", "", "", 1, 0, "", "", "",
                    property.toString()))).toList());
            String address = GateAddresses.address(server, key).orElseThrow();
            helper.assertTrue(address.equals(GateAddresses.address(server, key).orElseThrow())
                    && GateAddresses.verify(server, key, address), "one lasting address");
            helper.assertTrue(!GateAddresses.verify(server, key, record.address)
                    && GateAddresses.address(server, Identifier.parse("astraporta_test:none")).isEmpty(),
                    "never another gate");
            Connections connections = registry.connections(server);
            helper.assertTrue(connections.dial(record, address, null) == Connections.Result.NO_PROPERTY,
                    "a machine holds no property");
            helper.assertTrue(connections.dial(record, address, player) == Connections.Result.NO_PROPERTY,
                    "a player without it is refused");
            holders.add(player);
            helper.assertTrue(connections.dial(record, address, player) == Connections.Result.OK,
                    "the holder dials");
            connections.close(record);
            registry.delete(registry.byAddress(address));
        } finally {
            ReservedGates.define(before);
            PlayerProperties.withdraw(provider);
        }
        helper.succeed();
    }

    /** A broken Core and its parts make one new Core, and the bottle of the breath comes back. */
    static void repair(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var recipe = (CraftingRecipe) level.getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE,
                Identifier.parse("astraporta:restored_portal_core"))).orElseThrow().value();
        List<ItemStack> parts = List.of(new ItemStack(Content.damagedCore.get()), new ItemStack(Items.END_ROD),
                new ItemStack(Items.END_ROD), new ItemStack(Items.SCULK_SHRIEKER),
                new ItemStack(Items.SCULK_SHRIEKER), new ItemStack(Items.NETHER_STAR),
                new ItemStack(Items.NETHERITE_INGOT), new ItemStack(Items.DRAGON_BREATH), ItemStack.EMPTY);
        CraftingInput input = CraftingInput.of(3, 3, parts);
        helper.assertTrue(recipe.matches(input, level), "the parts repair a Core");
        ItemStack core = recipe.assemble(input);
        helper.assertTrue(core.is(Content.core.get().asItem()) && core.getCount() == 1
                && !core.has(Content.gateRef.get()), "a new Core without an address");
        helper.assertTrue(recipe.getRemainingItems(input).stream().anyMatch(s -> s.is(Items.GLASS_BOTTLE)),
                "the bottle comes back");
        helper.succeed();
    }

    /** A battery beside an Interface or a Core feeds the gate at its transfer and keeps the rest when mined. */
    static void battery(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = AstraPortaGameTests.gate(helper, 0);
        BlockPos beside = record.pos().offset(0, 0, 1);
        level.setBlock(beside, Content.battery.get().defaultBlockState(), 3);
        BatteryEntity battery = (BatteryEntity) level.getBlockEntity(beside);
        helper.assertTrue(battery.amount() == 0 && battery.capacity() == 8_000_000L, "it starts empty, 8 MFE");
        helper.assertTrue(battery.insert(10_000) == 4_096 && battery.insert(10_000) == 0, "4096 FE a tick");
        long before = record.energy.amount() + record.shield.amount();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(battery.amount() == 0, "the gate takes it"))
                .thenExecute(() -> {
                    helper.assertTrue(record.energy.amount() + record.shield.amount() == before + 4_096,
                            "all of it and no more arrived");
                    level.setBlock(beside, Blocks.AIR.defaultBlockState(), 3);
                    BlockPos apart = beside.offset(0, 0, 2);
                    level.setBlock(apart, Content.battery.get().defaultBlockState(), 3);
                    BatteryEntity alone = (BatteryEntity) level.getBlockEntity(apart);
                    alone.insert(1_000);
                    List<ItemStack> drops = Block.getDrops(level.getBlockState(apart), level, apart, alone, null,
                            new ItemStack(Items.IRON_PICKAXE));
                    helper.assertTrue(drops.size() == 1
                            && drops.getFirst().getOrDefault(Content.storedEnergy.get(), 0L) == 1_000L,
                            "the mined battery keeps its energy");
                })
                .thenSucceed();
    }
}
