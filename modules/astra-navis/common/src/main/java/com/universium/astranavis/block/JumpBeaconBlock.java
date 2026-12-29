package com.universium.astranavis.block;

import com.universium.astranavis.ship.ShipCompass;
import com.universium.astranavis.ship.Shipyard;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Marks a safe landing for the ships of whoever placed it: one that travels to its dimension arrives above it, and
 * the compass of a ship used on it calls the ship there.
 */
public class JumpBeaconBlock extends Block {
    public JumpBeaconBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (level instanceof ServerLevel server && placer instanceof ServerPlayer player) {
            Shipyard.of(server.getServer()).mark(server, pos, player.getUUID());
            player.sendOverlayMessage(Component.translatable("astranavis.beacon.marked"));
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        int ship = ShipCompass.ship(stack);
        if (ship <= 0) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer one) {
            one.sendOverlayMessage(Shipyard.of(server.getServer()).call(ship, one, server, pos));
        }
        return InteractionResult.SUCCESS;
    }
}
