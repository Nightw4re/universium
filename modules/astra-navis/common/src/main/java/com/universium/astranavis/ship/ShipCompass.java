package com.universium.astranavis.ship;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.LodestoneTracker;

/**
 * An ordinary compass used on a ship remembers it: its needle then points at the ship, and holding it tells how far
 * that is. The compass is the game's own, so nothing new has to be crafted.
 */
public final class ShipCompass {
    private static final String KEY = "astranavis_ship";

    private ShipCompass() {
    }

    static void bind(ItemStack compass, int ship, ServerPlayer player) {
        CompoundTag data = new CompoundTag();
        data.putInt(KEY, ship);
        compass.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        compass.set(DataComponents.ITEM_NAME, Component.translatable("astranavis.compass"));
        compass.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.empty(), false));
        if (!player.getInventory().add(compass)) {
            player.level().addFreshEntity(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), compass));
        }
    }

    /** The ship a compass remembers, or 0. */
    public static int ship(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return stack.is(Items.COMPASS) && data != null ? data.copyTag().getIntOr(KEY, 0) : 0;
    }

    /** Turns the needle of the compass a player holds and says where its ship is. */
    static void tell(Shipyard yard, ServerPlayer player) {
        for (EquipmentSlot hand : new EquipmentSlot[] {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
            ItemStack stack = player.getItemBySlot(hand);
            int id = ship(stack);
            if (id == 0) {
                continue;
            }
            GlobalPos at = yard.whereabouts(id);
            // A needle moved for every step would keep the hand bobbing.
            GlobalPos shown = stack.getOrDefault(DataComponents.LODESTONE_TRACKER,
                    new LodestoneTracker(Optional.empty(), false)).target().orElse(null);
            if (at == null ? shown != null : shown == null || shown.dimension() != at.dimension()
                    || shown.pos().distSqr(at.pos()) > 16) {
                stack.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.ofNullable(at), false));
            }
            player.sendOverlayMessage(message(player, at));
            return;
        }
    }

    private static Component message(ServerPlayer player, GlobalPos at) {
        if (at == null) {
            return Component.translatable("astranavis.compass.gone");
        }
        if (at.dimension() != player.level().dimension()) {
            return Component.translatable("astranavis.compass.elsewhere", at.dimension().identifier().toString());
        }
        BlockPos to = at.pos();
        long away = Math.round(Math.hypot(to.getX() + 0.5 - player.getX(), to.getZ() + 0.5 - player.getZ()));
        return Component.translatable("astranavis.compass.at", away, to.getY() - player.getBlockY());
    }
}
