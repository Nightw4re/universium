package com.universium.astraporta.neoforge;

import com.universium.astraporta.core.geometry.GateShape;
import com.universium.astraporta.gate.GateRecord;
import net.minecraft.server.MinecraftServer;

/** No mod that can draw a view through a gate exists for this version, so there is none. */
final class PortalVision {
    private PortalVision() {
    }

    static boolean open(MinecraftServer server, GateRecord from, GateShape fromShape, GateRecord to,
                        GateShape toShape) {
        return false;
    }

    static void close(MinecraftServer server, GateRecord from, GateShape fromShape) {
    }
}
