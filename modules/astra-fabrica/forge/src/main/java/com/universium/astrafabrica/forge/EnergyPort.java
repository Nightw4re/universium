package com.universium.astrafabrica.forge;

import java.util.EnumMap;
import java.util.Map;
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
record EnergyPort(EnergyStore port, @Nullable Direction side) implements IEnergyStorage {
    static void register() {
        AttachCapabilitiesEvent.BlockEntities.BUS.addListener(EnergyPort::attach);
    }

    private static void attach(AttachCapabilitiesEvent.BlockEntities event) {
        if (!(event.getObject() instanceof EnergyStore port)) {
            return;
        }
        Map<Direction, LazyOptional<IEnergyStorage>> faces = new EnumMap<>(Direction.class);
        for (Direction face : Direction.values()) {
            faces.put(face, LazyOptional.of(() -> new EnergyPort(port, face)));
        }
        LazyOptional<IEnergyStorage> power = LazyOptional.of(() -> new EnergyPort(port, null));
        event.addCapability(Content.id("energy"), new ICapabilityProvider() {
            @Override
            public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
                return capability == ForgeCapabilities.ENERGY
                        ? (side == null ? power : faces.get(side)).cast() : LazyOptional.empty();
            }
        });
        event.addListener(power::invalidate);
        faces.values().forEach(one -> event.addListener(one::invalidate));
    }

    @Override
    public int receiveEnergy(int amount, boolean simulate) {
        if (!port.accepts(side)) {
            return 0;
        }
        if (simulate) {
            return (int) Math.clamp(amount, 0, port.capacity() - port.stored());
        }
        return (int) port.insert(amount);
    }

    @Override
    public int extractEnergy(int amount, boolean simulate) {
        if (!port.gives(side)) {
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
        return port.gives(side);
    }

    @Override
    public boolean canReceive() {
        return port.accepts(side);
    }
}
