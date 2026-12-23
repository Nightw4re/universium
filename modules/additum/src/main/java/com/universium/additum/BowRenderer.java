package com.universium.additum;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.Codec;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Draws one baked draw stage of a bow where the game's bow sprite would be, so that the game's own hand positions
 * apply. Which stage, the item definition decides from how long the bow has been drawn.
 */
record BowRenderer(String name, int scene, int color, float size) implements SpecialModelRenderer<Void> {
    private static final Identifier WHITE = Identifier.fromNamespaceAndPath(AdditumMod.ID, "textures/misc/white.png");
    /** Where the grip sits on the game's bow sprite. */
    private static final float GRIP_X = 0.33f;
    private static final float GRIP_Y = 0.67f;

    record Unbaked(String name, int scene, int color, float size) implements SpecialModelRenderer.Unbaked<Void> {
        static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("name").forGetter(Unbaked::name),
                Codec.intRange(0, GlbBaker.DRAW_STAGES).fieldOf("scene").forGetter(Unbaked::scene),
                Codec.INT.fieldOf("color").forGetter(Unbaked::color),
                Codec.floatRange(0.05f, 4).fieldOf("size").forGetter(Unbaked::size))
                .apply(instance, Unbaked::new));

        @Override
        public SpecialModelRenderer<Void> bake(SpecialModelRenderer.BakingContext context) {
            return new BowRenderer(name, scene, color, size);
        }

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }
    }

    @Override
    public Void extractArgument(ItemStack stack) {
        return null;
    }

    @Override
    public void submit(Void argument, PoseStack pose, SubmitNodeCollector collector, int light, int overlay,
            boolean foil, int outline) {
        if (!Gltf.ready(name)) return;
        pose.pushPose();
        pose.translate(GRIP_X, GRIP_Y, 0.5f);
        // The limbs run up the sprite's diagonal and the string lies below and to the right of the wood.
        pose.mulPose(new Matrix4f().rotationZ((float) Math.toRadians(-135)));
        pose.scale(size, size, size);
        Gltf.submit(name, scene, pose, collector, light, overlay);
        float[][] trim = color == 0 ? null : Definitions.client().trims.get(name.substring("weapon_".length()));
        if (trim != null) {
            float[] corners = trim[scene];
            collector.submitCustomGeometry(pose, RenderTypes.entitySolid(WHITE), (at, out) -> {
                for (int i = 0; i + 18 <= corners.length; i += 18) {
                    // This render type takes quads: the last corner of a triangle twice.
                    for (int corner : new int[] {0, 6, 12, 12}) {
                        int from = i + corner;
                        out.addVertex(at, corners[from], corners[from + 1], corners[from + 2]).setColor(color)
                                .setUv(0, 0).setOverlay(overlay).setLight(light)
                                .setNormal(at, corners[from + 3], corners[from + 4], corners[from + 5]);
                    }
                }
            });
        }
        pose.popPose();
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        for (int corner = 0; corner < 8; corner++) {
            output.accept(new Vector3f(corner & 1, corner >> 1 & 1, corner >> 2 & 1));
        }
    }
}
