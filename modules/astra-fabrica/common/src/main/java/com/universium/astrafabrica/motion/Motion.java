package com.universium.astrafabrica.motion;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.air.Breathing;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Moves the group of a controller: all its blocks, or none of them. A group shifts into free space, or hides into the
 * floors marked for it. On the way places are held by blocks that cannot be seen; the real ones are there again when
 * the group arrives.
 */
public final class Motion {
    /** Sets a block without telling its neighbours, so that nothing falls off half way through a movement. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    /** Four blocks a second, until the screen of the controller lets a speed be set. */
    private static final int TICKS_PER_BLOCK = 5;

    private static final Set<MinecraftServer> STARTED = Collections.newSetFromMap(new WeakHashMap<>());

    /** Why nothing may move in a level, as the end of a language key, or null. A mod with moving places sets this. */
    public static Function<ServerLevel, @Nullable String> forbidden = level -> null;

    /** A movement ready to start, or why it cannot. */
    private record Planned(@Nullable String no, @Nullable Moving moving) {
        static Planned no(String why) {
            return new Planned(why, null);
        }
    }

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
     * Sets off to open a closed group or to close an open one, or turns a group on its way back. Null when it is on its
     * way; else why not, as the end of a language key, and then nothing changed.
     */
    public static @Nullable String move(ServerLevel level, ControllerBlockEntity controller) {
        // A scheduled tick of the first tick may get here before the loader's call does.
        start(level.getServer());
        controller.dropForeign(level);
        String no = forbidden.apply(level);
        if (no != null) {
            return no;
        }
        Moving on = controller.moving();
        if (on != null) {
            return turnBack(level, controller, on.back(level.getGameTime()));
        }
        Planned planned = !controller.open() ? controller.hides() ? hide(level, controller) : shift(level, controller)
                : controller.stored() != null && controller.stored().hides() ? unhide(level, controller)
                : shiftBack(level, controller);
        if (planned.no() != null) {
            return planned.no();
        }
        Moving moving = planned.moving();
        List<Change> all = moving.all();
        Set<BlockPos> solid = new LinkedHashSet<>();
        for (Change change : all) {
            if (!change.before().getCollisionShape(level, change.pos()).isEmpty()
                    && !change.before().is(Content.movingPart.get())
                    || !change.after().getCollisionShape(level, change.pos()).isEmpty()) {
                solid.add(change.pos());
            }
        }
        for (BlockPos pos : solid) {
            if (occupied(level, pos)) {
                return "occupied";
            }
        }
        // Whether all holds where it goes is found out by putting it there for a moment.
        if (!holds(level, all)) {
            return "hangs";
        }
        // Nothing is saved within a tick, so writing before the change is as safe as after it.
        if (!write(level, moving)) {
            return "journal";
        }
        if (!moving.open()) {
            moving.floors().forEach(floor -> level.setBlock(floor.pos(), floor.before(), QUIET));
        }
        BlockState held = Content.movingPart.get().defaultBlockState();
        moving.changes().forEach(change -> level.setBlock(change.pos(),
                held.setValue(MovingBlock.SOLID, solid.contains(change.pos())), QUIET));
        all.forEach(change -> tell(level, change.pos()));
        controller.moving(moving);
        return null;
    }

    private static @Nullable String turnBack(ServerLevel level, ControllerBlockEntity controller, Moving back) {
        if (!write(level, back)) {
            return "journal";
        }
        controller.moving(back);
        return null;
    }

    private static boolean write(ServerLevel level, Moving moving) {
        return Journal.write(level.getServer(), new Journal.Movement(moving.controller(), moving.end(), moving.open(),
                moving.all(), moving.opened()));
    }

    private static Planned moving(ServerLevel level, ControllerBlockEntity controller, int distance, boolean open,
                                  List<Moving.Drawn> drawn, List<Change> changes, List<Change> floors,
                                  Optional<Stored> opened) {
        return new Planned(null, new Moving(here(level, controller), level.getGameTime(),
                Math.max(1, distance) * TICKS_PER_BLOCK, open, drawn, changes, floors, opened));
    }

