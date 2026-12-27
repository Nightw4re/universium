package com.universium.astrafabrica.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionfc;
import org.jspecify.annotations.Nullable;

/** The blocks of a group on their way, as one frame shows them. */
public class ControllerRenderState extends BlockEntityRenderState {
    /** One block: where from the controller it is, how large, how lit, how it looks, and whether it lies still. */
    public record Shown(Vec3 at, Vec3 size, int light, BlockModelRenderState model, boolean floor,
                        @Nullable Quaternionfc turned) {
        /** A turned block: {@code at} is then its middle. */
        Shown(Vec3 at, Vec3 size, int light, BlockModelRenderState model, boolean floor) {
            this(at, size, light, model, floor, null);
        }
    }

    public final List<Shown> blocks = new ArrayList<>();
}
