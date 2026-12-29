package com.universium.astraporta.fabric;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Content;
import com.universium.astraporta.api.PortalControl;
import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.block.InterfaceBlock;
import com.universium.astraporta.connection.GateDataPort;
import com.universium.astraporta.block.BatteryEntity;
import com.universium.astraporta.gate.EnergyIntake;
import com.universium.astraporta.gate.PowerPort;
import com.universium.astraporta.gate.GateRecord;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.lookup.v1.block.BlockApiLookup;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;
import team.reborn.energy.api.EnergyStorage;

/** What cables and other mods can ask the blocks of a gate for. */
public final class FabricPorts {
    public static final BlockApiLookup<PortalControl, Void> PORTAL_CONTROL = BlockApiLookup.get(
            Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "portal_control"), PortalControl.class, Void.class);

    /** A gate only takes energy, a battery also gives it; an aborted transaction leaves nothing behind. */
    private record Port(Supplier<@Nullable PowerPort> find) implements EnergyStorage {
        private @Nullable PowerPort intake() {
            return find.get();
        }

        @Override
        public long insert(long amount, TransactionContext transaction) {
            PowerPort intake = intake();
            if (intake == null || amount <= 0) {
                return 0;
            }
            JOURNALS.computeIfAbsent(intake, Journal::new).updateSnapshots(transaction);
            return intake.insert(amount);
        }

        @Override
        public boolean supportsExtraction() {
            PowerPort intake = intake();
            return intake != null && intake.gives();
        }

        @Override
        public long extract(long amount, TransactionContext transaction) {
            PowerPort intake = intake();
            if (intake == null || amount <= 0 || !intake.gives()) {
                return 0;
            }
            JOURNALS.computeIfAbsent(intake, Journal::new).updateSnapshots(transaction);
            return intake.extract(amount);
        }

        @Override
        public long getAmount() {
            PowerPort intake = intake();
            return intake == null ? 0 : intake.amount();
        }

        @Override
        public long getCapacity() {
            PowerPort intake = intake();
            return intake == null ? 0 : intake.capacity();
        }
    }

    private static final class Journal extends SnapshotParticipant<PowerPort.State> {
        private final java.lang.ref.WeakReference<PowerPort> intake;

        private Journal(PowerPort intake) {
            this.intake = new java.lang.ref.WeakReference<>(intake);
        }

        @Override
        protected PowerPort.State createSnapshot() {
            return intake.get().state();
        }

        @Override
        protected void readSnapshot(PowerPort.State state) {
            intake.get().restore(state);
        }

        @Override
        protected void onFinalCommit() {
            intake.get().commit();
        }
    }

    /** One journal per gate, so that the Core and its interfaces take part in a transaction once. */
    private static final Map<PowerPort, Journal> JOURNALS = new WeakHashMap<>();

    private FabricPorts() {
    }

    static void register() {
        EnergyStorage.SIDED.registerForBlockEntity((CoreEntity core, net.minecraft.core.Direction side) ->
                core.getLevel() instanceof ServerLevel level ? new Port(() -> EnergyIntake.find(level.getServer(), core::bound)) : null,
                Content.coreEntity.get());
        EnergyStorage.SIDED.registerForBlockEntity((BatteryEntity battery, net.minecraft.core.Direction side) ->
                new Port(() -> battery), Content.batteryEntity.get());
        EnergyStorage.SIDED.registerForBlocks((level, pos, state, entity, side) ->
                        level instanceof ServerLevel server
                                ? new Port(() -> EnergyIntake.find(server.getServer(), () -> InterfaceBlock.gate(server, pos))) : null,
                Content.gateInterface.get());
        PORTAL_CONTROL.registerForBlocks((level, pos, state, entity, context) ->
                        level instanceof ServerLevel server
                                ? new GateDataPort(server.getServer(), () -> InterfaceBlock.gate(server, pos)) : null,
                Content.gateInterface.get());
    }
}
