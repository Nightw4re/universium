package com.universium.astraporta.forge;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Content;
import com.universium.astraporta.api.PortalControl;
import com.universium.astraporta.block.CamoEntity;
import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.block.InterfaceBlock;
import com.universium.astraporta.block.BatteryEntity;
import com.universium.astraporta.gate.EnergyIntake;
import com.universium.astraporta.gate.PowerPort;
import com.universium.astraporta.connection.GateDataPort;
import com.universium.astraporta.gate.GateRecord;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

/** Energy and machine control of Core and interface blocks. */
public final class ForgePorts {
    public static final Capability<PortalControl> PORTAL_CONTROL = CapabilityManager.get(new CapabilityToken<>() {
    });

    static void register() {
        AttachCapabilitiesEvent.BlockEntities.BUS.addListener(ForgePorts::attach);
    }

    private static void attach(AttachCapabilitiesEvent.BlockEntities event) {
        BlockEntity entity = event.getObject();
        if (entity instanceof CoreEntity core) {
            add(event, "core", () -> core.getLevel() instanceof ServerLevel level
                    ? new Energy(() -> EnergyIntake.find(level.getServer(), core::bound)) : null, () -> null);
        } else if (entity instanceof BatteryEntity battery) {
            add(event, "battery", () -> new Energy(() -> battery), () -> null);
        } else if (entity instanceof CamoEntity camo
                && camo.getBlockState().getBlock() == Content.gateInterface.get()) {
            add(event, "interface", () -> camo.getLevel() instanceof ServerLevel level
                    ? new Energy(() -> EnergyIntake.find(level.getServer(), () -> InterfaceBlock.gate(level, camo.getBlockPos()))) : null,
                    () -> camo.getLevel() instanceof ServerLevel level
                            ? new GateDataPort(level.getServer(), () -> InterfaceBlock.gate(level, camo.getBlockPos()))
                            : null);
        }
    }

    /** The level of an entity is not known yet when capabilities are attached, so both ports are made on first use. */
    private static void add(AttachCapabilitiesEvent.BlockEntities event, String name, Supplier<IEnergyStorage> energy,
                            Supplier<PortalControl> control) {
        LazyOptional<IEnergyStorage> power = LazyOptional.of(energy::get);
        LazyOptional<PortalControl> machine = LazyOptional.of(control::get);
        event.addCapability(Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, name), new ICapabilityProvider() {
            @Override
            public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
                BlockEntity owner = event.getObject();
                if (!(owner.getLevel() instanceof ServerLevel)) {
                    return LazyOptional.empty();
                }
                if (capability == ForgeCapabilities.ENERGY) {
                    return power.cast();
                }
                return capability == PORTAL_CONTROL && owner instanceof CamoEntity ? machine.cast()
                        : LazyOptional.empty();
            }
        });
        event.addListener(power::invalidate);
        event.addListener(machine::invalidate);
    }

    /** Forge asks in {@code int} and can ask what would happen without doing it. */
    private record Energy(Supplier<@Nullable PowerPort> find) implements IEnergyStorage {
        private @Nullable PowerPort intake() {
            return find.get();
        }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            PowerPort intake = intake();
            if (intake == null || amount <= 0) {
                return 0;
            }
            PowerPort.State before = intake.state();
            int taken = (int) intake.insert(amount);
            if (simulate) {
                intake.restore(before);
            } else if (taken > 0) {
                intake.commit();
            }
            return taken;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            PowerPort intake = intake();
            if (intake == null || amount <= 0 || !intake.gives()) {
                return 0;
            }
            PowerPort.State before = intake.state();
            int given = (int) intake.extract(amount);
            if (simulate) {
                intake.restore(before);
            } else if (given > 0) {
                intake.commit();
            }
            return given;
        }

        @Override
        public int getEnergyStored() {
            PowerPort intake = intake();
            if (intake == null) {
                return 0;
            }
            // Beyond int a gate with room left still has to look unfilled, or cables stop feeding it.
            int most = intake.amount() < intake.capacity() ? Integer.MAX_VALUE - 1 : Integer.MAX_VALUE;
            return (int) Math.min(intake.amount(), most);
        }

        @Override
        public int getMaxEnergyStored() {
            PowerPort intake = intake();
            return intake == null ? 0 : (int) Math.min(intake.capacity(), Integer.MAX_VALUE);
        }

        @Override
        public boolean canExtract() {
            PowerPort intake = intake();
            return intake != null && intake.gives();
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}
