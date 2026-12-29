package com.universium.astrafabrica.client;

import net.minecraft.network.chat.Component;

/** How a window tells the energy beside its block. */
final class Energy {
    private static final int PARTS = 10;

    private Energy() {
    }

    static Component line(boolean endless, long stored, long capacity) {
        if (endless) {
            return Component.translatable("astrafabrica.screen.energy.endless");
        }
        if (capacity == 0) {
            return Component.translatable("astrafabrica.screen.energy.none");
        }
        int full = (int) Math.min(PARTS, Math.ceilDiv(stored * PARTS, capacity));
        return Component.translatable("astrafabrica.screen.energy", "\u25a0".repeat(full)
                + "\u25a1".repeat(PARTS - full), stored, capacity);
    }
}
