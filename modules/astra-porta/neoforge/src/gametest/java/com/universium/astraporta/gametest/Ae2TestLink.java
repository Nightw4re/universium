package com.universium.astraporta.gametest;

import appeng.api.features.GridLinkables;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;

/** What the Wireless Access Point does with an item put into it. Apart from the tests, which load without AE2. */
final class Ae2TestLink {
    private Ae2TestLink() {
    }

    static String describe(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos) {
        return level.getBlockEntity(pos) instanceof appeng.api.implementations.blockentities.IWirelessAccessPoint point
                ? "active " + point.isActive() + ", reach " + point.getRange() + ", ticking " + level.isPositionEntityTicking(pos)
                : "no access point: " + level.getBlockState(pos);
    }

    static void link(ItemStack stack, GlobalPos pos) {
        GridLinkables.get(stack.getItem()).link(stack, pos);
    }
}
