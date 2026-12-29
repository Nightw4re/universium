package com.universium.astraporta.connection;

import com.universium.astraporta.api.PortalControl;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.GateRegistry;
import com.universium.astraporta.gate.Upgrade;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;

/** The data interface of one block; the gate is looked up on every call, so a stale port does nothing. */
public final class GateDataPort implements PortalControl {
    private final MinecraftServer server;
    private final Supplier<@Nullable GateRecord> gate;

    public GateDataPort(MinecraftServer server, Supplier<@Nullable GateRecord> gate) {
        this.server = server;
        this.gate = gate;
    }

    private Connections connections() {
        return GateRegistry.get(server).connections(server);
    }

    private @Nullable GateRecord controllable() {
        GateRecord found = gate.get();
        return found != null && found.count(Upgrade.AUTOMATION) > 0 ? found : null;
    }

    @Override
    public CompoundTag status() {
        CompoundTag tag = new CompoundTag();
        GateRecord found = gate.get();
        if (found == null) {
            return tag;
        }
        Session session = connections().session(found.id);
        boolean outgoing = session != null && session.origin.equals(found.id);
        tag.putString("address", found.address);
        tag.putString("state", session == null ? "IDLE" : outgoing ? session.state().name() : "INCOMING");
        if (outgoing) {
            tag.putString("destination", session.address);
        }
        tag.putLong("energy", found.energy.amount());
        tag.putLong("capacity", found.energy.capacity());
        tag.putLong("shield", found.shield.amount());
        return tag;
    }

    @Override
    public boolean dial(String address) {
        GateRecord found = controllable();
        return found != null && connections().dial(found, address, null) == Connections.Result.OK;
    }

    @Override
    public boolean close() {
        GateRecord found = controllable();
        Session session = found == null ? null : connections().session(found.id);
        return session != null && session.origin.equals(found.id)
                && connections().close(found) == Connections.Result.OK;
    }
}
