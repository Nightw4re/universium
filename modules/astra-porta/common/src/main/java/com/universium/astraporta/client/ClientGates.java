package com.universium.astraporta.client;

import com.universium.astraporta.ui.GateViewPayload;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What the client of a loader shares with the others. */
public final class ClientGates {
    /** How the loader sends to the server; set when the client starts. */
    public static Consumer<CustomPacketPayload> toServer;
    /** What this player wants to see; set from the client's own configuration, true everywhere else. */
    public static volatile boolean portalView = true;

    private ClientGates() {
    }

    /** The server sent the state of a gate. */
    public static void show(GateViewPayload payload) {
        var gui = Minecraft.getInstance().gui;
        if (gui.screen() instanceof GateScreen screen) {
            screen.update(payload.data());
        } else if (payload.data().getBooleanOr("opening", false) && gui.screen() == null) {
            // Only a request of the player opens it; a late answer to a closed screen does not.
            gui.setScreen(new GateScreen(payload.data()));
        }
    }
}
