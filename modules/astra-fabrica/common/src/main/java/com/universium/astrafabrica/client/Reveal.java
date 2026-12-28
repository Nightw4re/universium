package com.universium.astrafabrica.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.universium.astrafabrica.camo.CamoLooks;
import com.universium.astrafabrica.camo.Camouflage;
import com.universium.astrafabrica.drill.Drill;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Draws disguised blocks as they really are, half through, over their disguise, for who holds a drill. Each loader
 * calls {@link #submit} where block entities are drawn.
 */
public final class Reveal {
    /** How far from the player, and how many at once. */
    private static final int REACH = 48;
    private static final int MOST = 2000;
    private static final int HALF = 0x80FFFFFF;
    /** A touch larger than the disguise, so that their faces do not fight over the same pixels. */
    private static final float OVER = 1.004F;

    /** How many disguised blocks have been drawn as themselves; the client smoke test watches it. */
    public static volatile int drawn;

    private Reveal() {
    }

    public static void submit(PoseStack pose, Vec3 camera, SubmitNodeCollector collector) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null || Camouflage.told.isEmpty()
                || !(reveals(player.getMainHandItem()) || reveals(player.getOffhandItem()))) {
            return;
        }
        RenderType type = RenderTypes.entityTranslucentCull(TextureAtlas.LOCATION_BLOCKS);
        int left = MOST;
        for (CamoLooks.Place place : Camouflage.told.values()) {
            BlockPos pos = BlockPos.of(place.pos());
            if (!pos.closerThan(player.blockPosition(), REACH)) {
                continue;
            }
            // The client's level holds the block as it is, with its facing; only drawing is told of the disguise.
            BlockState real = level.getBlockState(pos);
            if (!real.is(place.on().getBlock())) {
                continue;
            }
            List<BlockStateModelPart> parts = new ArrayList<>();
            minecraft.getModelManager().getBlockStateModelSet().get(real)
                    .collectParts(RandomSource.create(real.getSeed(pos)), parts);
            pose.pushPose();
            pose.translate(pos.getX() + 0.5 - camera.x, pos.getY() + 0.5 - camera.y, pos.getZ() + 0.5 - camera.z);
            pose.scale(OVER, OVER, OVER);
            pose.translate(-0.5F, -0.5F, -0.5F);
            collector.submitCustomGeometry(pose, type, (at, vertices) -> {
                QuadInstance instance = new QuadInstance();
                instance.setColor(HALF);
                instance.setLightCoords(LightCoordsUtil.FULL_BRIGHT);
                instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
                for (BlockStateModelPart part : parts) {
                    for (Direction side : Direction.values()) {
                        for (BakedQuad quad : part.getQuads(side)) {
                            vertices.putBakedQuad(at, quad, instance);
                        }
                    }
                    for (BakedQuad quad : part.getQuads(null)) {
                        vertices.putBakedQuad(at, quad, instance);
                    }
                }
            });
            pose.popPose();
            drawn++;
            if (--left == 0) {
                return;
            }
        }
    }

    private static boolean reveals(ItemStack held) {
        return held.getItem() instanceof Drill && Drill.reveals(held);
    }
}
