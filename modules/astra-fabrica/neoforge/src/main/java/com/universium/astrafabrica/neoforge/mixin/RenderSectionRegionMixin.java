package com.universium.astrafabrica.neoforge.mixin;

import com.universium.astrafabrica.camo.Camouflage;
import com.universium.astrafabrica.client.Disguises;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chunks are built from what this region says: there a disguised block is the block whose look it borrows. */
@Mixin(RenderSectionRegion.class)
abstract class RenderSectionRegionMixin {
    @Inject(method = "getBlockState", at = @At("RETURN"), cancellable = true)
    private void astrafabrica$disguise(BlockPos pos, CallbackInfoReturnable<BlockState> result) {
        BlockState real = result.getReturnValue();
        BlockState drawn = Camouflage.drawn(pos, real);
        if (drawn != real) {
            Disguises.built++;
            result.setReturnValue(drawn);
        }
    }
}
