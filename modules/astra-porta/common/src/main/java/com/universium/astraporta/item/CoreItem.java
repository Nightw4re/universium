package com.universium.astraporta.item;

import com.universium.astraporta.Content;
import com.universium.astraporta.gate.CoreRules;
import com.universium.astraporta.gate.GateRef;
import com.universium.astraporta.gate.GateRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;

/** The Core as an item: one gate, so it never stacks. */
public class CoreItem extends BlockItem {
    public CoreItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** To be called for every entity that joins a server level. */
    public static void protect(Entity entity) {
        if (!(entity instanceof ItemEntity item) || !(entity.level() instanceof ServerLevel level)
                || !(item.getItem().getItem() instanceof CoreItem)) {
            return;
        }
        GateRef ref = item.getItem().get(Content.gateRef.get());
        if (ref != null && CoreRules.itemEndures(GateRegistry.get(level.getServer()).byId(ref.id()))) {
            item.setPermanentlyInvulnerable(true);
            item.setUnlimitedLifetime();
        }
    }
}