    private static GlobalPos here(ServerLevel level, ControllerBlockEntity controller) {
        return GlobalPos.of(level.dimension(), controller.getBlockPos());
    }

    /**
     * The blocks of the group as the world holds them, so many blocks from their closed places. What was broken is
     * gone; what was put in its place goes along if it can.
     */
    private static @Nullable String gather(ServerLevel level, ControllerBlockEntity controller, Vec3i moved,
                                           Map<BlockPos, BlockState> found) {
        for (BlockPos local : controller.group().blocks()) {
            BlockPos at = controller.world(local).offset(moved).immutable();
            if (!level.isLoaded(at)) {
                return "unloaded";
            }
            BlockState state = level.getBlockState(at);
            if (state.isAir()) {
                continue;
            }
            if (Movable.refusal(state, level, at) != null) {
                return "changed";
            }
            // A pressed button would stay pressed: its own timer stays behind.
            if (state.getBlock() instanceof ButtonBlock) {
                state = state.setValue(ButtonBlock.POWERED, false);
            }
            found.put(at, state);
        }
        return found.isEmpty() ? "empty" : null;
    }

    private static @Nullable String reachable(ServerLevel level, BlockPos pos) {
        return !level.isLoaded(pos) ? "unloaded" : level.isOutsideBuildHeight(pos) ? "outside" : null;
    }

    /** What each place of the sources and targets holds now and will hold. */
    private static List<Change> changes(ServerLevel level, Set<BlockPos> sources, Map<BlockPos, BlockState> after) {
        Set<BlockPos> places = new LinkedHashSet<>(sources);
        places.addAll(after.keySet());
        return places.stream().map(pos -> new Change(pos, level.getBlockState(pos),
                after.getOrDefault(pos, Blocks.AIR.defaultBlockState()))).toList();
    }

    private static Stored.Held held(Stored.Kind kind, BlockPos pos, BlockState state, @Nullable BlockPos other) {
        return new Stored.Held(kind, pos, state, Optional.ofNullable(other), Optional.empty());
    }

    private static Planned shift(ServerLevel level, ControllerBlockEntity controller) {
        Vec3i offset = controller.offset();
        Map<BlockPos, BlockState> sources = new LinkedHashMap<>();
        String no = gather(level, controller, Vec3i.ZERO, sources);
        if (no != null) {
            return Planned.no(no);
        }
        Map<BlockPos, BlockState> targets = new LinkedHashMap<>();
        List<Moving.Drawn> drawn = new ArrayList<>();
        List<Stored.Held> replaced = new ArrayList<>();
        List<Stored.Held> moved = new ArrayList<>();
        for (var source : sources.entrySet()) {
            BlockPos to = source.getKey().offset(offset);
            no = reachable(level, to);
            if (no != null) {
                return Planned.no(no);
            }
            BlockState there = level.getBlockState(to);
            if (!sources.containsKey(to) && !there.isAir()) {
                // Only what was marked, and still is what was marked, gives way.
                BlockState marked = controller.group().marks().get(controller.local(to));
                if (marked == null || !there.is(marked.getBlock()) || Movable.refusal(there, level, to) != null) {
                    return Planned.no("blocked");
                }
                replaced.add(held(Stored.Kind.REPLACED, to, there, null));
            }
            targets.put(to, source.getValue());
            drawn.add(new Moving.Drawn(source.getKey(), to, source.getValue(), Optional.empty()));
            moved.add(held(Stored.Kind.MOVED, source.getKey(), source.getValue(), to));
        }
        return moving(level, controller, controller.distance(), true, drawn,
                changes(level, sources.keySet(), targets), List.of(),
                replaced(level, controller, controller.distance(), moved, replaced));
    }

    /** A shifted group holds something only when it took the place of blocks. */
    private static Optional<Stored> replaced(ServerLevel level, ControllerBlockEntity controller, int distance,
                                             List<Stored.Held> moved, List<Stored.Held> replaced) {
        if (replaced.isEmpty()) {
            return Optional.empty();
        }
        List<Stored.Held> all = new ArrayList<>(moved);
        all.addAll(replaced);
        return Optional.of(new Stored(here(level, controller), controller.way(), distance, all));
    }

