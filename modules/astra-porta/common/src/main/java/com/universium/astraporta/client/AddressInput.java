package com.universium.astraporta.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.universium.astraporta.core.address.AddressKeys;
import com.universium.astraporta.core.address.Addresses;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;

/**
 * The computer keyboard as the keypad of a dialing screen, whatever has the focus. The screen swallows the characters
 * that follow the keys, or each would be written twice.
 */
final class AddressInput {
    private AddressInput() {
    }

    /** Whether the key is dealt with; if not, the screen handles it as it would otherwise. */
    static boolean keyPressed(Screen screen, EditBox box, KeyEvent event, Runnable dial) {
        if (event.isPaste()) {
            // In place of what is there, so that a paste into a full box is not lost.
            Addresses.parse(Minecraft.getInstance().keyboardHandler.getClipboard()).ifPresent(box::setValue);
            screen.setFocused(box);
            return true;
        }
        if (event.hasControlDown() || event.hasAltDown()) {
            return false;
        }
        if (event.isConfirmation()) {
            dial.run();
            return true;
        }
        if (event.key() == InputConstants.KEY_BACKSPACE) {
            // The box takes it, once it has the focus.
            screen.setFocused(box);
            return false;
        }
        char written = AddressKeys.character(event.key(), event.shortcutKey());
        if (written == 0) {
            return false;
        }
        screen.setFocused(box);
        box.insertText(String.valueOf(written));
        return true;
    }
}
