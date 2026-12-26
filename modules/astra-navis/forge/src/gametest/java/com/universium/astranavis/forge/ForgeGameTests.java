package com.universium.astranavis.forge;

import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.gametest.AstraNavisGameTests;
import com.universium.astranavis.gametest.ClientSmoke;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.packs.PackType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DeferredRegister;

/** Runs the shared game tests and the client smoke test on Forge. */
@Mod("astranavis_gametest")
public final class ForgeGameTests {
    public ForgeGameTests(FMLJavaModLoadingContext context) {
        AstraNavisGameTests.cable = (level, at, amount, keep) -> level.getBlockEntity(at)
                .getCapability(ForgeCapabilities.ENERGY, null)
                .map(port -> port.receiveEnergy((int) amount, !keep)).orElse(0);
        DeferredRegister<Consumer<GameTestHelper>> functions =
                DeferredRegister.create(Registries.TEST_FUNCTION, AstraNavis.MOD_ID);
        AstraNavisGameTests.bodies().forEach((name, body) -> functions.register(name, () -> body));
        functions.register(context.getModBusGroup());
        AddPackFindersEvent.BUS.addListener(event -> {
            if (event.getPackType() == PackType.SERVER_DATA) {
                event.addRepositorySource(TestPack.source());
            }
        });
        if (FMLEnvironment.dist == Dist.CLIENT && Boolean.getBoolean("astranavis.smoke")) {
            ClientSmoke smoke = new ClientSmoke();
            TickEvent.ClientTickEvent.Post.BUS.addListener(event -> smoke.tick(Minecraft.getInstance()));
        }
    }
}
