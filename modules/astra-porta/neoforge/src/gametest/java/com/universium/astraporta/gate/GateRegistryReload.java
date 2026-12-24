package com.universium.astraporta.gate;

/** What a restart does to the registry: written out and read back. */
public final class GateRegistryReload {
    private GateRegistryReload() {
    }

    public static GateRegistry reload(GateRegistry registry) {
        return GateRegistry.load(registry.save());
    }
}
