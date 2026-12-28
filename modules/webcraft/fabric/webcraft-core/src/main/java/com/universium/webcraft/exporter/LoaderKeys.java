package com.universium.webcraft.exporter;

import com.mojang.blaze3d.platform.InputConstants;
import com.universium.webcraft.loader.mixin.KeyMappingAccessor;
import net.minecraft.client.KeyMapping;

/** Fabric has no key conflict contexts or modifiers. */
final class LoaderKeys {
    private LoaderKeys() {}

    static InputConstants.Key bound(KeyMapping mapping) {
        return ((KeyMappingAccessor) mapping).webcraft$key();
    }

    static boolean usableNow(KeyMapping mapping) {
        return true;
    }
}
