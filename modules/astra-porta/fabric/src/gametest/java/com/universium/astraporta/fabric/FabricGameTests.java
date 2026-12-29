package com.universium.astraporta.fabric;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Option;
import com.universium.astraporta.api.PortalControl;
import com.universium.astraporta.gametest.AstraPortaGameTests;
import com.universium.astraporta.gametest.TestLoader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistrySetupCallback;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import org.jspecify.annotations.Nullable;
import team.reborn.energy.api.EnergyStorage;

/** Runs the shared game tests on Fabric. */
public final class FabricGameTests implements ModInitializer, TestLoader {
    @Override
    public void onInitialize() {
        // The game test server looks no chunks far, which no server a person runs can do and the view library of
        // 26.4.1 does not survive.
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            if (server instanceof GameTestServer) {
                server.getPlayerList().setViewDistance(3);
            }
        });
        AstraPortaGameTests.prepare(this).forEach((name, body) -> Registry.register(BuiltInRegistries.TEST_FUNCTION,
                Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, name), body));
        // Tests are data of a world, so they go in whenever a server reads its data.
        DynamicRegistrySetupCallback.EVENT.register(view -> view.getOptional(Registries.TEST_INSTANCE).ifPresent(tests -> {
            Registry<TestEnvironmentDefinition<?>> environments =
                    view.getOptional(Registries.TEST_ENVIRONMENT).orElseThrow();
            Map<String, Holder<TestEnvironmentDefinition<?>>> made = new HashMap<>();
            AstraPortaGameTests.instances(
                    batch -> made.computeIfAbsent(batch, name -> Registry.registerForHolder(environments,
                            Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, name),
                            new TestEnvironmentDefinition.AllOf(List.of()))),
                    (id, test) -> Registry.register(tests, id, test));
        }));
    }

    @Override
    public boolean loaded(String mod) {
        return FabricLoader.getInstance().isModLoaded(mod);
    }

    @Override
    public @Nullable Energy energy(ServerLevel level, BlockPos pos) {
        EnergyStorage port = EnergyStorage.SIDED.find(level, pos, null);
        return port == null ? null : new Energy() {
            @Override
            public long insert(long amount, boolean commit) {
                try (Transaction transaction = Transaction.openOuter()) {
                    long taken = port.insert(amount, transaction);
                    if (commit) {
                        transaction.commit();
                    }
                    return taken;
                }
            }

            @Override
            public long extract(long amount) {
                try (Transaction transaction = Transaction.openOuter()) {
                    long drawn = port.extract(amount, transaction);
                    transaction.commit();
                    return drawn;
                }
            }

            @Override
            public long amount() {
                return port.getAmount();
            }
        };
    }

    @Override
    public @Nullable PortalControl control(ServerLevel level, BlockPos pos) {
        return FabricPorts.PORTAL_CONTROL.find(level, pos, null);
    }

    private static Runnable change(Option option, Number value) {
        FabricSettings settings = AstraPortaFabric.settingsFile();
        settings.set(option, value);
        return () -> settings.set(option, null);
    }

    @Override
    public Runnable transfer(int percent) {
        return change(Option.TRANSFER, percent);
    }

    @Override
    public Runnable chunks(int most) {
        return change(Option.CHUNKS, most);
    }

    @Override
    public Runnable option(Option option, int value) {
        return change(option, value);
    }

    /** Fabric events cannot be unregistered, so one listener refuses what is listed. */
    private static final java.util.Set<BlockPos> CLAIMED = new java.util.HashSet<>();
    static {
        net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.register(
                (level, player, pos, state, entity) -> !CLAIMED.contains(pos));
    }

    @Override
    public Runnable claim(BlockPos pos) {
        CLAIMED.add(pos);
        return () -> CLAIMED.remove(pos);
    }

    @Override
    public Runnable supergates() {
        List<Runnable> back = List.of(change(Option.SPAN, 128), change(Option.AREA, 20_000),
                change(Option.BLOCKS, 1_000));
        return () -> back.forEach(Runnable::run);
    }
}
