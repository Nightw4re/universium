package com.universium.astrafabrica.client;

import com.universium.astrafabrica.camo.Camouflage;
import net.minecraft.world.level.block.Blocks;
import com.universium.astrafabrica.motion.ControllerBlock;
import com.universium.astrafabrica.motion.Outline;
import java.util.Arrays;
import com.universium.astrafabrica.motion.Preview;
import net.minecraft.world.level.block.Block;
import com.mojang.blaze3d.vertex.PoseStack;
import com.universium.astrafabrica.core.Aim;
import com.universium.astrafabrica.core.Spin;
import com.universium.astrafabrica.motion.ControllerBlockEntity;
import com.universium.astrafabrica.motion.Spinning;
import com.universium.astrafabrica.motion.Turn;
import com.universium.astrafabrica.motion.View;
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
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/**
 * Draws the group of a controller between where it was and where it goes, and the floors an open group hid in. What
 * only a block entity draws has no part in it, as such blocks cannot move.
 */
public class ControllerRenderer implements BlockEntityRenderer<ControllerBlockEntity, ControllerRenderState> {
    private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
    /** A group may be this far from its controller and still be drawn. */
    private static final int REACH = 96;
    /** A block going into a floor is a touch smaller, so that their faces do not fight over the same pixels. */
    private static final float INSIDE = 0.996F;
    /** How thick the edge of a hidden group is, and how much of it stands out of the floor. */
    private static final float EDGE = 0.07F;
    private static final float PROUD = 0.008F;

