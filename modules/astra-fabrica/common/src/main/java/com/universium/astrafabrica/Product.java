package com.universium.astrafabrica;

import com.universium.astrafabrica.api.PlayerProperties;
import com.universium.astrafabrica.suit.SuitItem;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** The use of a thing that rules keep from who lacks a property. */
public final class Product {
    private Product() {
    }

    /** True when the player may not use the thing, which they are then told. A suit is never refused: it saves lives. */
    public static boolean refused(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() instanceof SuitItem || PlayerProperties.mayUse(player, stack)) {
            return false;
        }
        player.sendOverlayMessage(Component.translatable("astrafabrica.property.product"));
        return true;
    }

    /**
     * Keeps a refused thing from being used on a block, while the block itself still answers: a chest opens and a
     * machine lets its products be taken.
     */
    public static @Nullable InteractionResult onBlock(Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer server) || player.getItemInHand(hand).isEmpty()
                || player.getItemInHand(hand).getItem() instanceof SuitItem
                || PlayerProperties.mayUse(server, player.getItemInHand(hand))) {
            return null;
        }
        if (!player.isSecondaryUseActive()) {
            InteractionResult block = player.level().getBlockState(hit.getBlockPos())
                    .useWithoutItem(player.level(), player, hit);
            if (block.consumesAction()) {
                return block;
            }
        }
        refused(server, player.getItemInHand(hand));
        return InteractionResult.FAIL;
    }
}
