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
    private static final Identifier METAL =
            Identifier.fromNamespaceAndPath(AdditumMod.ID, "textures/misc/trim_metal.png");
    private static final Identifier GLINT =
            Identifier.fromNamespaceAndPath(AdditumMod.ID, "textures/misc/trim_glint.png");
    private static final Identifier ARROW =
            Identifier.withDefaultNamespace("textures/entity/projectiles/arrow.png");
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
        GlbBaker.Bow bow = Definitions.client().bows.get(name.substring("weapon_".length()));
        if (bow != null) {
            if (color != 0 && bow.trim() != null) {
                trim(bow.trim()[scene], METAL, color, pose, collector, light, overlay);
                trim(bow.trim()[scene], GLINT, -1, pose, collector, light, overlay);
            }
            if (scene > 0) arrow(bow.nock()[scene], pose, collector, light, overlay);
        }
        pose.popPose();
    }

    /**
     * The coloured part, with the sheen of metal: where a corner is along the bow and which way its face is turned
     * pick the spot of a picture of highlights, so they wander as the bow moves.
     */
    private static void trim(float[] corners, Identifier texture, int argb, PoseStack pose,
            SubmitNodeCollector collector, int light, int overlay) {
        var type = texture == GLINT ? RenderTypes.entityTranslucent(texture) : RenderTypes.entitySolid(texture);
        collector.submitCustomGeometry(pose, type, (at, out) -> {
            Vector3f turned = new Vector3f();
            for (int i = 0; i + 18 <= corners.length; i += 18) {
                // This render type takes quads: the last corner of a triangle twice.
                for (int corner : new int[] {0, 6, 12, 12}) {
                    int from = i + corner;
                    at.transformNormal(corners[from + 3], corners[from + 4], corners[from + 5], turned);
                    float u = Math.clamp(0.5f + corners[from] + 0.3f * turned.x, 0, 1);
                    float v = Math.clamp(0.5f - 0.45f * turned.y, 0, 1);
                    out.addVertex(at, corners[from], corners[from + 1], corners[from + 2]).setColor(argb)
                            .setUv(u, v).setOverlay(overlay).setLight(light)
                            .setNormal(at, corners[from + 3], corners[from + 4], corners[from + 5]);
                }
            }
        });
    }

    /**
     * The arrow that flies in the world, on the string: its two crossed sides and its end, from the game's own
     * texture. It points from the nock towards -Y.
     */
    private static void arrow(float[] nock, PoseStack pose, SubmitNodeCollector collector, int light, int overlay) {
        // One of the sixteen pixels of the arrow's length; the head shows in front of a fully drawn bow.
        float pixel = 0.76f / 15;
        float half = 2 * pixel;
        float lean = half * 0.70710677f;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(ARROW), (at, out) -> {
            for (int side : new int[] {1, -1}) {
                // Along the arrow, then across it: {pixels from the nock, which edge, u, v}.
                for (float[] corner : new float[][] {{0, -1, 0, 0}, {16, -1, 0.5f, 0}, {16, 1, 0.5f, 5 / 32f},
                        {0, 1, 0, 5 / 32f}}) {
                    out.addVertex(at, nock[0] + corner[1] * lean, nock[1] - corner[0] * pixel,
                            nock[2] + corner[1] * side * lean).setColor(-1).setUv(corner[2], corner[3])
                            .setOverlay(overlay).setLight(light).setNormal(at, 0, 0, 1);
                }
            }
            for (float[] corner : new float[][] {{-1, 0, 0, 5 / 32f}, {0, -1, 5 / 32f, 5 / 32f},
                    {1, 0, 5 / 32f, 10 / 32f}, {0, 1, 0, 10 / 32f}}) {
                out.addVertex(at, nock[0] + corner[0] * half, nock[1] - pixel, nock[2] + corner[1] * half)
                        .setColor(-1).setUv(corner[2], corner[3]).setOverlay(overlay).setLight(light)
                        .setNormal(at, 0, 1, 0);
            }
        });
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        for (int corner = 0; corner < 8; corner++) {
            output.accept(new Vector3f(corner & 1, corner >> 1 & 1, corner >> 2 & 1));
        }
    }
}
