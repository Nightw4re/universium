package com.universium.astraporta.gametest;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.api.PortalControl;
import com.universium.astraporta.neoforge.AstraPortaCapabilities;
import com.universium.astraporta.neoforge.LimitsOverride;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import java.util.List;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/** Runs the shared game tests on NeoForge. */
@Mod(AstraPorta.MOD_ID)
public final class NeoForgeGameTests implements TestLoader {
    @Override
    public void linkAe2(ItemStack tablet, GlobalPos accessPoint) {
        Ae2TestLink.link(tablet, accessPoint);
    }

    @Override
    public String describeAe2(ServerLevel level, BlockPos accessPoint) {
        return Ae2TestLink.describe(level, accessPoint);
    }

    public NeoForgeGameTests(IEventBus modBus) {
        DeferredRegister<Consumer<GameTestHelper>> functions =
                DeferredRegister.create(Registries.TEST_FUNCTION, AstraPorta.MOD_ID);
        AstraPortaGameTests.prepare(this).forEach((name, body) -> functions.register(name, () -> body));
        functions.register(modBus);
        modBus.addListener(RegisterGameTestsEvent.class, event -> AstraPortaGameTests.instances(
                batch -> event.registerEnvironment(Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, batch),
                        new TestEnvironmentDefinition.AllOf(List.of())),
                event::registerTest));
    }

    @Override
    public boolean loaded(String mod) {
        return ModList.get().isLoaded(mod);
    }

    @Override
    public @Nullable Energy energy(ServerLevel level, BlockPos pos) {
        EnergyHandler port = level.getCapability(Capabilities.Energy.BLOCK, pos, null);
        return port == null ? null : new Energy() {
            @Override
            public long insert(long amount, boolean commit) {
                try (Transaction transaction = Transaction.openRoot()) {
                    int taken = port.insert((int) amount, transaction);
                    if (commit) {
                        transaction.commit();
                    }
                    return taken;
                }
            }

            @Override
            public long extract(long amount) {
                try (Transaction transaction = Transaction.openRoot()) {
                    long drawn = port.extract((int) amount, transaction);
                    transaction.commit();
                    return drawn;
                }
            }

            @Override
            public long amount() {
                return port.getAmountAsLong();
            }
        };
    }

    @Override
    public @Nullable PortalControl control(ServerLevel level, BlockPos pos) {
        return level.getCapability(AstraPortaCapabilities.PORTAL_CONTROL, pos, null);
    }

    @Override
    public Runnable transfer(int percent) {
        return LimitsOverride.transfer(percent);
    }

    @Override
    public Runnable chunks(int most) {
        return LimitsOverride.chunks(most);
    }

    @Override
    public Runnable option(com.universium.astraporta.Option option, int value) {
        return LimitsOverride.option(option, value);
    }

    @Override
    public Runnable claim(BlockPos pos) {
        Consumer<net.neoforged.neoforge.event.level.block.BreakBlockEvent> refuse = event -> {
            if (event.getPos().equals(pos)) {
                event.setCanceled(true);
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                net.neoforged.neoforge.event.level.block.BreakBlockEvent.class, refuse);
        return () -> net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(refuse);
    }

    @Override
    public Runnable supergates() {
        return LimitsOverride.supergates();
    }
}
