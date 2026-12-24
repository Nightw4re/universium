package com.universium.additum;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.Entity;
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
        Entity standIn;
        float partial;
        double seconds;
    }

    /** The stand-in of a placed entity look, made when first needed; null for everything else. */
    static Entity standIn(PlacedBlockEntity placed, Companion companion) {
        if (placed.standInFor != companion) {
            placed.standInFor = companion;
            Entity made = Looks.create(companion, (ClientLevel) placed.getLevel());
            if (made != null) {
                Looks.tick(companion, made, Vec3.atBottomCenterOf(placed.getBlockPos()), 0, true);
            }
            placed.standIn = made;
        }
        return (Entity) placed.standIn;
    }

    @Override
    public AABB getRenderBoundingBox(PlacedBlockEntity entity) {
        Definitions.Def def = entity.definition();
        float[] size = def == null ? null : PlacedBlock.size(entity.definitions(), def);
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
        state.partial = partial;
        state.seconds = (entity.getLevel().getGameTime() % 1_000_000L + partial) / 20.0;
        state.standIn = null;
        if (state.def != null && state.def.source() instanceof Companion c && c.model == null) {
            state.standIn = standIn(entity, c);
            state.yaw += c.yaw;
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.def == null) return;
        // The coloured glow it has while carried along stays with it, around the middle of the block's content.
        if (state.def.source() instanceof Companion companion && companion.glow != null) {
            float[] size = PlacedBlock.size(Definitions.client(), state.def);
            double up = size == null ? 0.5 : size[1] * PlacedBlock.scale(state.def) / 2;
            Halo.submit(collector, camera, pose, companion.glow, new Vec3(0.5, up, 0.5), state.seconds);
        }
        Companion look = state.def.source() instanceof Companion c && c.model == null ? c : null;
        String mesh = "placed_" + state.def.name();
        if (look == null && !Gltf.ready(mesh)) return;
        float scale = PlacedBlock.scale(state.def);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(new Matrix4f().rotationY((float) Math.toRadians(state.yaw)));
        pose.scale(scale, scale, scale);
        if (look == null) Gltf.submit(mesh, 0, pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY);
        else Looks.submit(collector, camera, look, state.standIn, pose, state.lightCoords, state.partial, true);
        pose.popPose();
    }
}
