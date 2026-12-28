package com.universium.astrafabrica.gametest;

import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import org.slf4j.LoggerFactory;

/** Asks the machines the way a pattern provider does; only when Applied Energistics 2 is in the run (-Pae2). */
final class Ae2Check {
    private Ae2Check() {
    }

    static void run(net.minecraft.gametest.framework.GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 260, 0));
        level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK.getValue(Content.id("alloy_press")).defaultBlockState());
        ICraftingMachine machine = ICraftingMachine.of(level, at, Direction.NORTH);
        helper.assertTrue(machine != null && machine.acceptsPlans(), Component.literal("found by AE2"));
        ItemLike ferrite = BuiltInRegistries.ITEM.getValue(Content.id("raw_ferrite"));
        var half = new KeyCounter();
        half.add(AEItemKey.of(Items.IRON_INGOT), 1);
        helper.assertTrue(!machine.pushPattern(null, new KeyCounter[]{half}, Direction.SOUTH),
                Component.literal("not half a batch"));
        var rest = new KeyCounter();
        rest.add(AEItemKey.of(ferrite), 1);
        helper.assertTrue(machine.pushPattern(null, new KeyCounter[]{half, rest}, Direction.SOUTH),
                Component.literal("the whole one"));
        var press = (MachineBlockEntity) level.getBlockEntity(at);
        helper.assertTrue(press.getItem(0).getCount() + press.getItem(1).getCount() == 2,
                Component.literal("and it lies in the press"));
        LoggerFactory.getLogger("astrafabrica").info("AE2 CHECK PASSED");
        press.clearContent();
        level.removeBlock(at, false);
        helper.succeed();
    }
}
