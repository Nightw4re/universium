package com.universium.astraporta.neoforge.client;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;

/** A press of the enter key, whose event differs between versions. */
final class SmokeInput {
    private SmokeInput() {
    }

    static void press(Button button) {
        button.onPress(new KeyEvent(257, 0, 0, false));
    }
}
