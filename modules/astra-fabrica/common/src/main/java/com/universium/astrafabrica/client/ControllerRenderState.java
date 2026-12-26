package com.universium.astrafabrica.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.phys.Vec3;

/** The blocks of a group on their way, as one frame shows them. */
public class ControllerRenderState extends BlockEntityRenderState {
    /** One block: where from the controller it is, how lit, and how it looks. */
    public record Shown(Vec3 at, int light, BlockModelRenderState model) {
    }

    public final List<Shown> blocks = new ArrayList<>();
}
