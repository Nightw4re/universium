package com.universium.astrafabrica.neoforge.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.universium.astrafabrica.client.Reveal;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What disguised blocks really look like is drawn along with the block entities. */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Inject(method = "submitBlockEntities", at = @At("TAIL"))
    private void astrafabrica$reveal(PoseStack pose, LevelRenderState state, SubmitNodeCollector collector,
                                     CallbackInfo info) {
        Reveal.submit(pose, state.cameraRenderState.pos, collector);
    }
}
