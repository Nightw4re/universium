package com.universium.astraporta.neoforge;

import com.universium.astraporta.client.ClientGates;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Keeps views from outliving their connection and lets a player turn them off. It knows the portal entities of a view
 * by the mark in their id, so it needs nothing of the mod that draws them.
 */
final class ViewFilter {
    /** The upper half of the id of every portal that is one of our views. */
    static final long MARK = 0x4153_5452_4150_4F52L;

    private ViewFilter() {
    }

    static void join(EntityJoinLevelEvent event) {
        if (!BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType()).getNamespace().matches("ipreforged|immersive_portals")) {
            return;
        }
        boolean ours = event.getEntity().getUUID().getMostSignificantBits() == MARK;
        // No connection survives being saved, so a view that comes from disk is left over.
        boolean leftover = !event.getLevel().isClientSide() && event.loadedFromDisk();
        boolean unwanted = event.getLevel().isClientSide() && !ClientGates.portalView;
        if (ours && (leftover || unwanted)) {
            event.setCanceled(true);
        }
    }
}
