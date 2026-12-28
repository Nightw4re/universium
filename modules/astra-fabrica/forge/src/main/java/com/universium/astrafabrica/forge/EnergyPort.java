package com.universium.astrafabrica.forge;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.block.EnergyStore;
import net.minecraft.core.Direction;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import org.jspecify.annotations.Nullable;

/** What a cable holds: energy goes into a user and out of a generator. Forge can ask without doing it. */
record EnergyPort(EnergyStore port) implements IEnergyStorage {
    static void register() {
        AttachCapabilitiesEvent.BlockEntities.BUS.addListener(EnergyPort::attach);
    }

    private static void attach(AttachCapabilitiesEvent.BlockEntities event) {
        if (!(event.getObject() instanceof EnergyStore port)) {
            return;
        }
        LazyOptional<IEnergyStorage> power = LazyOptional.of(() -> new EnergyPort(port));
        event.addCapability(Content.id("energy"), new ICapabilityProvider() {
            @Override
            public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
                return capability == ForgeCapabilities.ENERGY ? power.cast() : LazyOptional.empty();
            }
        });
        event.addListener(power::invalidate);
    }

    @Override
    public int receiveEnergy(int amount, boolean simulate) {
        if (port.isSource()) {
            return 0;
        }
        if (simulate) {
            return (int) Math.clamp(amount, 0, port.capacity() - port.stored());
        }
        return (int) port.insert(amount);
    }

    @Override
    public int extractEnergy(int amount, boolean simulate) {
        if (!port.isSource()) {
            return 0;
        }
        return (int) (simulate ? Math.clamp(amount, 0, port.stored()) : port.draw(amount));
    }

    @Override
    public int getEnergyStored() {
        return (int) port.stored();
    }

    @Override
    public int getMaxEnergyStored() {
        return (int) port.capacity();
    }

    @Override
    public boolean canExtract() {
        return port.isSource();
    }

    @Override
    public boolean canReceive() {
        return !port.isSource();
    }
}
