package com.universium.astranavis.gametest;

import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.Content;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Runs the shared game tests on NeoForge. */
@Mod(AstraNavis.MOD_ID)
public final class NeoForgeGameTests {
    public NeoForgeGameTests(IEventBus modBus) {
        AstraNavisGameTests.cable = (level, at, amount, keep) -> {
            var port = level.getCapability(Capabilities.Energy.BLOCK, at, null);
            try (var transaction = Transaction.openRoot()) {
                int taken = port.insert((int) amount, transaction);
                if (keep) {
                    transaction.commit();
                }
                return taken;
            }
        };
        DeferredRegister<Consumer<GameTestHelper>> functions =
                DeferredRegister.create(Registries.TEST_FUNCTION, AstraNavis.MOD_ID);
        AstraNavisGameTests.bodies().forEach((name, body) -> functions.register(name, () -> body));
        functions.register(modBus);
        modBus.addListener(RegisterGameTestsEvent.class, event -> AstraNavisGameTests.instances(
                event.registerEnvironment(Content.id("ships"), new TestEnvironmentDefinition.AllOf(List.of())),
                event::registerTest));
    }
}
