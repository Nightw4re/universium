package com.universium.webcraft.exporter;

import com.mojang.blaze3d.platform.InputConstants;

/** Keyboard codes of SDL, the input library of this Minecraft version. */
final class Keys {
    static final int UNKNOWN = 0;
    static final int FIRST = 4;
    static final int LAST = 231;

    private Keys() {}

    static boolean isKeyboard(InputConstants.Key key) {
        return key.getType() == InputConstants.Type.KEYBOARD;
    }

    static InputConstants.Key key(int code) {
        return InputConstants.Type.KEYBOARD.getOrCreate(code);
    }

    /** The left modifier both sides of a modifier stand for, or {@link #UNKNOWN} for other keys. */
    static int modifierGroup(int key) {
        return switch (key) {
            case 225, 229 -> 225;
            case 224, 228 -> 224;
            case 226, 230 -> 226;
            case 227, 231 -> 227;
            default -> UNKNOWN;
        };
    }
}
