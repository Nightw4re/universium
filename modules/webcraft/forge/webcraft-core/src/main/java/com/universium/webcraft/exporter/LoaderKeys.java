package com.universium.webcraft.exporter;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

/** What a mod loader adds to key mappings. */
final class LoaderKeys {
    private LoaderKeys() {}

    static InputConstants.Key bound(KeyMapping mapping) {
        return mapping.getKey();
    }

    static boolean usableNow(KeyMapping mapping) {
        return mapping.getKeyConflictContext().isActive()
                && mapping.getKeyModifier().isActive(mapping.getKeyConflictContext());
    }
}
