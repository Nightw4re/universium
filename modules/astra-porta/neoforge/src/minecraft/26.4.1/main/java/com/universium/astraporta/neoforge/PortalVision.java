package com.universium.astraporta.neoforge;

import com.universium.astraporta.core.geometry.GateShape;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.portals.ImmersivePortalsVision;
import com.universium.astraporta.portals.Views;
import net.minecraft.server.MinecraftServer;

/** The view through a gate, drawn by Immersive Portals. */
final class PortalVision {
    static final String LIBRARY = Views.LIBRARY;

    private PortalVision() {
    }

    static boolean open(MinecraftServer server, GateRecord from, GateShape fromShape, GateRecord to,
                        GateShape toShape) {
        return ImmersivePortalsVision.open(server, from, fromShape, to, toShape);
    }

    static void close(MinecraftServer server, GateRecord from, GateShape fromShape) {
        Views.close(server, from);
    }
}
