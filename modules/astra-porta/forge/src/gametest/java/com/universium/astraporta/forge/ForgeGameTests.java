package com.universium.astraporta.forge;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Option;
import com.universium.astraporta.api.PortalControl;
import com.universium.astraporta.gametest.AstraPortaGameTests;
import com.universium.astraporta.gametest.ClientSmoke;
import com.universium.astraporta.gametest.TestLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Runs the shared game tests and the client smoke test on Forge. */
@Mod("astraporta_gametest")
public final class ForgeGameTests implements TestLoader {
    public ForgeGameTests(FMLJavaModLoadingContext context) {
        DeferredRegister<Consumer<GameTestHelper>> functions =
                DeferredRegister.create(Registries.TEST_FUNCTION, AstraPorta.MOD_ID);
        AstraPortaGameTests.prepare(this).forEach((name, body) -> functions.register(name, () -> body));
        functions.register(context.getModBusGroup());
        AddPackFindersEvent.BUS.addListener(event -> {
            if (event.getPackType() == PackType.SERVER_DATA) {
                event.addRepositorySource(TestPack.source());
            }
        });
        if (FMLEnvironment.dist == Dist.CLIENT && Boolean.getBoolean("astraporta.smoke")) {
            ClientSmoke smoke = new ClientSmoke(mod -> ModList.isLoaded(mod));
            TickEvent.ClientTickEvent.Post.BUS.addListener(event -> smoke.tick(Minecraft.getInstance()));
        }
    }

    @Override
    public boolean loaded(String mod) {
        return ModList.isLoaded(mod);
    }

    @Override
    public @Nullable Energy energy(ServerLevel level, BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        IEnergyStorage port = entity == null ? null
                : entity.getCapability(ForgeCapabilities.ENERGY, null).orElse(null);
        return port == null ? null : new Energy() {
            @Override
            public long insert(long amount, boolean commit) {
                return port.receiveEnergy((int) amount, !commit);
            }

            @Override
            public long extract(long amount) {
                return port.extractEnergy((int) amount, false);
            }

            @Override
            public long amount() {
                return port.getEnergyStored();
            }
        };
    }

    @Override
    public long mostRead() {
        return Integer.MAX_VALUE;
    }

    @Override
    public @Nullable PortalControl control(ServerLevel level, BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        return entity == null ? null : entity.getCapability(ForgePorts.PORTAL_CONTROL, null).orElse(null);
    }

    /** Changes values the way a server owner does in the settings file; returns how to take that back. */
    private static Runnable change(Option[] options, int[] values) {
        List<Runnable> back = new ArrayList<>();
        for (int i = 0; i < options.length; i++) {
            var setting = ServerConfig.integer(options[i]);
            int before = setting.get();
            setting.set(values[i]);
            back.add(() -> setting.set(before));
        }
        return () -> back.forEach(Runnable::run);
    }

    @Override
    public Runnable transfer(int percent) {
        return change(new Option[]{Option.TRANSFER}, new int[]{percent});
    }

    @Override
    public Runnable option(Option option, int value) {
        return change(new Option[]{option}, new int[]{value});
    }

    private static final java.util.Set<BlockPos> CLAIMED = new java.util.HashSet<>();
    private static boolean listening;

    @Override
    public Runnable claim(BlockPos pos) {
        if (!listening) {
            listening = true;
            net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent.BUS.addListener(
                    (java.util.function.Predicate<net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent>)
                            event -> CLAIMED.contains(event.getPos()));
        }
        CLAIMED.add(pos);
        return () -> CLAIMED.remove(pos);
    }

    @Override
    public Runnable chunks(int most) {
        return change(new Option[]{Option.CHUNKS}, new int[]{most});
    }

    @Override
    public Runnable supergates() {
        return change(new Option[]{Option.SPAN, Option.AREA, Option.BLOCKS}, new int[]{128, 20_000, 1_000});
    }
}
