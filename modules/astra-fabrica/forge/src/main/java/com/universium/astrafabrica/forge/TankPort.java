package com.universium.astrafabrica.forge;

import java.util.EnumMap;
import java.util.Map;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.fluid.FluidStore;
import com.universium.astrafabrica.fluid.Tanks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.jspecify.annotations.Nullable;

/** The tanks of a block as pipes and other mods see them. */
record TankPort(FluidStore store, @Nullable Direction face) implements IFluidHandler {
    static void register() {
        AttachCapabilitiesEvent.BlockEntities.BUS.addListener(TankPort::attach);
    }

    private static void attach(AttachCapabilitiesEvent.BlockEntities event) {
        if (!(event.getObject() instanceof FluidStore store)) {
            return;
        }
        Map<Direction, LazyOptional<IFluidHandler>> faces = new EnumMap<>(Direction.class);
        for (Direction side : Direction.values()) {
            faces.put(side, LazyOptional.of(() -> new TankPort(store, side)));
        }
        LazyOptional<IFluidHandler> handler = LazyOptional.of(() -> new TankPort(store, null));
        event.addCapability(Content.id("fluid"), new ICapabilityProvider() {
            @Override
            public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
                return capability == ForgeCapabilities.FLUID_HANDLER
                        ? (side == null ? handler : faces.get(side)).cast() : LazyOptional.empty();
            }
        });
        event.addListener(handler::invalidate);
        faces.values().forEach(one -> event.addListener(one::invalidate));
    }

    private boolean lets(boolean in) {
        return face == null || store.lets(face, in);
    }

    /** Forge fills without naming a tank: the first that wants the fluid and has room takes it, and no other. */
    private int in(Fluid fluid, int amount, boolean simulate) {
        for (int i = 0; i < store.tanks().size(); i++) {
            if (store.tanks().takesIn(i, fluid) && store.wants(i, fluid)) {
                int moved = store.tanks().insert(i, fluid, amount, simulate);
                if (moved > 0) {
                    return moved;
                }
            }
        }
        return 0;
    }

    @Override
    public int getTanks() {
        return store.tanks().size();
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        Tanks.Held held = store.tanks().held(tank);
        return held.isEmpty() ? FluidStack.EMPTY : new FluidStack(held.fluid(), held.amount());
    }

    @Override
    public int getTankCapacity(int tank) {
        return store.tanks().capacity();
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return plain(stack) && store.tanks().takesIn(tank, stack.getFluid());
    }

    private static boolean plain(FluidStack stack) {
        return !stack.isEmpty() && !stack.hasTag();
    }

    @Override
    public int fill(FluidStack stack, FluidAction action) {
        return lets(true) && plain(stack) ? in(stack.getFluid(), stack.getAmount(), action.simulate()) : 0;
    }

    @Override
    public FluidStack drain(FluidStack stack, FluidAction action) {
        return lets(false) && plain(stack) ? out(stack.getFluid(), stack.getAmount(), action) : FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int most, FluidAction action) {
        Tanks tanks = store.tanks();
        for (int i = 0; lets(false) && i < tanks.size(); i++) {
            if (tanks.givesOut(i) && !tanks.held(i).isEmpty()) {
                return out(tanks.held(i).fluid(), most, action);
            }
        }
        return FluidStack.EMPTY;
    }

    private FluidStack out(Fluid fluid, int most, FluidAction action) {
        Tanks tanks = store.tanks();
        for (int i = 0; i < tanks.size(); i++) {
            int moved = tanks.extract(i, fluid, most, action.simulate());
            if (moved > 0) {
                return new FluidStack(fluid, moved);
            }
        }
        return FluidStack.EMPTY;
    }
}
