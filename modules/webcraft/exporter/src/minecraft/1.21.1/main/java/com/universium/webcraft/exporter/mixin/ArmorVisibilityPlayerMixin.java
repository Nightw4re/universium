package com.universium.webcraft.exporter.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.universium.webcraft.exporter.PlayerVisibilityProbe;
import net.minecraft.client.model.AgeableListModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AgeableListModel.class)
abstract class ArmorVisibilityPlayerMixin {
    @Inject(method = "renderToBuffer", at = @At("HEAD"))
    private void webcraft$observePlayerModel(PoseStack pose, VertexConsumer consumer, int light, int overlay,
                                             int color, CallbackInfo callback) {
        PlayerVisibilityProbe.modelRendered(this);
    }
}
