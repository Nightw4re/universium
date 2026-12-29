package com.universium.astraporta.client;

import com.universium.astraporta.ui.GateControl;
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
        var data = payload.data();
        int source = data.getIntOr("source", 0);
        // Only a request of the player opens a screen; a late answer to a closed one does not.
        boolean opening = data.getBooleanOr("opening", false) && gui.screen() == null;
        if (source == GateControl.Source.CORE.ordinal()) {
            // The game opens this one with its inventory.
            if (gui.screen() instanceof CoreScreen screen) {
                screen.update(data);
            }
        } else if (source == GateControl.Source.CONSOLE.ordinal()) {
            if (gui.screen() instanceof ConsoleScreen screen) {
                screen.update(data);
            } else if (opening) {
                gui.setScreen(new ConsoleScreen(data));
            }
        } else if (gui.screen() instanceof TabletScreen screen) {
            screen.update(data);
        } else if (opening) {
            gui.setScreen(new TabletScreen(data));
        }
    }
}
