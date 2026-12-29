package com.universium.astrafabrica.gametest;

import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import com.universium.astrafabrica.AstraFabrica;
import com.universium.astrafabrica.Content;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Runs the shared game tests on NeoForge. */
@Mod(AstraFabrica.MOD_ID)
public final class NeoForgeGameTests {
    public NeoForgeGameTests(IEventBus modBus) {
        DeferredRegister<Consumer<GameTestHelper>> functions =
                DeferredRegister.create(Registries.TEST_FUNCTION, AstraFabrica.MOD_ID);
        AstraFabricaGameTests.cable = new AstraFabricaGameTests.Cable() {
            @Override
            public long push(ServerLevel level, BlockPos pos, Direction side, int amount, boolean commit) {
                try (Transaction transaction = Transaction.openRoot()) {
                    long taken = level.getCapability(Capabilities.Energy.BLOCK, pos, side).insert(amount, transaction);
                    if (commit) {
                        transaction.commit();
                    }
                    return taken;
                }
            }

            @Override
            public long pull(ServerLevel level, BlockPos pos, Direction side, int amount) {
                try (Transaction transaction = Transaction.openRoot()) {
                    long given = level.getCapability(Capabilities.Energy.BLOCK, pos, side).extract(amount, transaction);
                    transaction.commit();
                    return given;
                }
            }
        };
        AstraFabricaGameTests.pipe = new AstraFabricaGameTests.Pipe() {
            @Override
            public int put(ServerLevel level, BlockPos pos, Direction side, ItemStack stack, boolean commit) {
                try (Transaction transaction = Transaction.openRoot()) {
                    int moved = ResourceHandlerUtil.insertStacking(
                            level.getCapability(Capabilities.Item.BLOCK, pos, side), ItemResource.of(stack),
                            stack.getCount(), transaction);
                    if (commit) {
                        transaction.commit();
                    }
                    return moved;
                }
            }

            @Override
            public int take(ServerLevel level, BlockPos pos, Direction side, Item item, int most) {
                var handler = level.getCapability(Capabilities.Item.BLOCK, pos, side);
                try (Transaction transaction = Transaction.openRoot()) {
                    int moved = 0;
                    for (int i = 0; i < handler.size() && moved < most; i++) {
                        moved += handler.extract(i, ItemResource.of(item), most - moved, transaction);
                    }
                    transaction.commit();
                    return moved;
                }
            }

            @Override
            public long units() {
                return 1;
            }

            @Override
            public long fill(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long units, boolean commit) {
                try (Transaction transaction = Transaction.openRoot()) {
                    int moved = ResourceHandlerUtil.insertStacking(
                            level.getCapability(Capabilities.Fluid.BLOCK, pos, side), FluidResource.of(fluid),
                            (int) units, transaction);
                    if (commit) {
                        transaction.commit();
                    }
                    return moved;
                }
            }

            @Override
            public long drain(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long units) {
                var handler = level.getCapability(Capabilities.Fluid.BLOCK, pos, side);
                try (Transaction transaction = Transaction.openRoot()) {
                    int moved = 0;
                    for (int i = 0; i < handler.size() && moved == 0; i++) {
                        moved = handler.extract(i, FluidResource.of(fluid), (int) units, transaction);
                    }
                    transaction.commit();
                    return moved;
                }
            }
        };
        // What a claim mod would do.
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, event -> {
            AstraFabricaGameTests.ASKED.add(event.getPos().immutable());
            if (AstraFabricaGameTests.PROTECTED.contains(event.getPos())) {
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, event -> {
            AstraFabricaGameTests.ASKED.add(event.getPos().immutable());
            if (AstraFabricaGameTests.PROTECTED.contains(event.getPos())) {
                event.setCanceled(true);
            }
        });
        if (net.neoforged.fml.ModList.get().isLoaded("ae2")) {
            AstraFabricaGameTests.bodies().put("a_pattern_provider_hands_over_a_batch", Ae2Check::run);
        }
        AstraFabricaGameTests.bodies().forEach((name, body) -> functions.register(name, () -> body));
        functions.register(modBus);
        modBus.addListener(RegisterGameTestsEvent.class, event -> AstraFabricaGameTests.instances(
                event.registerEnvironment(Content.id("blocks"), new TestEnvironmentDefinition.AllOf(List.of())),
                event::registerTest));
    }
}
