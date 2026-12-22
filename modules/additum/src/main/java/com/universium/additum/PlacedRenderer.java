package com.universium.additum;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class PlacedRenderer implements BlockEntityRenderer<PlacedBlockEntity, PlacedRenderer.State> {
    static final class State extends BlockEntityRenderState {
        Definitions.Def def;
        float yaw;
    }

    @Override
    public AABB getRenderBoundingBox(PlacedBlockEntity entity) {
        Definitions.Def def = entity.definition();
        float[] size = def == null ? null : entity.definitions().sizes.get(def.name());
        if (size == null) return new AABB(entity.getBlockPos());
        float scale = PlacedBlock.scale(def);
        double half = Math.max(size[0], size[2]) * scale / 2;
        BlockPos pos = entity.getBlockPos();
        return new AABB(pos.getX() + 0.5 - half, pos.getY(), pos.getZ() + 0.5 - half,
                pos.getX() + 0.5 + half, pos.getY() + size[1] * scale, pos.getZ() + 0.5 + half);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PlacedBlockEntity entity, State state, float partial, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partial, camera, crumbling);
        state.def = entity.definition();
        state.yaw = -entity.getBlockState().getValue(PlacedBlock.FACING).toYRot()
                + (state.def == null || state.def.place() == null ? 0 : state.def.place().yaw);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.def == null) return;
        String mesh = "placed_" + state.def.name();
        if (!Gltf.ready(mesh)) return;
        float scale = PlacedBlock.scale(state.def);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(new Matrix4f().rotationY((float) Math.toRadians(state.yaw)));
        pose.scale(scale, scale, scale);
        Gltf.submit(mesh, 0, pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
