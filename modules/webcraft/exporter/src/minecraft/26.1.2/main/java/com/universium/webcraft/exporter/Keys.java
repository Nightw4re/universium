package com.universium.webcraft.exporter;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

/** Keyboard codes of GLFW, the input library of this Minecraft version. */
final class Keys {
    static final int UNKNOWN = GLFW.GLFW_KEY_UNKNOWN;
    static final int FIRST = GLFW.GLFW_KEY_SPACE;
    static final int LAST = GLFW.GLFW_KEY_LAST;

    private Keys() {}

    static boolean isKeyboard(InputConstants.Key key) {
        return key.getType() == InputConstants.Type.KEYSYM;
    }

    static InputConstants.Key key(int code) {
        return InputConstants.Type.KEYSYM.getOrCreate(code);
    }

    /** The left modifier both sides of a modifier stand for, or {@link #UNKNOWN} for other keys. */
    static int modifierGroup(int key) {
        return switch (key) {
            case GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT -> GLFW.GLFW_KEY_LEFT_SHIFT;
            case GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL -> GLFW.GLFW_KEY_LEFT_CONTROL;
            case GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT -> GLFW.GLFW_KEY_LEFT_ALT;
            case GLFW.GLFW_KEY_LEFT_SUPER, GLFW.GLFW_KEY_RIGHT_SUPER -> GLFW.GLFW_KEY_LEFT_SUPER;
            default -> UNKNOWN;
        };
    }
}
