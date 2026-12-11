package com.universium.webcraft.exporter.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.universium.webcraft.exporter.PlayerVisibilityProbe;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelPart.Cube.class)
abstract class ArmorVisibilityCubeMixin {
    @Inject(method = "compile", at = @At("RETURN"))
    private void webcraft$observePlayerCube(PoseStack.Pose pose, VertexConsumer consumer, int light, int overlay,
                                            int color, CallbackInfo callback) {
        PlayerVisibilityProbe.cubeRendered((ModelPart.Cube) (Object) this, consumer, color);
    }
}
