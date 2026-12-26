package com.universium.astraporta.client;

import com.universium.astraporta.gate.Appearance;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.block.CamoEntity;
import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.block.GateBlock;
import com.universium.astraporta.core.geometry.Plane;
import com.universium.astraporta.core.geometry.Vec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.feature.MovingBlockFeatureRenderer;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4f;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws the borrowed look of a gate block and, for a connected Core, the water surface over the whole opening. */
public final class GateRenderer<T extends CamoEntity> implements BlockEntityRenderer<T, GateRenderer.State> {
    private static final Identifier SURFACE =
            Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "textures/misc/surface.png");
    private static final int FULL_BRIGHT = 0xF000F0;

    public static final class State extends BlockEntityRenderState {
        @Nullable MovingBlockRenderState camo;
        CoreEntity.@Nullable Surface surface;
        BlockPos origin = BlockPos.ZERO;
        float time;
        float fade;
        @Nullable Appearance dress;
    }

    /** How often each was drawn; the client smoke run checks that both happen. */
    public static int camoDrawn;
    public static int waterDrawn;
    private final boolean core;

    public GateRenderer(boolean core) {
        this.core = core;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T entity, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTicks, cameraPosition, breakProgress);
        state.camo = null;
        state.surface = entity instanceof CoreEntity core ? core.surface() : null;
        state.origin = entity.getBlockPos();
        state.dress = entity.appearance();
        if (!(entity.getLevel() instanceof ClientLevel level)) {
            return;
        }
        state.time = level.getGameTime() % 24000 + partialTicks;
        if (entity instanceof CoreEntity core) {
            float now = level.getGameTime() + partialTicks;
            if (state.surface == null) {
                core.shownSince = -1;
            } else if (core.shownSince < 0) {
                core.shownSince = now;
            }
            state.fade = Math.clamp((now - core.shownSince) / 20, 0.05F, 1);
        }
        BlockState own = entity.getBlockState();
        BlockState look = own.getValue(GateBlock.CAMO) ? entity.look(own.getValue(GateBlock.ACTIVE)) : null;
        if (look != null) {
            MovingBlockRenderState camo = new MovingBlockRenderState();
            camo.randomSeedPos = entity.getBlockPos();
            camo.blockPos = entity.getBlockPos();
            camo.blockState = look;
            camo.biome = level.getBiome(entity.getBlockPos());
            camo.cardinalLighting = level.cardinalLighting();
            camo.lightEngine = level.getLightEngine();
            state.camo = camo;
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.camo != null) {
            // A see-through block, such as ice, has to come after the water, or the water behind it is left out.
            boolean clear = Minecraft.getInstance().getModelManager().getBlockStateModelSet()
                    .get(state.camo.blockState).hasMaterialFlag(1);
            if (!clear || !afterWater(collector, new MovingBlockFeatureRenderer.Submit(
                    new Matrix4f(poseStack.last().pose()), state.camo, 0, true))) {
                collector.submitMovingBlock(poseStack, state.camo, 0);
            }
            camoDrawn++;
        }
        Appearance dress = state.dress;
        if (dress != null && (dress.tint() >= 0 || dress.glow())) {
            int light = dress.glow() ? FULL_BRIGHT : state.lightCoords;
            int colour = (dress.tint() >= 0 ? 110 : 60) << 24 | (dress.tint() >= 0 ? dress.tint() : 0xFFFFFF);
            layer(collector, poseStack, RenderTypes.entityTranslucent(SURFACE),
                    (pose, consumer) -> skin(pose, consumer, colour, light));
        }
        CoreEntity.Surface surface = state.surface;
        if (surface != null && !(surface.clear() && ClientGates.portalView)) {
            BlockPos origin = state.origin;
            float time = state.time;
            float fade = state.fade;
            int light = surface.look().emissive() ? FULL_BRIGHT : state.lightCoords;
            // Not the emissive type, even for a glowing surface: that one writes no depth, and clouds behind the
            // gate, drawn later, would be painted over it.
            layer(collector, poseStack, RenderTypes.entityTranslucent(SURFACE),
                    (pose, consumer) -> water(pose, consumer, surface, origin, time, fade, light));
            waterDrawn++;
        }
    }

    private static void layer(SubmitNodeCollector collector, PoseStack poseStack, RenderType type,
                              SubmitNodeCollector.CustomGeometryRenderer geometry) {
        if (!afterWater(collector, new CustomFeatureRenderer.Submit(poseStack.last().copy(), type, geometry))) {
            collector.submitCustomGeometry(poseStack, type, geometry);
        }
    }

    /**
     * Draws once the water and other see-through terrain are there, so that both what is behind shows through.
     * The price: such terrain in front of the gate hides it.
     */
    private static boolean afterWater(SubmitNodeCollector collector, SubmitNode submit) {
        if (collector.order(0) instanceof SubmitNodeCollection collection) {
            collection.afterTerrain.submit(submit);
            return true;
        }
        return false;
    }

    /** A thin coloured layer just outside the six faces of the block. */
    private static void skin(PoseStack.Pose pose, VertexConsumer consumer, int colour, int light) {
        float low = -0.002F;
        float high = 1.002F;
        for (Plane plane : Plane.values()) {
            for (int side = 0; side < 2; side++) {
                Vec facing = plane.vec(0, 0, side == 0 ? -1 : 1);
                for (int i = 0; i < 4; i++) {
                    int corner = side == 0 ? 3 - i : i;
                    float u = corner == 1 || corner == 2 ? 1 : 0;
                    float v = corner >= 2 ? 1 : 0;
                    Vec at = plane.vec(u, v, side == 0 ? low : high);
                    consumer.addVertex(pose, (float) at.x(), (float) at.y(), (float) at.z())
                            .setColor(colour)
                            .setUv(u, v)
                            .setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(light)
                            .setNormal(pose, (float) facing.x(), (float) facing.y(), (float) facing.z());
                }
            }
        }
    }

    private static boolean open(CoreEntity.Surface surface, int column, int row) {
        int index = row * surface.width() + column;
        return index >> 6 < surface.open().length && (surface.open()[index >> 6] & 1L << index) != 0;
    }

    private static boolean full(CoreEntity.Surface surface, int column, int row, int step) {
        for (int v = row; v < row + step; v++) {
            for (int u = column; u < column + step; u++) {
                if (u >= surface.width() || v >= surface.height() || !open(surface, u, v)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void water(PoseStack.Pose pose, VertexConsumer consumer, CoreEntity.Surface surface,
                              BlockPos origin, float time, float fade, int light) {
        // A supergate is drawn in larger tiles where the opening fills them.
        int step = surface.width() * surface.height() > 1024 ? 4 : 1;
        for (int row = 0; row < surface.height(); row += step) {
            for (int column = 0; column < surface.width(); column += step) {
                if (step > 1 && full(surface, column, row, step)) {
                    tile(pose, consumer, surface, origin, time, fade, light, column, row, step);
                    continue;
                }
                for (int v = row; v < Math.min(row + step, surface.height()); v++) {
                    for (int u = column; u < Math.min(column + step, surface.width()); u++) {
                        if (open(surface, u, v)) {
                            tile(pose, consumer, surface, origin, time, fade, light, u, v, 1);
                        }
                    }
                }
            }
        }
    }

    private static void tile(PoseStack.Pose pose, VertexConsumer consumer, CoreEntity.Surface surface,
                             BlockPos origin, float time, float fade, int light, int column, int row, int size) {
        Appearance look = surface.look();
        Plane plane = Plane.values()[surface.plane()];
        Vec normal = plane.vec(0, 0, 1);
        int u = surface.uMin() + column;
        int v = surface.vMin() + row;
        // A swell: each corner gets its own brightness, shared with the neighbouring cells.
        // One quad, seen from both sides since nothing is culled. A second one in the same place fought it for depth.
        for (int corner = 0; corner < 4; corner++) {
            int du = corner == 1 || corner == 2 ? size : 0;
            int dv = corner >= 2 ? size : 0;
            float wave = (float) Math.sin(time * 0.08 * look.speed() + (u + du) * 0.9 + (v + dv) * 0.7)
                    * look.ripples();
            Vec at = plane.vec(u + du, v + dv, surface.w() + 0.5);
            float one = Math.clamp((look.opacity() * 2.55F + 12 * wave) / 255, 0, 1);
            // As dense as two layers of that opacity, which is how the surface has always looked.
            int alpha = (int) (255 * (1 - (1 - one * fade) * (1 - one * fade)));
            consumer.addVertex(pose, (float) (at.x() - origin.getX()), (float) (at.y() - origin.getY()),
                            (float) (at.z() - origin.getZ()))
                    .setColor(shade(surface.color(), 1 + 0.15F * wave, alpha))
                    .setUv(du == 0 ? 0 : 1, dv == 0 ? 0 : 1)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, (float) normal.x(), (float) normal.y(), (float) normal.z());
        }
    }

    private static int shade(int color, float brightness, int alpha) {
        int red = Math.min(255, (int) ((color >> 16 & 255) * brightness));
        int green = Math.min(255, (int) ((color >> 8 & 255) * brightness));
        int blue = Math.min(255, (int) ((color & 255) * brightness));
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    /** NeoForge and Forge ask for this; on Fabric the Core is drawn regardless. */
    public AABB getRenderBoundingBox(T entity) {
        CoreEntity.Surface surface = entity instanceof CoreEntity core ? core.surface() : null;
        if (surface == null) {
            return new AABB(entity.getBlockPos());
        }
        Plane plane = Plane.values()[surface.plane()];
        Vec low = plane.vec(surface.uMin(), surface.vMin(), surface.w());
        Vec high = plane.vec(surface.uMin() + surface.width(), surface.vMin() + surface.height(), surface.w() + 1);
        return new AABB(low.x(), low.y(), low.z(), high.x(), high.y(), high.z())
                .minmax(new AABB(entity.getBlockPos()));
    }

    /** The Core draws the surface, which stays in sight when the Core itself is not. */
    @Override
    public boolean shouldRenderOffScreen() {
        return core;
    }

    /** A borrowed look replaces the block's own model, so it has to be drawn as far as blocks are. */
    @Override
    public int getViewDistance() {
        return 512;
    }
}
