package com.universium.astraporta.neoforge;

import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.GateRegistry;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * What a cable holds. Cables keep a handler for long, while the gate behind a block can appear or change, so every call
 * looks it up anew.
 */
record GatePort(MinecraftServer server, Supplier<@Nullable GateRecord> find) implements EnergyHandler {
    private @Nullable GateEnergy energy() {
        GateRecord gate = find.get();
        return gate == null || GateRegistry.get(server).byId(gate.id) != gate ? null : GateEnergy.of(gate, server);
    }

    @Override
    public long getAmountAsLong() {
        GateEnergy energy = energy();
        return energy == null ? 0 : energy.getAmountAsLong();
    }

    @Override
    public long getCapacityAsLong() {
        GateEnergy energy = energy();
        return energy == null ? 0 : energy.getCapacityAsLong();
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        GateEnergy energy = energy();
        return energy == null ? 0 : energy.insert(amount, transaction);
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        return 0;
    }
}
