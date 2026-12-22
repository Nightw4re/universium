package com.universium.additum;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** The coloured glow around a companion: one soft disc that always faces the camera. It lights nothing else. */
final class Halo {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(AdditumMod.ID, "textures/misc/glow.png");

    /** {@code center} is relative to the origin of {@code pose}. */
    static void submit(SubmitNodeCollector collector, CameraRenderState camera, PoseStack pose, Companion.Glow glow,
            Vec3 center, double seconds) {
        float beat = glow.pulse > 0 ? (float) Math.sin(seconds / glow.pulse * Math.PI * 2) : 0;
        float half = glow.size * (1 + 0.15f * beat) / 2;
        int color = (int) (glow.strength * (1 + 0.2f * beat) * 255);
        color = Math.max(0, Math.min(255, color)) << 24 | Integer.parseInt(glow.color.substring(1), 16);
        int argb = color;
        pose.pushPose();
        pose.translate(center.x, center.y, center.z);
        pose.mulPose(new Matrix4f().rotation(camera.orientation));
        // A little behind the object, so that it stays visible in front of its own glow.
        pose.translate(0, 0, -half / 2);
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(TEXTURE),
                (at, out) -> {
                    for (int[] corner : new int[][] {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}}) {
                        out.addVertex(at, corner[0] * half, corner[1] * half, 0).setColor(argb)
                                .setUv((corner[0] + 1) / 2.0f, (1 - corner[1]) / 2.0f)
                                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                                .setNormal(at, 0, 1, 0);
                    }
                });
        pose.popPose();
    }
}
