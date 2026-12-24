package com.universium.astranavis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.universium.astranavis.ship.ShipBlocks;
import com.universium.astranavis.ship.ShipEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Draws the blocks of a ship where its entity is, turned as it is, from their block models. What only a block entity
 * draws, such as the words on a sign, is not drawn yet.
 */
public class ShipRenderer extends EntityRenderer<ShipEntity, ShipRenderState> {
    private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();

    /** The blocks drawn since the game started, so that a test can tell that any were. */
    public static long drawn;

    private final BlockModelResolver models;

    public ShipRenderer(EntityRendererProvider.Context context) {
        super(context);
        models = context.getBlockModelResolver();
    }

    @Override
    public ShipRenderState createRenderState() {
        return new ShipRenderState();
    }

    @Override
    public void extractRenderState(ShipEntity ship, ShipRenderState state, float partial) {
        super.extractRenderState(ship, state, partial);
        state.rotation.set(ship.rotation(partial));
        state.blocks.clear();
        Map<BlockState, BlockModelRenderState> resolved = new HashMap<>();
        for (ShipBlocks.Part part : ship.parts()) {
            BlockModelRenderState model = resolved.computeIfAbsent(part.state(), block -> {
                BlockModelRenderState made = new BlockModelRenderState();
                models.update(made, block, CONTEXT);
                return made;
            });
            state.blocks.add(new ShipRenderState.Block(part.at(), model));
        }
    }

    @Override
    protected AABB getBoundingBoxForCulling(ShipEntity ship, float partial) {
        double reach = 1;
        for (ShipBlocks.Part part : ship.parts()) {
            reach = Math.max(reach, Math.sqrt(part.at().distSqr(net.minecraft.core.BlockPos.ZERO)) + 2);
        }
        return ship.getBoundingBox().inflate(reach);
    }

    @Override
    public void submit(ShipRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.rotate(state.rotation);
        for (ShipRenderState.Block block : state.blocks) {
            pose.pushPose();
            // The entity stands in the middle of the floor of the helm.
            pose.translate(block.at().getX() - 0.5F, block.at().getY(), block.at().getZ() - 0.5F);
            block.model().submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
            drawn++;
        }
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }
}
