package com.universium.astrafabrica.forge;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.block.EnergyInterfaceBlockEntity;
import net.minecraft.core.Direction;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import org.jspecify.annotations.Nullable;

/** What a cable holds: energy only goes in. Forge can ask what would happen without doing it. */
record EnergyPort(EnergyInterfaceBlockEntity port) implements IEnergyStorage {
    static void register() {
        AttachCapabilitiesEvent.BlockEntities.BUS.addListener(EnergyPort::attach);
    }

    private static void attach(AttachCapabilitiesEvent.BlockEntities event) {
        if (!(event.getObject() instanceof EnergyInterfaceBlockEntity port)) {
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
        if (simulate) {
            return (int) Math.clamp(amount, 0, EnergyInterfaceBlockEntity.CAPACITY - port.stored());
        }
        return (int) port.insert(amount);
    }

    @Override
    public int extractEnergy(int amount, boolean simulate) {
        return 0;
    }

    @Override
    public int getEnergyStored() {
        return (int) port.stored();
    }

    @Override
    public int getMaxEnergyStored() {
        return (int) EnergyInterfaceBlockEntity.CAPACITY;
    }

    @Override
    public boolean canExtract() {
        return false;
    }

    @Override
    public boolean canReceive() {
        return true;
    }
}
