package com.universium.astraporta.api;

import com.universium.astraporta.core.address.Addresses;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.GateRegistry;
import com.universium.astraporta.world.ReservedGates;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;

import java.util.Optional;

/**
 * The addresses of the destinations data packs define, for other mods: a destination is named by its lasting key, the
 * id of its file under {@code astraporta/reserved_gates}. How an address looks is Astra Porta's own affair; ask for
 * it here and pass it on as it is. Call from the server thread.
 */
public final class GateAddresses {
    private GateAddresses() {
    }

    /**
     * The address of a destination, reserved now if it has none yet. Asking again, also after a restart, gives the same
     * answer. Empty when no data defines the key; never the address of some other gate.
     */
    public static Optional<String> address(MinecraftServer server, Identifier key) {
        if (ReservedGates.definition(key.toString()) == null) {
            return Optional.empty();
        }
        GateRegistry registry = GateRegistry.get(server);
        ReservedGates.register(server, registry);
        return registry.all().stream().filter(gate -> gate.definition.equals(key.toString()))
                .map(gate -> gate.address).findFirst();
    }

    /** Whether an address, typed in any of the ways a gate accepts, still leads to the destination. */
    public static boolean verify(MinecraftServer server, Identifier key, String address) {
        return Addresses.parse(address).flatMap(typed -> address(server, key).filter(typed::equals)).isPresent();
    }
}