    private static Planned shiftBack(ServerLevel level, ControllerBlockEntity controller) {
        Vec3i offset = controller.offset();
        Map<BlockPos, BlockState> sources = new LinkedHashMap<>();
        String no = gather(level, controller, offset, sources);
        if (no != null) {
            return Planned.no(no);
        }
        Map<BlockPos, BlockState> targets = new LinkedHashMap<>();
        List<Moving.Drawn> drawn = new ArrayList<>();
        List<Stored.Held> moved = new ArrayList<>();
        for (var source : sources.entrySet()) {
            BlockPos to = source.getKey().subtract(offset);
            no = reachable(level, to);
            if (no != null) {
                return Planned.no(no);
            }
            if (!sources.containsKey(to) && !level.getBlockState(to).isAir()) {
                return Planned.no("blocked");
            }
            targets.put(to, source.getValue());
            drawn.add(new Moving.Drawn(source.getKey(), to, source.getValue(), Optional.empty()));
            moved.add(held(Stored.Kind.MOVED, to, source.getValue(), source.getKey()));
        }
        List<Stored.Held> replaced = controller.stored() == null ? List.of() : controller.stored().held().stream()
                .filter(one -> one.kind() == Stored.Kind.REPLACED).toList();
        Set<BlockPos> left = new LinkedHashSet<>(sources.keySet());
        for (Stored.Held one : replaced) {
            if (!level.isLoaded(one.pos())) {
                return Planned.no("unloaded");
            }
            if (!sources.containsKey(one.pos()) && !level.getBlockState(one.pos()).isAir()) {
                return Planned.no("blocked");
            }
            targets.put(one.pos(), one.state());
            left.add(one.pos());
        }
        return moving(level, controller, controller.distance(), false, drawn, changes(level, left, targets), List.of(),
                replaced(level, controller, controller.distance(), moved, replaced));
    }

    /**
     * Every block goes straight on until it is in a marked floor, with only air and blocks of the group before it. The
     * group goes as far as its farthest block needs.
     */
    private static Planned hide(ServerLevel level, ControllerBlockEntity controller) {
        Direction way = controller.way();
        Map<BlockPos, BlockState> sources = new LinkedHashMap<>();
        String no = gather(level, controller, Vec3i.ZERO, sources);
        if (no != null) {
            return Planned.no(no);
        }
        int most = farthest(level.getServer());
        int distance = 0;
        Map<BlockPos, BlockPos> into = new LinkedHashMap<>();
        Map<BlockPos, BlockState> floors = new LinkedHashMap<>();
        Map<BlockPos, BlockState> edges = new LinkedHashMap<>();
        Map<BlockPos, Integer> nearest = new LinkedHashMap<>();
        for (var source : sources.entrySet()) {
            BlockPos floor = null;
            int far = 1;
            for (; far <= most; far++) {
                BlockPos next = source.getKey().relative(way, far);
                if (sources.containsKey(next)) {
                    continue;
                }
                if (!level.isLoaded(next)) {
                    return Planned.no("unloaded");
                }
                if (controller.group().marks().containsKey(controller.local(next))) {
                    floor = next;
                    break;
                }
                if (!level.getBlockState(next).isAir()) {
                    return Planned.no("blocked");
                }
            }
            if (floor == null) {
                return Planned.no("no_floor");
            }
            BlockState state = level.getBlockState(floor);
            if (Movable.refusal(state, level, floor) != null || !state.isCollisionShapeFullBlock(level, floor)) {
                return Planned.no("bad_floor");
            }
            into.put(source.getKey(), floor);
            floors.put(floor, state);
            distance = Math.max(distance, far);
            if (far < nearest.getOrDefault(floor, Integer.MAX_VALUE)) {
                nearest.put(floor, far);
                edges.put(floor, source.getValue());
            }
        }
        List<Moving.Drawn> drawn = new ArrayList<>();
        List<Stored.Held> held = new ArrayList<>();
        for (var source : sources.entrySet()) {
            BlockPos floor = into.get(source.getKey());
            drawn.add(new Moving.Drawn(source.getKey(), source.getKey().relative(way, distance), source.getValue(),
                    Optional.of(floor)));
            held.add(held(Stored.Kind.HIDDEN, source.getKey(), source.getValue(), floor));
        }
        BlockState folded = Content.folded.get().defaultBlockState();
        floors.forEach((pos, state) -> held.add(new Stored.Held(Stored.Kind.FLOOR, pos, state, Optional.empty(),
                Optional.of(edges.get(pos)))));
        return moving(level, controller, distance, true, drawn, changes(level, sources.keySet(), Map.of()),
                floors.entrySet().stream().map(floor -> new Change(floor.getKey(), floor.getValue(), folded)).toList(),
                Optional.of(new Stored(here(level, controller), way, distance, held)));
    }

