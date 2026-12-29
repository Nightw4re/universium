package com.universium.astranavis.block;

import com.universium.astrafabrica.api.PlayerProperties;
import com.universium.astranavis.ship.Shipyard;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Using it puts the blocks around it together into a ship, with its front where the helm points. */
public class HelmBlock extends ModuleBlock {
    public HelmBlock(Properties properties) {
        super(properties, Aim.AHEAD);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        // The property rules of Astra Fabrica say who may use a helm; without such a rule everybody may.
        if (player instanceof ServerPlayer one && !PlayerProperties.mayUse(one, new ItemStack(this))) {
            one.sendOverlayMessage(Component.translatable("astranavis.ship.helm_refused"));
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer one) {
            Shipyard yard = Shipyard.of(server.getServer());
            Shipyard.Result result = yard.assemble(server, pos, one);
            player.sendOverlayMessage(result.message());
            if (result.done()) {
                yard.own(result.ship(), one.getUUID());
                yard.assemblyReport(result.ship()).forEach(one::sendSystemMessage);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
