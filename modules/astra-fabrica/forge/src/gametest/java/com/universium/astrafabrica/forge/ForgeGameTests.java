package com.universium.astrafabrica.forge;

import com.universium.astrafabrica.AstraFabrica;
import com.universium.astrafabrica.gametest.AstraFabricaGameTests;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;

/** Runs the shared game tests on Forge. */
@Mod("astrafabrica_gametest")
public final class ForgeGameTests {
    public ForgeGameTests(FMLJavaModLoadingContext context) {
        AstraFabricaGameTests.aliases = false;
        AstraFabricaGameTests.cable = new AstraFabricaGameTests.Cable() {
            private IEnergyStorage at(ServerLevel level, BlockPos pos, Direction side) {
                return level.getBlockEntity(pos).getCapability(ForgeCapabilities.ENERGY, side).orElseThrow(
                        () -> new IllegalStateException("No energy on " + side));
            }

            @Override
            public long push(ServerLevel level, BlockPos pos, Direction side, int amount, boolean commit) {
                return at(level, pos, side).receiveEnergy(amount, !commit);
            }

            @Override
            public long pull(ServerLevel level, BlockPos pos, Direction side, int amount) {
                return at(level, pos, side).extractEnergy(amount, false);
            }
        };
        // What a claim mod would do. Cancelled is what the listener says.
        BlockEvent.BreakEvent.BUS.addListener(event -> {
            AstraFabricaGameTests.ASKED.add(event.getPos().immutable());
            return AstraFabricaGameTests.PROTECTED.contains(event.getPos());
        });
        BlockEvent.EntityPlaceEvent.BUS.addListener(event -> {
            AstraFabricaGameTests.ASKED.add(event.getPos().immutable());
            return AstraFabricaGameTests.PROTECTED.contains(event.getPos());
        });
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
