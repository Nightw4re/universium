package com.universium.astranavis.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import org.joml.Quaternionf;

/** What one frame needs of a ship. */
public class ShipRenderState extends EntityRenderState {
    record Block(BlockPos at, BlockModelRenderState model) {
    }

    final Quaternionf rotation = new Quaternionf();
    /** The blocks drawn one by one, which the faces of the mesh do not show. */
    final List<Block> blocks = new ArrayList<>();
    ShipMesh mesh;
}
