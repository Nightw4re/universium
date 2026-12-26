package com.universium.astrafabrica.forge;

import com.universium.astrafabrica.AstraFabrica;
import com.universium.astrafabrica.gametest.AstraFabricaGameTests;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.packs.PackType;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;

/** Runs the shared game tests on Forge. */
@Mod("astrafabrica_gametest")
public final class ForgeGameTests {
    public ForgeGameTests(FMLJavaModLoadingContext context) {
        AstraFabricaGameTests.aliases = false;
        DeferredRegister<Consumer<GameTestHelper>> functions =
                DeferredRegister.create(Registries.TEST_FUNCTION, AstraFabrica.MOD_ID);
        AstraFabricaGameTests.bodies().forEach((name, body) -> functions.register(name, () -> body));
        functions.register(context.getModBusGroup());
        AddPackFindersEvent.BUS.addListener(event -> {
            if (event.getPackType() == PackType.SERVER_DATA) {
                event.addRepositorySource(TestPack.source());
            }
        });
    }
}
