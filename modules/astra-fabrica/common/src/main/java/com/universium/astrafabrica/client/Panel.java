package com.universium.astrafabrica.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** The grey sheet of the game's own containers, and the dark text that is written on it. */
final class Panel {
    /** Room between the edge of the sheet and what lies on it. */
    static final int PAD = 7;

    private static final int EDGE = 0xFF000000;
    private static final int LIGHT = 0xFFFFFFFF;
    private static final int SHADE = 0xFF555555;
    private static final int BODY = 0xFFC6C6C6;
    private static final int INK = 0x404040;

    private Panel() {
    }

    static Component ink(Component text) {
        return text.copy().withStyle(style -> style.withColor(INK).withoutShadow());
    }

    /** A hollow sunk into the sheet, as a slot is. */
    static void well(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, LIGHT);
        graphics.fill(x, y, x + width - 1, y + height - 1, 0xFF373737);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xFF8B8B8B);
    }

    static void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        int right = x + width;
        int bottom = y + height;
        // The outline, with its corners cut.
        graphics.fill(x + 2, y, right - 2, bottom, EDGE);
        graphics.fill(x, y + 2, right, bottom - 2, EDGE);
        graphics.fill(x + 1, y + 1, right - 1, bottom - 1, EDGE);
        // Light falls from the top left.
        graphics.fill(x + 1, y + 2, right - 2, bottom - 2, LIGHT);
        graphics.fill(x + 2, y + 1, right - 2, y + 2, LIGHT);
        graphics.fill(x + 3, y + 3, right - 1, bottom - 2, SHADE);
        graphics.fill(x + 3, bottom - 2, right - 2, bottom - 1, SHADE);
        graphics.fill(x + 3, y + 3, right - 3, bottom - 3, BODY);
    }
}