    private static Planned unhide(ServerLevel level, ControllerBlockEntity controller) {
        Stored stored = controller.stored();
        List<Moving.Drawn> drawn = new ArrayList<>();
        Map<BlockPos, BlockState> targets = new LinkedHashMap<>();
        List<Change> floors = new ArrayList<>();
        BlockState folded = Content.folded.get().defaultBlockState();
        for (Stored.Held one : stored.held()) {
            if (!level.isLoaded(one.pos())) {
                return Planned.no("unloaded");
            }
            BlockState there = level.getBlockState(one.pos());
            if (one.kind() == Stored.Kind.HIDDEN) {
                if (!there.isAir()) {
                    return Planned.no("blocked");
                }
                targets.put(one.pos(), one.state());
                drawn.add(new Moving.Drawn(one.pos().relative(stored.way(), stored.distance()), one.pos(), one.state(),
                        one.other()));
            } else if (one.kind() == Stored.Kind.FLOOR) {
                if (!there.is(Content.folded.get()) && !there.isAir()) {
                    return Planned.no("blocked");
                }
                floors.add(new Change(one.pos(), one.state(), folded));
            }
        }
        return moving(level, controller, stored.distance(), false, drawn, changes(level, Set.of(), targets), floors,
                Optional.of(stored));
    }

    /** Puts the real blocks where the group has arrived, or turns it back when a floor it needs is gone. */
    public static void finish(ServerLevel level, ControllerBlockEntity controller) {
        controller.dropForeign(level);
        Moving moving = controller.moving();
        if (moving == null) {
            return;
        }
        if (moving.open() && moving.floors().stream().anyMatch(floor -> {
            BlockState there = level.getBlockState(floor.pos());
            return !there.is(floor.before().getBlock()) || Movable.refusal(there, level, floor.pos()) != null;
        })) {
            // The floors were never taken, so the way back leaves them alone.
            Moving back = moving.back(level.getGameTime());
            turnBack(level, controller, new Moving(back.controller(), back.start(), back.duration(), false,
                    back.drawn(), back.changes(), List.of(), Optional.empty()));
            return;
        }
        for (Change change : moving.changes()) {
            BlockState there = level.getBlockState(change.pos());
            if (there.is(Content.movingPart.get()) || there.isAir()) {
                level.setBlock(change.pos(), change.after(), QUIET);
            } else if (!change.after().isAir()) {
                // A command put something here meanwhile; what arrives drops.
                drop(level, change.pos(), change.after());
            }
        }
        if (moving.open()) {
            moving.floors().forEach(floor -> level.setBlock(floor.pos(), floor.after(), QUIET));
        }
        controller.settle(moving.open(), moving.open() ? moving.opened().orElse(null) : null);
        moving.all().forEach(change -> tell(level, change.pos()));
    }

    /** The controller is going: what moves arrives, and what it holds goes back into the world. */
    static void broken(ServerLevel level, ControllerBlockEntity controller) {
        controller.dropForeign(level);
        // Twice at most: a movement that turns back at the last moment has no floors to turn it again.
        finish(level, controller);
        finish(level, controller);
        Stored stored = controller.stored();
        if (stored != null) {
            controller.settle(false, null);
            release(level, stored);
        }
    }

