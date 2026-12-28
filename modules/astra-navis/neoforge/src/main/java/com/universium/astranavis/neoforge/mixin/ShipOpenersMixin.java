package com.universium.astranavis.neoforge.mixin;

import com.universium.astranavis.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A chest looks around for who has it open, and finds nobody beside one aboard: they stand by the ship. Closing the
 * window still counts them out.
 */
@Mixin(ContainerOpenersCounter.class)
public abstract class ShipOpenersMixin {
    @Inject(method = "recheckOpeners", at = @At("HEAD"), cancellable = true)
    private void astranavis$aboard(Level level, BlockPos pos, BlockState state, CallbackInfo info) {
        if (level.dimension() == Content.SHIPYARD) {
            info.cancel();
        }
    }
}
