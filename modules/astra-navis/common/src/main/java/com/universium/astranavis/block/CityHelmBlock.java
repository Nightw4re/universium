package com.universium.astranavis.block;

import com.universium.astrafabrica.api.PlayerProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The helm of a city. It puts a ship together as a helm does, but only for who the property rules of Astra Fabrica
 * let use it; without such a rule everybody may.
 */
public class CityHelmBlock extends HelmBlock {
    public CityHelmBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (player instanceof ServerPlayer one && !PlayerProperties.mayUse(one, new ItemStack(this))) {
            one.sendOverlayMessage(Component.translatable("astranavis.ship.city_helm_refused"));
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }
}
