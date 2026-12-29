package com.universium.astraporta.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A security key of one gate. Used with a tablet in the other hand, the tablet learns the key. */
public class AccessCardItem extends Item {
    public AccessCardItem(Properties properties) {
        super(properties);
    }

    public static void fill(ItemStack card, String address, String secret) {
        CompoundTag data = new CompoundTag();
        data.putString("address", address);
        data.putString("secret", secret);
        ItemData.write(card, data);
        ItemData.lore(card, Component.translatable("astraporta.item.address", address));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack card = player.getItemInHand(hand);
        ItemStack other = player.getItemInHand(
                hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        CompoundTag key = ItemData.read(card);
        if (!(other.getItem() instanceof TabletItem) || key.getString("secret").isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            CompoundTag data = ItemData.read(other);
            CompoundTag keys = data.getCompoundOrEmpty("keys");
            keys.putString(key.getStringOr("address", ""), key.getStringOr("secret", ""));
            data.put("keys", keys);
            ItemData.write(other, data);
            player.sendOverlayMessage(Component.translatable("astraporta.card.imported"));
        }
        return InteractionResult.SUCCESS;
    }
}
