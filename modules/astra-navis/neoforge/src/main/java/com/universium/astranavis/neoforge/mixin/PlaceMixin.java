package com.universium.astranavis.neoforge.mixin;

import com.universium.astranavis.drill.AssemblyDrill;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A block built onto joined ones is joined too. */
@Mixin(BlockItem.class)
public abstract class PlaceMixin {
    @Inject(method = "place", at = @At("RETURN"))
    private void astranavis$join(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> result) {
        if (context.getPlayer() != null && result.getReturnValue().consumesAction()) {
            AssemblyDrill.placed(context.getLevel(), context.getClickedPos(),
                    context.getClickedPos().relative(context.getClickedFace().getOpposite()));
        }
    }
}
