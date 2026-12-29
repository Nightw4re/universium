package com.universium.astraporta.gametest;

import com.universium.astraporta.Content;
import com.universium.astraporta.block.BatteryEntity;
import com.universium.astraporta.gate.GateRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/** What assignment 0.2 asks of the mod. */
final class AssignmentGameTests {
    private AssignmentGameTests() {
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
