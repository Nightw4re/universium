package com.universium.astrafabrica.fabric;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.gametest.AstraFabricaGameTests;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.registry.DynamicRegistrySetupCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;

/** Runs the shared game tests on Fabric. */
public final class FabricGameTests implements ModInitializer {
    @Override
    public void onInitialize() {
        AstraFabricaGameTests.bodies().forEach((name, body) ->
                Registry.register(BuiltInRegistries.TEST_FUNCTION, Content.id(name), body));
        // Tests are data of a world, so they go in whenever a server reads its data.
        DynamicRegistrySetupCallback.EVENT.register(view -> view.getOptional(Registries.TEST_INSTANCE).ifPresent(tests -> {
            Registry<TestEnvironmentDefinition<?>> environments =
                    view.getOptional(Registries.TEST_ENVIRONMENT).orElseThrow();
            AstraFabricaGameTests.instances(Registry.registerForHolder(environments, Content.id("blocks"),
                    new TestEnvironmentDefinition.AllOf(List.of())), (id, test) -> Registry.register(tests, id, test));
        }));
    }
}
