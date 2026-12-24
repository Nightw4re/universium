package com.universium.astraporta.fabric;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Content;
import com.universium.astraporta.api.PortalControl;
import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.block.InterfaceBlock;
import com.universium.astraporta.connection.GateDataPort;
import com.universium.astraporta.gate.EnergyIntake;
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

    /** Energy only goes in, and an aborted transaction leaves nothing behind. */
    private record Port(MinecraftServer server, Supplier<@Nullable GateRecord> find) implements EnergyStorage {
        private @Nullable EnergyIntake intake() {
            return EnergyIntake.find(server, find);
        }

        @Override
        public long insert(long amount, TransactionContext transaction) {
            EnergyIntake intake = intake();
            if (intake == null || amount <= 0) {
                return 0;
            }
            JOURNALS.computeIfAbsent(intake, Journal::new).updateSnapshots(transaction);
            return intake.insert(amount);
        }

        @Override
        public boolean supportsExtraction() {
            return false;
        }

        @Override
        public long extract(long amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public long getAmount() {
            EnergyIntake intake = intake();
            return intake == null ? 0 : intake.amount();
        }

        @Override
        public long getCapacity() {
            EnergyIntake intake = intake();
            return intake == null ? 0 : intake.capacity();
        }
    }

    private static final class Journal extends SnapshotParticipant<EnergyIntake.State> {
        private final java.lang.ref.WeakReference<EnergyIntake> intake;

        private Journal(EnergyIntake intake) {
            this.intake = new java.lang.ref.WeakReference<>(intake);
        }

        @Override
        protected EnergyIntake.State createSnapshot() {
            return intake.get().state();
        }

        @Override
        protected void readSnapshot(EnergyIntake.State state) {
            intake.get().restore(state);
        }

        @Override
        protected void onFinalCommit() {
            intake.get().commit();
        }
    }

    /** One journal per gate, so that the Core and its interfaces take part in a transaction once. */
    private static final Map<EnergyIntake, Journal> JOURNALS = new WeakHashMap<>();

    private FabricPorts() {
    }

    static void register() {
        EnergyStorage.SIDED.registerForBlockEntity((CoreEntity core, net.minecraft.core.Direction side) ->
                core.getLevel() instanceof ServerLevel level ? new Port(level.getServer(), core::bound) : null,
                Content.coreEntity.get());
        EnergyStorage.SIDED.registerForBlocks((level, pos, state, entity, side) ->
                        level instanceof ServerLevel server
                                ? new Port(server.getServer(), () -> InterfaceBlock.gate(server, pos)) : null,
                Content.gateInterface.get());
        PORTAL_CONTROL.registerForBlocks((level, pos, state, entity, context) ->
                        level instanceof ServerLevel server
                                ? new GateDataPort(server.getServer(), () -> InterfaceBlock.gate(server, pos)) : null,
                Content.gateInterface.get());
    }
}
