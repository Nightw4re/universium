package com.universium.astraporta.neoforge;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.api.PortalControl;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.capabilities.BlockCapability;

/** What other mods can ask the blocks of a gate for. */
public final class AstraPortaCapabilities {
    public static final BlockCapability<PortalControl, Void> PORTAL_CONTROL = BlockCapability.createVoid(
            Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "portal_control"), PortalControl.class);

    private AstraPortaCapabilities() {
    }
}
