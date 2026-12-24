package com.universium.astraporta.neoforge;

import appeng.api.features.GridLinkables;
import appeng.api.features.IGridLinkableHandler;
import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import com.universium.astraporta.item.ItemData;
import com.universium.astraporta.item.TabletItem;
import com.universium.astraporta.ui.GateControl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The Portal Tablet linked in an AE2 Wireless Access Point. While the player is within range of that access point, the
 * tablet also controls the gates near it. Loaded only when AE2 is installed.
 */
final class Ae2Link implements IGridLinkableHandler {
    private static final String KEY = "ae2";

    private Ae2Link() {
    }

    static void register(Item tablet) {
        GridLinkables.register(tablet, new Ae2Link());
        GateControl.relay(Ae2Link::relay);
    }

    @Override
    public boolean canLink(ItemStack stack) {
        return stack.getItem() instanceof TabletItem;
    }

    @Override
    public void link(ItemStack stack, GlobalPos pos) {
        CompoundTag link = new CompoundTag();
        link.putString("dimension", pos.dimension().identifier().toString());
        link.putLong("pos", pos.pos().asLong());
        CompoundTag data = ItemData.read(stack);
        data.put(KEY, link);
        ItemData.write(stack, data);
    }

    @Override
    public void unlink(ItemStack stack) {
        CompoundTag data = ItemData.read(stack);
        data.remove(KEY);
        ItemData.write(stack, data);
    }

    /** The linked access point, when it works and the player is within its range. It loads no chunk. */
    private static BlockPos relay(ServerPlayer player, ItemStack tablet) {
        CompoundTag link = ItemData.read(tablet).getCompoundOrEmpty(KEY);
        if (!link.getStringOr("dimension", "").equals(player.level().dimension().identifier().toString())) {
            return null;
        }
        BlockPos pos = BlockPos.of(link.getLongOr("pos", 0));
        if (!player.level().isLoaded(pos)
                || !(player.level().getBlockEntity(pos) instanceof IWirelessAccessPoint point) || !point.isActive()) {
            return null;
        }
        double range = point.getRange();
        return pos.distSqr(player.blockPosition()) <= range * range ? pos : null;
    }
}