    /**
     * Closes at once what no controller will close any more. A block whose place is taken, or where somebody stands,
     * drops there.
     */
    static void release(ServerLevel level, Stored stored) {
        List<Change> done = new ArrayList<>();
        // Shifted blocks leave their places first, so that what stood there can return.
        Map<Stored.Held, BlockState> lifted = new LinkedHashMap<>();
        for (Stored.Held one : stored.held()) {
            if (one.kind() == Stored.Kind.MOVED) {
                BlockPos at = one.other().orElseThrow();
                BlockState there = level.getBlockState(at);
                if (!there.isAir() && Movable.refusal(there, level, at) == null) {
                    done.add(new Change(at, there, Blocks.AIR.defaultBlockState()));
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), QUIET);
                    lifted.put(one, there);
                }
            }
        }
        for (Stored.Held one : stored.held()) {
            BlockState state = one.kind() == Stored.Kind.MOVED ? lifted.get(one) : one.state();
            if (state == null) {
                continue;
            }
            BlockState there = level.getBlockState(one.pos());
            boolean free = there.isAir() || one.kind() == Stored.Kind.FLOOR && there.is(Content.folded.get());
            if (free && (state.getCollisionShape(level, one.pos()).isEmpty() || !occupied(level, one.pos()))) {
                done.add(new Change(one.pos(), there, state));
                level.setBlock(one.pos(), state, QUIET);
            } else {
                drop(level, one.pos(), state);
            }
        }
        // Each place once, as it was at first and as it is now.
        Map<BlockPos, Change> net = new LinkedHashMap<>();
        done.forEach(change -> net.merge(change.pos(), change,
                (first, then) -> new Change(first.pos(), first.before(), then.after())));
        Journal.write(level.getServer(), new Journal.Movement(stored.controller(), level.getGameTime(), false,
                List.copyOf(net.values()), Optional.empty()));
        net.keySet().forEach(pos -> tell(level, pos));
    }

    private static void drop(ServerLevel level, BlockPos pos, BlockState state) {
        boolean two = state.hasProperty(SlabBlock.TYPE) && state.getValue(SlabBlock.TYPE) == SlabType.DOUBLE;
        Block.popResource(level, pos, new ItemStack(state.getBlock(), two ? 2 : 1));
    }

    /** Whether a held place would close around somebody. A full block that is there already holds nobody. */
    private static boolean occupied(ServerLevel level, BlockPos pos) {
        return !level.getBlockState(pos).isCollisionShapeFullBlock(level, pos) && !level.getEntitiesOfClass(
                LivingEntity.class, new AABB(pos), entity -> entity.isAlive() && !entity.isSpectator()).isEmpty();
    }

    /**
     * Whether nothing beside the changed places would lose its hold, and every block put has one. The world is left as
     * it was.
     */
    private static boolean holds(ServerLevel level, List<Change> changes) {
        Set<BlockPos> touched = new LinkedHashSet<>();
        changes.forEach(change -> touched.add(change.pos()));
        List<BlockPos> beside = new ArrayList<>();
        for (BlockPos pos : touched) {
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                BlockState state = level.getBlockState(next);
                if (!touched.contains(next) && !state.isAir() && state.canSurvive(level, next)) {
                    beside.add(next);
                }
            }
        }
        changes.forEach(change -> level.setBlock(change.pos(), Blocks.AIR.defaultBlockState(), QUIET));
        changes.forEach(change -> level.setBlock(change.pos(), change.after(), QUIET));
        boolean holds = beside.stream().allMatch(pos -> level.getBlockState(pos).canSurvive(level, pos))
                && changes.stream().allMatch(change -> change.after().isAir()
                        || change.after().canSurvive(level, change.pos()));
        changes.forEach(change -> level.setBlock(change.pos(), Blocks.AIR.defaultBlockState(), QUIET));
        changes.forEach(change -> level.setBlock(change.pos(), change.before(), QUIET));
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
