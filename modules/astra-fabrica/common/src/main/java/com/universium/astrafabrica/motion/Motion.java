package com.universium.astrafabrica.motion;

import net.minecraft.world.phys.AABB;
import com.universium.astrafabrica.Content;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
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
import org.jspecify.annotations.Nullable;

/**
 * Moves the group of a controller: all its blocks, or none of them. On the way their places are held by blocks that
 * cannot be seen; the real ones are there again when the group arrives.
 */
public final class Motion {
    /** Sets a block without telling its neighbours, so that nothing falls off half way through a movement. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    /** Four blocks a second, until the screen of the controller lets a speed be set. */
    private static final int TICKS_PER_BLOCK = 5;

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

    /** A signal came: starts the movement, and tells the owner why when it cannot. */
    static void follow(ServerLevel level, ControllerBlockEntity controller) {
        String no = move(level, controller);
        if (no == null) {
            return;
        }
        ServerPlayer owner = controller.owner() == null ? null
                : level.getServer().getPlayerList().getPlayer(controller.owner());
        if (owner != null) {
            owner.sendOverlayMessage(Component.translatable("astrafabrica.motion.stopped." + no));
        }
        // Whoever stands in the way will leave; the movement is tried again.
        if (no.equals("occupied")) {
            controller.ask(level.getGameTime() + 20);
        }
    }

    /**
     * Sets off to open a closed group or to close an open one, or turns a group on its way back. Null when it moved; else why not, as the end of a language key, and
     * then nothing changed.
     */
    public static @Nullable String move(ServerLevel level, ControllerBlockEntity controller) {
        // A scheduled tick of the first tick may get here before the loader's call does.
        start(level.getServer());
        controller.dropForeign(level);
        Moving on = controller.moving();
        if (on != null) {
            Moving back = on.back(level.getGameTime());
            if (!write(level, controller, back)) {
                return "journal";
            }
            controller.moving(back);
            return null;
        }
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
            if (!sources.contains(step.to()) && !level.getBlockState(step.to()).isAir()) {
                return "blocked";
            }
        }
        Set<BlockPos> solid = new HashSet<>();
        for (Journal.Step step : steps) {
            if (!level.getBlockState(step.from()).getCollisionShape(level, step.from()).isEmpty()) {
                solid.add(step.from());
            }
            if (!step.state().getCollisionShape(level, step.to()).isEmpty()) {
                solid.add(step.to());
            }
        }
        for (BlockPos pos : solid) {
            if (occupied(level, pos)) {
                return "occupied";
            }
        }
        List<BlockState> before = steps.stream().map(step -> level.getBlockState(step.from())).toList();
        // Whether all holds where it goes is found out by putting it there for a moment.
        if (!holds(level, steps, before)) {
            return "hangs";
        }
        Moving moving = new Moving(GlobalPos.of(level.dimension(), controller.getBlockPos()), level.getGameTime(),
                (int) Math.max(1, Math.round(Math.sqrt(offset.distSqr(Vec3i.ZERO)))) * TICKS_PER_BLOCK, open, steps);
        // Nothing is saved within a tick, so writing after the change is as safe as before it.
        BlockState held = Content.movingPart.get().defaultBlockState();
        Set<BlockPos> places = places(steps);
        places.forEach(pos -> level.setBlock(pos, held.setValue(MovingBlock.SOLID, solid.contains(pos)), QUIET));
        if (!write(level, controller, moving)) {
            steps.forEach(step -> level.setBlock(step.to(), Blocks.AIR.defaultBlockState(), QUIET));
            for (int i = 0; i < steps.size(); i++) {
                level.setBlock(steps.get(i).from(), before.get(i), QUIET);
            }
            return "journal";
        }
        places.forEach(pos -> tell(level, pos));
        controller.moving(moving);
        return null;
    }

    private static boolean write(ServerLevel level, ControllerBlockEntity controller, Moving moving) {
        return Journal.write(level.getServer(), new Journal.Movement(
                GlobalPos.of(level.dimension(), controller.getBlockPos()), moving.end(), moving.open(),
                moving.steps()));
    }

    /** Puts the real blocks where the group has arrived. */
    public static void finish(ServerLevel level, ControllerBlockEntity controller) {
        controller.dropForeign(level);
        Moving moving = controller.moving();
        if (moving == null) {
            return;
        }
        Map<BlockPos, BlockState> after = new HashMap<>();
        moving.steps().forEach(step -> after.put(step.to(), step.state()));
        Set<BlockPos> places = places(moving.steps());
        for (BlockPos pos : places) {
            BlockState there = level.getBlockState(pos);
            BlockState comes = after.getOrDefault(pos, Blocks.AIR.defaultBlockState());
            if (there.is(Content.movingPart.get()) || there.isAir()) {
                level.setBlock(pos, comes, QUIET);
            } else if (!comes.isAir()) {
                // A command put something here meanwhile; what arrives drops.
                Block.popResource(level, pos, new ItemStack(comes.getBlock()));
            }
        }
        controller.open(moving.open());
        controller.moving(null);
        places.forEach(pos -> tell(level, pos));
    }

    private static Set<BlockPos> places(List<Journal.Step> steps) {
        Set<BlockPos> places = new LinkedHashSet<>();
        steps.forEach(step -> {
            places.add(step.from());
            places.add(step.to());
        });
        return places;
    }

    /** Whether a held place would close around somebody. A full block that is there already holds nobody. */
    private static boolean occupied(ServerLevel level, BlockPos pos) {
        return !level.getBlockState(pos).isCollisionShapeFullBlock(level, pos) && !level.getEntitiesOfClass(
                LivingEntity.class, new AABB(pos), entity -> entity.isAlive() && !entity.isSpectator()).isEmpty();
    }

    /**
     * Whether nothing beside the blocks would lose its hold, and every one of them has one where it goes. The world is
     * left as it was.
     */
    private static boolean holds(ServerLevel level, List<Journal.Step> steps, List<BlockState> before) {
        Set<BlockPos> touched = places(steps);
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
        steps.forEach(step -> level.setBlock(step.from(), Blocks.AIR.defaultBlockState(), QUIET));
        steps.forEach(step -> level.setBlock(step.to(), step.state(), QUIET));
        boolean holds = beside.stream().allMatch(pos -> level.getBlockState(pos).canSurvive(level, pos))
                && steps.stream().allMatch(step -> step.state().canSurvive(level, step.to()));
        steps.forEach(step -> level.setBlock(step.to(), Blocks.AIR.defaultBlockState(), QUIET));
        for (int i = 0; i < steps.size(); i++) {
            level.setBlock(steps.get(i).from(), before.get(i), QUIET);
        }
        return holds;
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
