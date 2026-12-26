package com.universium.astrafabrica.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.universium.astrafabrica.motion.ControllerBlockEntity;
import com.universium.astrafabrica.motion.Journal;
import com.universium.astrafabrica.motion.Moving;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Draws the group of a controller between where it was and where it goes. What only a block entity draws has no part in
 * it, as such blocks cannot move.
 */
public class ControllerRenderer implements BlockEntityRenderer<ControllerBlockEntity, ControllerRenderState> {
    private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
    /** A group may be this far from its controller and still be drawn. */
    private static final int REACH = 96;

    /** How many blocks on their way have been drawn; the client smoke test watches it. */
    public static int drawn;

    private final BlockModelResolver models;

    public ControllerRenderer(BlockEntityRendererProvider.Context context) {
        models = context.blockModelResolver();
    }

    @Override
    public ControllerRenderState createRenderState() {
        return new ControllerRenderState();
    }

    @Override
    public void extractRenderState(ControllerBlockEntity controller, ControllerRenderState state, float partial,
                                   Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(controller, state, partial, camera, breaking);
        state.blocks.clear();
        Level level = controller.getLevel();
        if (level == null) {
            return;
        }
        Moving moving = controller.drawn(level.getGameTime());
        if (moving == null) {
            return;
        }
        double done = moving.progress(level.getGameTime() + (double) partial);
        BlockPos base = controller.getBlockPos();
        Map<BlockState, BlockModelRenderState> resolved = new HashMap<>();
        for (Journal.Step step : moving.steps()) {
            BlockModelRenderState model = resolved.computeIfAbsent(step.state(), block -> {
                BlockModelRenderState made = new BlockModelRenderState();
                models.update(made, block, CONTEXT);
                return made;
            });
            Vec3 from = Vec3.atLowerCornerOf(step.from().subtract(base));
            Vec3 to = Vec3.atLowerCornerOf(step.to().subtract(base));
            state.blocks.add(new ControllerRenderState.Shown(from.lerp(to, done),
                    LightCoordsUtil.getLightCoords(level, step.from()), model));
        }
    }

    @Override
    public void submit(ControllerRenderState state, PoseStack pose, SubmitNodeCollector collector,
                       CameraRenderState camera) {
        for (ControllerRenderState.Shown block : state.blocks) {
            pose.pushPose();
            pose.translate(block.at().x, block.at().y, block.at().z);
            block.model().submit(pose, collector, block.light(), OverlayTexture.NO_OVERLAY, 0);
            drawn++;
            pose.popPose();
        }
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return REACH;
    }

    /** NeoForge and Forge leave out what lies outside this box; the others do not ask. */
    public AABB getRenderBoundingBox(ControllerBlockEntity controller) {
        return new AABB(controller.getBlockPos()).inflate(REACH);
    }
}
