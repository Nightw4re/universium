package com.universium.astrafabrica.fabric;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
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
        AstraFabricaGameTests.pipe = new AstraFabricaGameTests.Pipe() {
            @Override
            public int put(ServerLevel level, BlockPos pos, Direction side, ItemStack stack, boolean commit) {
                try (Transaction transaction = Transaction.openOuter()) {
                    long moved = ItemStorage.SIDED.find(level, pos, side)
                            .insert(ItemVariant.of(stack), stack.getCount(), transaction);
                    if (commit) {
                        transaction.commit();
                    }
                    return (int) moved;
                }
            }

            @Override
            public int take(ServerLevel level, BlockPos pos, Direction side, Item item, int most) {
                try (Transaction transaction = Transaction.openOuter()) {
                    long moved = ItemStorage.SIDED.find(level, pos, side).extract(ItemVariant.of(item), most, transaction);
                    transaction.commit();
                    return (int) moved;
                }
            }

            @Override
            public long units() {
                return 81;
            }

            @Override
            public long fill(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long units, boolean commit) {
                try (Transaction transaction = Transaction.openOuter()) {
                    long moved = FluidStorage.SIDED.find(level, pos, side)
                            .insert(FluidVariant.of(fluid), units, transaction);
                    if (commit) {
                        transaction.commit();
                    }
                    return moved;
                }
            }

            @Override
            public long drain(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long units) {
                try (Transaction transaction = Transaction.openOuter()) {
                    long moved = FluidStorage.SIDED.find(level, pos, side)
                            .extract(FluidVariant.of(fluid), units, transaction);
                    transaction.commit();
                    return moved;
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
