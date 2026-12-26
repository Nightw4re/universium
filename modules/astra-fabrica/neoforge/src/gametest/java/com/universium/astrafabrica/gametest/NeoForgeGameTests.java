package com.universium.astrafabrica.gametest;

import com.universium.astrafabrica.AstraFabrica;
import com.universium.astrafabrica.Content;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Runs the shared game tests on NeoForge. */
@Mod(AstraFabrica.MOD_ID)
public final class NeoForgeGameTests {
    public NeoForgeGameTests(IEventBus modBus) {
        DeferredRegister<Consumer<GameTestHelper>> functions =
                DeferredRegister.create(Registries.TEST_FUNCTION, AstraFabrica.MOD_ID);
        AstraFabricaGameTests.bodies().forEach((name, body) -> functions.register(name, () -> body));
        functions.register(modBus);
        modBus.addListener(RegisterGameTestsEvent.class, event -> AstraFabricaGameTests.instances(
                event.registerEnvironment(Content.id("blocks"), new TestEnvironmentDefinition.AllOf(List.of())),
                event::registerTest));
    }
}