    /** How many blocks on their way have been drawn; the client smoke test watches it. */
    public static int drawn;
    /** How many floors of hidden groups have been drawn; the same. */
    public static int floored;
    /** How many spinning blocks have been drawn; the same. */
    public static int spun;
    /** How many cubes of previews have been drawn; the same. */
    public static int previewed;
    /** How many bars of outlines have been drawn; the same. */
    public static int outlined;
    /** How many blocks have been drawn without any light, as if they stood inside the ground; the same. */
    public static int unlit;
    private static final double GHOST = 0.6;
    private static final double OVER = 1.02;
    private static final double BAR = 0.2;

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
        BlockPos base = controller.getBlockPos();
        controller.seen(level.getGameTime());
        Map<BlockState, BlockModelRenderState> resolved = new HashMap<>();
        double time = level.getGameTime() + (double) partial;
        View now = controller.view();
        if (now != null) {
            blocks(now, level, base, time, state, resolved);
            floors(now, level, base, state, resolved);
            spins(now, level, base, time, partial, state, resolved);
        }
        Preview preview = controller.preview();
        if (preview != null) {
            preview(preview, level, base, state, resolved);
        }
        Outline edges = controller.outline(level.getGameTime());
        if (edges != null) {
            outline(edges, base, state, resolved);
        }
        View arrived = controller.arrived(level.getGameTime());
        if (arrived != null) {
            blocks(arrived, level, base, time, state, resolved);
            if (now == null || now.spins().isEmpty()) {
                spins(arrived, level, base, time, partial, state, resolved);
            }
        }
    }

    private BlockModelRenderState model(BlockState block, Map<BlockState, BlockModelRenderState> resolved) {
        return resolved.computeIfAbsent(block, key -> {
            BlockModelRenderState made = new BlockModelRenderState();
            models.update(made, key, CONTEXT);
            return made;
        });
    }

    private void blocks(View view, Level level, BlockPos base, double time, ControllerRenderState state,
                        Map<BlockState, BlockModelRenderState> resolved) {
        for (int i = 0; i < view.from().length; i++) {
            BlockPos from = BlockPos.of(view.from()[i]);
            if (view.turn()[i] >= 0) {
                turned(view, i, level, base, time, state, resolved);
                continue;
            }
            Vec3 at = Vec3.atLowerCornerOf(from)
                    .lerp(Vec3.atLowerCornerOf(BlockPos.of(view.to()[i])), view.along(i, time));
            Vec3 way = Vec3.atLowerCornerOf(Direction.from3DDataValue(view.way()[i] & 7).getUnitVec3i());
            float size = 1;
            if (view.floor()[i] != View.NONE) {
                // Past the near face of its floor a block is gone.
                if (Vec3.atLowerCornerOf(BlockPos.of(view.floor()[i])).subtract(at).dot(way) <= 0.001) {
                    continue;
                }
                size = INSIDE;
            }
            // A slat is a touch smaller than the one it slides into.
            size -= 0.003F * Math.min(view.way()[i] >> 3, 16);
            float off = (1 - size) / 2;
            state.blocks.add(new ControllerRenderState.Shown(
                    at.subtract(Vec3.atLowerCornerOf(base)).add(off, off, off), new Vec3(size, size, size),
                    light(level, from, BlockPos.of(view.to()[i]), view.open()),
                    model(Camouflage.drawn(from, view.palette().get(view.state()[i])), resolved),
                    false));
        }
    }

    /**
     * The light of a block on its way between two places. Either may be inside the ground or inside the block it slides
     * into, where there is none; with both so, what reaches the closed place from around it serves.
     */
    private static int light(Level level, BlockPos from, BlockPos to, boolean opening) {
        int light = brighter(LightCoordsUtil.getLightCoords(level, from), LightCoordsUtil.getLightCoords(level, to));
        if (light != 0) {
            return light;
        }
        BlockPos closed = opening ? from : to;
        for (Direction side : Direction.values()) {
            light = brighter(light, LightCoordsUtil.getLightCoords(level, closed.relative(side)));
        }
        return light;
    }

    /** Block light and sky light each at the higher of two. */
    private static int brighter(int one, int other) {
        return Math.max(one & 0xFFFF, other & 0xFFFF) | Math.max(one & 0xFFFF0000, other & 0xFFFF0000);
    }

    /** Small blocks where the groups would end, red panes around what is in the way, and a bar along each hinge. */
    private void preview(Preview preview, Level level, BlockPos base, ControllerRenderState state,
                         Map<BlockState, BlockModelRenderState> resolved) {
        for (Preview.Ghost ghost : preview.ghosts()) {
            // Where something stands already, as a floor or a block of the group itself, a small block would be
            // buried in it: the place is tinted instead.
            if (level.getBlockState(ghost.at()).isAir()) {
                cube(ghost.at(), new Vec3(GHOST, GHOST, GHOST), ghost.state(), level, base, state, resolved);
            } else {
                cube(ghost.at(), new Vec3(OVER, OVER, OVER), Blocks.STAINED_GLASS.lime().defaultBlockState(), level,
                        base, state, resolved);
            }
        }
        for (BlockPos pos : preview.blocked()) {
            cube(pos, new Vec3(OVER, OVER, OVER), Blocks.STAINED_GLASS.red().defaultBlockState(), level, base, state,
                    resolved);
        }
        for (Preview.Hinge hinge : preview.hinges()) {
            Vec3 along = Vec3.atLowerCornerOf(hinge.axis().getUnitVec3i());
            cube(hinge.at(), new Vec3(BAR + Math.abs(along.x), BAR + Math.abs(along.y), BAR + Math.abs(along.z)),
                    Blocks.GOLD_BLOCK.defaultBlockState(), level, base, state, resolved);
        }
    }

    /** Thin bright bars along the edges of what is picked, a colour for each sort of pick. */
    private void outline(Outline edges, BlockPos base, ControllerRenderState state,
                         Map<BlockState, BlockModelRenderState> resolved) {
        for (Outline.Bar bar : edges.bars()) {
            Block block = switch (bar.around()) {
                case Outline.EDITED -> Blocks.CONCRETE.white();
                case Outline.MARK -> Blocks.CONCRETE.orange();
                case Outline.CORNER -> Blocks.CONCRETE.lightBlue();
                case Outline.CONTROLLER -> Blocks.CONCRETE.yellow();
                default -> Blocks.CONCRETE.gray();
            };
            // A little thicker for what matters more, so that it wins where two colours share an edge.
            double thick = bar.around() == Outline.OTHER ? 0.04 : bar.around() == Outline.MARK ? 0.09 : 0.06;
            Vec3 corner = Vec3.atLowerCornerOf(bar.from().subtract(base)).add(-thick / 2, -thick / 2, -thick / 2);
            Vec3 size = new Vec3(thick + (bar.axis() == 0 ? bar.length() : 0),
                    thick + (bar.axis() == 1 ? bar.length() : 0), thick + (bar.axis() == 2 ? bar.length() : 0));
            state.blocks.add(new ControllerRenderState.Shown(corner, size, LightCoordsUtil.FULL_BRIGHT,
                    model(block.defaultBlockState(), resolved), false));
            outlined++;
        }
    }

    /** A block of a size, in the middle of a place. */
    private void cube(BlockPos pos, Vec3 size, BlockState block, Level level, BlockPos base,
                      ControllerRenderState state, Map<BlockState, BlockModelRenderState> resolved) {
        Vec3 corner = Vec3.atCenterOf(pos).subtract(size.scale(0.5)).subtract(Vec3.atLowerCornerOf(base));
        state.blocks.add(new ControllerRenderState.Shown(corner, size, LightCoordsUtil.FULL_BRIGHT,
                model(block, resolved), false));
        previewed++;
    }

    private void spins(View view, Level level, BlockPos base, double time, float partial,
                       ControllerRenderState state, Map<BlockState, BlockModelRenderState> resolved) {
        for (View.Spinner spinner : view.spins()) {
            double angle = Spin.angle(time - spinner.since(), spinner.stop(), spinner.period()) * 2 * Math.PI;
            BlockPos hinge = BlockPos.of(spinner.hinge());
            Vec3 axis = Vec3.atLowerCornerOf(spinner.axis().getUnitVec3i());
            Quaternionf turned = new Quaternionf().rotationAxis((float) angle, (float) axis.x, (float) axis.y,
                    (float) axis.z);
            // A turret follows the eyes of who steers it, read here so that it is as smooth as they are.
            Player pilot = spinner.pilot().map(level::getPlayerByUUID).orElse(null);
            float yaw = pilot == null ? spinner.rest() : pilot.getViewYRot(partial);
            float pitch = pilot == null ? 0 : pilot.getViewXRot(partial);
            if (spinner.pilot().isPresent()) {
                turned = new Quaternionf().rotationY((float) Math.toRadians(-yaw))
                        .rotateX((float) Math.toRadians(Aim.tilt(pitch)))
                        .rotateY((float) Math.toRadians(spinner.rest()));
            }
            for (long at : spinner.blocks()) {
                BlockPos pos = BlockPos.of(at);
                BlockState block = Spinning.real(level, pos);
                if (!Spinning.spinnable(block)) {
                    continue;
                }
                Vec3 arm = Vec3.atLowerCornerOf(pos.subtract(hinge));
                Vec3 now = about(arm, axis, angle);
                if (spinner.pilot().isPresent()) {
                    double[] aimed = Aim.turn(arm.x, arm.y, arm.z, spinner.rest(), yaw, pitch);
                    now = new Vec3(aimed[0], aimed[1], aimed[2]);
                }
                Vec3 middle = Vec3.atCenterOf(hinge).add(now).subtract(Vec3.atLowerCornerOf(base));
                // Where the stand-in is there is no light to read: that above it serves.
                state.blocks.add(new ControllerRenderState.Shown(middle, new Vec3(INSIDE, INSIDE, INSIDE),
                        LightCoordsUtil.getLightCoords(level, pos.above()), model(block, resolved), false, turned));
                spun++;
            }
            // Whoever sits on the controller takes it round with them.
            BlockState own = level.getBlockState(base);
            if (spinner.pilot().isPresent() && own.hasProperty(ControllerBlock.MANNED)
                    && own.getValue(ControllerBlock.MANNED) && Arrays.stream(spinner.blocks())
                    .anyMatch(at -> BlockPos.of(at).distManhattan(base) == 1)) {
                Vec3 arm = Vec3.atLowerCornerOf(base.subtract(hinge));
                double[] aimed = Aim.turn(arm.x, arm.y, arm.z, spinner.rest(), yaw, pitch);
                Vec3 middle = Vec3.atCenterOf(hinge).add(aimed[0], aimed[1], aimed[2])
                        .subtract(Vec3.atLowerCornerOf(base));
                state.blocks.add(new ControllerRenderState.Shown(middle, new Vec3(INSIDE, INSIDE, INSIDE),
                        LightCoordsUtil.getLightCoords(level, base.above()),
                        model(own.setValue(ControllerBlock.MANNED, false), resolved), false, turned));
            }
        }
    }

    /** An arm turned about an axis by the right-hand rule. */
    private static Vec3 about(Vec3 arm, Vec3 axis, double angle) {
        return arm.scale(Math.cos(angle)).add(axis.cross(arm).scale(Math.sin(angle)))
                .add(axis.scale(axis.dot(arm) * (1 - Math.cos(angle))));
    }

    /** A block of a turning group, at the angle it has reached from where the group is closed. */
    private void turned(View view, int i, Level level, BlockPos base, double time, ControllerRenderState state,
                        Map<BlockState, BlockModelRenderState> resolved) {
        Turn turn = view.turns().get(view.turn()[i]);
        double eased = view.progress(i, time);
        double angle = (view.open() ? eased : 1 - eased) * turn.quarters() * Math.PI / 2;
        BlockPos closed = BlockPos.of(view.open() ? view.from()[i] : view.to()[i]);
        Vec3 axis = Vec3.atLowerCornerOf(turn.axis().getUnitVec3i());
        Vec3 arm = Vec3.atLowerCornerOf(closed.subtract(turn.hinge()));
        Vec3 now = about(arm, axis, angle);
        Vec3 middle = Vec3.atCenterOf(turn.hinge()).add(now).subtract(Vec3.atLowerCornerOf(base));
        state.blocks.add(new ControllerRenderState.Shown(middle, new Vec3(INSIDE, INSIDE, INSIDE),
                LightCoordsUtil.getLightCoords(level, BlockPos.of(view.from()[i])),
                model(Camouflage.drawn(BlockPos.of(view.from()[i]), view.palette().get(view.state()[i])), resolved), false,
                new Quaternionf().rotationAxis((float) angle, (float) axis.x, (float) axis.y, (float) axis.z)));
    }

    private void floors(View view, Level level, BlockPos base, ControllerRenderState state,
                        Map<BlockState, BlockModelRenderState> resolved) {
        View.Floors floors = view.floors();
        for (int i = 0; i < floors.at().length; i++) {
            Direction way = Direction.from3DDataValue(floors.way()[i]);
            BlockPos pos = BlockPos.of(floors.at()[i]);
            // The face the group went in through.
            int light = LightCoordsUtil.getLightCoords(level, pos.relative(way.getOpposite()));
            Vec3 at = Vec3.atLowerCornerOf(pos.subtract(base));
            state.blocks.add(new ControllerRenderState.Shown(at, new Vec3(1, 1, 1), light,
                    model(view.palette().get(floors.state()[i]), resolved), true));
            double[] from = {0.05, 0.05, 0.05};
            double[] size = {0.9, 0.9, 0.9};
            int axis = way.getAxis().ordinal();
            from[axis] = way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? -PROUD : 1 - EDGE + PROUD;
            size[axis] = EDGE;
            state.blocks.add(new ControllerRenderState.Shown(at.add(from[0], from[1], from[2]),
                    new Vec3(size[0], size[1], size[2]), light,
                    model(view.palette().get(floors.edge()[i]), resolved), true));
        }
    }

    @Override
    public void submit(ControllerRenderState state, PoseStack pose, SubmitNodeCollector collector,
                       CameraRenderState camera) {
        for (ControllerRenderState.Shown block : state.blocks) {
            pose.pushPose();
            pose.translate(block.at().x, block.at().y, block.at().z);
            if (block.turned() != null) {
                pose.rotate(block.turned());
                pose.translate(-block.size().x / 2, -block.size().y / 2, -block.size().z / 2);
            }
            pose.scale((float) block.size().x, (float) block.size().y, (float) block.size().z);
            block.model().submit(pose, collector, block.light(), OverlayTexture.NO_OVERLAY, 0);
            if (block.light() == 0) {
                unlit++;
            }
            if (block.floor()) {
                floored++;
            } else {
                drawn++;
            }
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
