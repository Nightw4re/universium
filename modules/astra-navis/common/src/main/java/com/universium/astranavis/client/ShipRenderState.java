package com.universium.astranavis.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** What one frame needs of a ship. */
public class ShipRenderState extends EntityRenderState {
    record Block(BlockPos at, BlockModelRenderState model) {
    }

    /** A block of a turret, turned about its hinge after whoever is at it. */
    record Turned(Vec3 pivot, Quaternionf turn, BlockPos at, BlockModelRenderState model) {
    }

    final List<Turned> turned = new ArrayList<>();
    final Quaternionf rotation = new Quaternionf();
    /** The blocks drawn one by one, which the faces of the mesh do not show. */
    final List<Block> blocks = new ArrayList<>();
    ShipMesh mesh;
}
