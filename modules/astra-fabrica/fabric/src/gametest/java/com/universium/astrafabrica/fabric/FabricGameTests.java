package com.universium.astrafabrica.fabric;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.gametest.AstraFabricaGameTests;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistrySetupCallback;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.server.level.ServerLevel;
import team.reborn.energy.api.EnergyStorage;

/** Runs the shared game tests on Fabric. */
public final class FabricGameTests implements ModInitializer {
    @Override
    public void onInitialize() {
        AstraFabricaGameTests.cable = new AstraFabricaGameTests.Cable() {
            @Override
            public long push(ServerLevel level, BlockPos pos, Direction side, int amount, boolean commit) {
                try (Transaction transaction = Transaction.openOuter()) {
                    long taken = EnergyStorage.SIDED.find(level, pos, side).insert(amount, transaction);
                    if (commit) {
                        transaction.commit();
                    }
                    return taken;
                }
            }

            @Override
            public long pull(ServerLevel level, BlockPos pos, Direction side, int amount) {
                try (Transaction transaction = Transaction.openOuter()) {
                    long given = EnergyStorage.SIDED.find(level, pos, side).extract(amount, transaction);
                    transaction.commit();
                    return given;
                }
            }
        };
        // What a claim mod would do.
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> {
            AstraFabricaGameTests.ASKED.add(pos.immutable());
            return !AstraFabricaGameTests.PROTECTED.contains(pos);
        });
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
