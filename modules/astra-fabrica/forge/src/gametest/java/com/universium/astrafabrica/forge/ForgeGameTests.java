package com.universium.astrafabrica.forge;

import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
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
        AstraFabricaGameTests.pipe = new AstraFabricaGameTests.Pipe() {
            @Override
            public int put(ServerLevel level, BlockPos pos, Direction side, ItemStack stack, boolean commit) {
                var handler = level.getBlockEntity(pos).getCapability(ForgeCapabilities.ITEM_HANDLER, side)
                        .orElseThrow(IllegalStateException::new);
                return stack.getCount()
                        - ItemHandlerHelper.insertItemStacked(handler, stack.copy(), !commit).getCount();
            }

            @Override
            public int take(ServerLevel level, BlockPos pos, Direction side, Item item, int most) {
                var handler = level.getBlockEntity(pos).getCapability(ForgeCapabilities.ITEM_HANDLER, side)
                        .orElseThrow(IllegalStateException::new);
                int moved = 0;
                for (int i = 0; i < handler.getSlots() && moved < most; i++) {
                    if (handler.getStackInSlot(i).is(item)) {
                        moved += handler.extractItem(i, most - moved, false).getCount();
                    }
                }
                return moved;
            }

            @Override
            public long units() {
                return 1;
            }

            @Override
            public long fill(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long units, boolean commit) {
                return level.getBlockEntity(pos).getCapability(ForgeCapabilities.FLUID_HANDLER, side)
                        .orElseThrow(IllegalStateException::new).fill(new FluidStack(fluid, (int) units),
                                commit ? IFluidHandler.FluidAction.EXECUTE : IFluidHandler.FluidAction.SIMULATE);
            }

            @Override
            public long drain(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long units) {
                return level.getBlockEntity(pos).getCapability(ForgeCapabilities.FLUID_HANDLER, side)
                        .orElseThrow(IllegalStateException::new).drain(new FluidStack(fluid, (int) units),
                                IFluidHandler.FluidAction.EXECUTE).getAmount();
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
