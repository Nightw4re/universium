package com.universium.astrafabrica.motion;

import com.universium.astrafabrica.air.Breathing;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Moves the group of a controller: all its blocks at once, or none of them. */
public final class Motion {
    /** Sets a block without telling its neighbours, so that nothing falls off half way through a movement. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private static final Set<MinecraftServer> STARTED = Collections.newSetFromMap(new WeakHashMap<>());

    private Motion() {
    }

    /** Called by the loader after every server tick. */
    public static void tick(MinecraftServer server) {
        start(server);
        Selection.tick(server);
    }

    /** Repairs what a crash cut, once, before anything of this server moves. */
    private static void start(MinecraftServer server) {
        if (STARTED.add(server)) {
            Journal.recover(server);
        }
    }

    /** Called by the loader when the server has stopped. */
    public static void stopped(MinecraftServer server) {
        if (STARTED.remove(server)) {
            Journal.forget(server);
        }
        Selection.stopped();
    }

    /**
     * Opens a closed group or closes an open one. Null when it moved; else why not, as the end of a language key, and
     * then nothing changed.
     */
    public static @Nullable String move(ServerLevel level, ControllerBlockEntity controller) {
        // A scheduled tick of the first tick may get here before the loader's call does.
        start(level.getServer());
        boolean open = !controller.open();
        Vec3i offset = controller.offset();
        List<Journal.Step> steps = new ArrayList<>();
        Set<BlockPos> sources = new HashSet<>();
        for (BlockPos local : controller.group().blocks()) {
            BlockPos closed = controller.world(local);
            BlockPos from = open ? closed : closed.offset(offset);
            BlockPos to = open ? closed.offset(offset) : closed;
            if (!level.isLoaded(from) || !level.isLoaded(to)) {
                return "unloaded";
            }
            if (level.isOutsideBuildHeight(to)) {
                return "outside";
            }
            BlockState state = level.getBlockState(from);
            // What was broken is gone; what was put in its place goes along if it can.
            if (state.isAir()) {
                continue;
            }
            if (Movable.refusal(state, level, from) != null) {
                return "changed";
            }
            // A pressed button would stay pressed: its own timer stays behind.
            if (state.getBlock() instanceof ButtonBlock) {
                state = state.setValue(ButtonBlock.POWERED, false);
            }
            steps.add(new Journal.Step(from.immutable(), to.immutable(), state));
            sources.add(from.immutable());
        }
        if (steps.isEmpty()) {
            return "empty";
        }
        for (Journal.Step step : steps) {
            if (!sources.contains(step.to())) {
                if (!level.getBlockState(step.to()).isAir()) {
                    return "blocked";
                }
                if (occupied(level, step.to(), step.state())) {
                    return "occupied";
                }
            }
        }
        List<BlockState> before = steps.stream().map(step -> level.getBlockState(step.from())).toList();
        if (!swap(level, steps)) {
            return "hangs";
        }
        // Nothing is saved within a tick, so writing after the change is as safe as before it.
        if (!Journal.write(level.getServer(), new Journal.Movement(
                GlobalPos.of(level.dimension(), controller.getBlockPos()), level.getGameTime(), open, steps))) {
            back(level, steps, before);
            tell(level, steps);
            return "journal";
        }
        controller.open(open);
        return null;
    }

    private static boolean occupied(ServerLevel level, BlockPos pos, BlockState state) {
        VoxelShape shape = state.getCollisionShape(level, pos);
        return !shape.isEmpty() && !level.getEntitiesOfClass(LivingEntity.class, shape.bounds().move(pos),
                entity -> entity.isAlive() && !entity.isSpectator()).isEmpty();
    }

    /**
     * Changes the blocks. When something beside them would lose its hold, or one of them would have none where it goes,
     * everything is put back and the answer is false.
     */
    private static boolean swap(ServerLevel level, List<Journal.Step> steps) {
        Set<BlockPos> touched = new HashSet<>();
        steps.forEach(step -> {
            touched.add(step.from());
            touched.add(step.to());
        });
        List<BlockPos> beside = new ArrayList<>();
        for (BlockPos pos : touched) {
            for (var side : net.minecraft.core.Direction.values()) {
                BlockPos next = pos.relative(side);
                BlockState state = level.getBlockState(next);
                if (!touched.contains(next) && !state.isAir() && state.canSurvive(level, next)) {
                    beside.add(next);
                }
            }
        }
        List<BlockState> before = steps.stream().map(step -> level.getBlockState(step.from())).toList();
        steps.forEach(step -> level.setBlock(step.from(), Blocks.AIR.defaultBlockState(), QUIET));
        steps.forEach(step -> level.setBlock(step.to(), step.state(), QUIET));
        boolean holds = beside.stream().allMatch(pos -> level.getBlockState(pos).canSurvive(level, pos))
                && steps.stream().allMatch(step -> step.state().canSurvive(level, step.to()));
        if (!holds) {
            back(level, steps, before);
            return false;
        }
        // Only now is the world told, so that shapes join up and redstone follows.
        tell(level, steps);
        return true;
    }

    private static void back(ServerLevel level, List<Journal.Step> steps, List<BlockState> before) {
        steps.forEach(step -> level.setBlock(step.to(), Blocks.AIR.defaultBlockState(), QUIET));
        for (int i = 0; i < steps.size(); i++) {
            level.setBlock(steps.get(i).from(), before.get(i), QUIET);
        }
    }

    private static void tell(ServerLevel level, List<Journal.Step> steps) {
        Set<BlockPos> touched = new LinkedHashSet<>();
        steps.forEach(step -> {
            touched.add(step.from());
            touched.add(step.to());
        });
        touched.forEach(pos -> tell(level, pos));
    }

    /** Tells a place and those around it that it changed. */
    static void tell(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        state.updateNeighbourShapes(level, pos, Block.UPDATE_CLIENTS);
        BlockState shaped = Block.updateFromNeighbourShapes(state, level, pos);
        if (shaped != state && !shaped.isAir()) {
            level.setBlock(pos, shaped, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        level.updateNeighborsAt(pos, state.getBlock());
        // The block itself too: a lamp carried away from its power has to hear of it.
        level.neighborChanged(pos, state.getBlock(), null);
    }

    /** How many blocks a group may be moved. */
    static int farthest(MinecraftServer server) {
        return Breathing.of(server).largestMove();
    }
}
