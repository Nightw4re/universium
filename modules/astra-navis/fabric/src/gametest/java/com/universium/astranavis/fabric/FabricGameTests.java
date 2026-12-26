package com.universium.astranavis.fabric;

import com.universium.astranavis.Content;
import com.universium.astranavis.gametest.AstraNavisGameTests;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.registry.DynamicRegistrySetupCallback;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import team.reborn.energy.api.EnergyStorage;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;

/** Runs the shared game tests on Fabric. */
public final class FabricGameTests implements ModInitializer {
    @Override
    public void onInitialize() {
        AstraNavisGameTests.cable = (level, at, amount, keep) -> {
            var port = EnergyStorage.SIDED.find(level, at, null);
            try (var transaction = Transaction.openOuter()) {
                long taken = port.insert(amount, transaction);
                if (keep) {
                    transaction.commit();
                }
                return taken;
            }
        };
        AstraNavisGameTests.bodies().forEach((name, body) ->
                Registry.register(BuiltInRegistries.TEST_FUNCTION, Content.id(name), body));
        // Tests are data of a world, so they go in whenever a server reads its data.
        DynamicRegistrySetupCallback.EVENT.register(view -> view.getOptional(Registries.TEST_INSTANCE).ifPresent(tests -> {
            Registry<TestEnvironmentDefinition<?>> environments =
                    view.getOptional(Registries.TEST_ENVIRONMENT).orElseThrow();
            AstraNavisGameTests.instances(Registry.registerForHolder(environments, Content.id("ships"),
                    new TestEnvironmentDefinition.AllOf(List.of())), (id, test) -> Registry.register(tests, id, test));
        }));
    }
}
