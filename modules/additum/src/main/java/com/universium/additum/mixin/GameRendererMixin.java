package com.universium.additum.mixin;

import com.universium.additum.NightVision;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Inject(method = "nightVisionScale", at = @At("RETURN"), cancellable = true)
    private static void additum$weaken(LivingEntity entity, float partialTick,
            CallbackInfoReturnable<Float> callback) {
        callback.setReturnValue(callback.getReturnValueF() * NightVision.strength(entity));
    }
}
