package com.universium.astrafabrica.gametest;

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
        AstraFabricaGameTests.bodies().forEach((name, body) -> functions.register(name, () -> body));
        functions.register(modBus);
        modBus.addListener(RegisterGameTestsEvent.class, event -> AstraFabricaGameTests.instances(
                event.registerEnvironment(Content.id("blocks"), new TestEnvironmentDefinition.AllOf(List.of())),
                event::registerTest));
    }
}
