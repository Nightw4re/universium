package com.universium.astrafabrica.neoforge.mixin;

import com.universium.astrafabrica.camo.Camouflage;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * A borrowed look keeps no data, so a chunk being built would leave out the block entity of the disguised block, and
 * with it what that draws. While there are disguises, every place is asked for one.
 */
@Mixin(SectionCompiler.class)
abstract class SectionCompilerMixin {
    @Redirect(method = "compile*", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;hasBlockEntity()Z"))
    private boolean astrafabrica$kept(BlockState state) {
        return state.hasBlockEntity() || !Camouflage.told.isEmpty();
    }
}
