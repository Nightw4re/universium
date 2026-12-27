package com.universium.astrafabrica.motion;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.air.Breathing;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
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
        Planned planned = controller.open() ? closing(level, controller) : opening(level, controller);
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

    private static GlobalPos here(ServerLevel level, ControllerBlockEntity controller) {
        return GlobalPos.of(level.dimension(), controller.getBlockPos());
    }

    /**
     * The blocks of a group as the world holds them, so many blocks from their closed places. What was broken is gone;
     * what was put in its place goes along if it can.
     */
    private static @Nullable String gather(ServerLevel level, ControllerBlockEntity controller,
                                           ControllerBlockEntity.Group group, Vec3i moved,
                                           Map<BlockPos, BlockState> found) {
        for (BlockPos local : group.blocks()) {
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
        return null;
    }

    private static @Nullable String reachable(ServerLevel level, BlockPos pos) {
        return !level.isLoaded(pos) ? "unloaded" : level.isOutsideBuildHeight(pos) ? "outside" : null;
    }

    private static Stored.Held held(Stored.Kind kind, BlockPos pos, BlockState state, @Nullable BlockPos other) {
        return new Stored.Held(kind, pos, state, Optional.ofNullable(other), Optional.empty());
    }

    /** What all the groups of a controller do in one movement, gathered group by group. */
    private static final class Plan {
        /** Places that are left, and what is put where. */
        final Set<BlockPos> left = new LinkedHashSet<>();
        final Map<BlockPos, BlockState> put = new LinkedHashMap<>();
        final List<Moving.Drawn> drawn = new ArrayList<>();
        final Map<BlockPos, Change> floors = new LinkedHashMap<>();
        final List<Stored.Part> parts = new ArrayList<>();

        void draw(BlockPos from, BlockPos to, BlockState state, @Nullable BlockPos floor,
                  ControllerBlockEntity.Group group, int distance, Direction way) {
            drawn.add(new Moving.Drawn(from, to, state, Optional.ofNullable(floor), group.delay(),
                    distance * group.speed(), way));
        }

        Planned moving(ServerLevel level, ControllerBlockEntity controller, boolean open) {
            if (drawn.isEmpty()) {
                return Planned.no("empty");
            }
            int total = drawn.stream().mapToInt(one -> one.delay() + one.length()).max().orElseThrow();
            // Closing is opening with time running backwards.
            List<Moving.Drawn> timed = open ? drawn : drawn.stream().map(one -> new Moving.Drawn(one.from(), one.to(),
                    one.state(), one.floor(), total - one.delay() - one.length(), one.length(), one.way())).toList();
            Set<BlockPos> places = new LinkedHashSet<>(left);
            places.addAll(put.keySet());
            List<Change> changes = places.stream().map(pos -> new Change(pos, level.getBlockState(pos),
                    put.getOrDefault(pos, Blocks.AIR.defaultBlockState()))).toList();
            Optional<Stored> opened = parts.isEmpty() ? Optional.empty()
                    : Optional.of(new Stored(here(level, controller), parts));
            return new Planned(null, new Moving(here(level, controller), level.getGameTime(), total, open, timed,
                    changes, List.copyOf(floors.values()), opened));
        }
    }

    private static Planned opening(ServerLevel level, ControllerBlockEntity controller) {
        List<ControllerBlockEntity.Group> groups = controller.groups();
        List<Map<BlockPos, BlockState>> sources = new ArrayList<>();
        Plan plan = new Plan();
        for (ControllerBlockEntity.Group group : groups) {
            Map<BlockPos, BlockState> found = new LinkedHashMap<>();
            String no = gather(level, controller, group, Vec3i.ZERO, found);
            if (no != null) {
                return Planned.no(no);
            }
            sources.add(found);
            plan.left.addAll(found.keySet());
        }
        for (int i = 0; i < groups.size(); i++) {
            if (sources.get(i).isEmpty()) {
                continue;
            }
            String no = groups.get(i).hides() ? hide(level, controller, i, sources.get(i), plan)
                    : shift(level, controller, i, sources.get(i), plan);
            if (no != null) {
                return Planned.no(no);
            }
        }
        String no = apart(level, controller, plan);
        return no != null ? Planned.no(no) : plan.moving(level, controller, true);
    }

    /**
     * Every picked block of a shifting group, there or not, is looked for at its open place when closing. So no two may
     * share that place, and where a block is missing, nothing that stays may be taken for it later.
     */
    private static @Nullable String apart(ServerLevel level, ControllerBlockEntity controller, Plan plan) {
        Set<BlockPos> ends = new HashSet<>();
        for (ControllerBlockEntity.Group group : controller.groups()) {
            if (group.hides()) {
                continue;
            }
            for (BlockPos local : group.blocks()) {
                BlockPos end = controller.world(local).offset(controller.offset(group)).immutable();
                if (!ends.add(end) || plan.floors.containsKey(end)) {
                    return "collide";
                }
                if (!plan.put.containsKey(end) && !plan.left.contains(end) && !level.getBlockState(end).isAir()) {
                    return "blocked";
                }
            }
        }
        return null;
    }

    private static @Nullable String shift(ServerLevel level, ControllerBlockEntity controller, int index,
                                          Map<BlockPos, BlockState> sources, Plan plan) {
        ControllerBlockEntity.Group group = controller.groups().get(index);
        Vec3i offset = controller.offset(group);
        List<Stored.Held> moved = new ArrayList<>();
        List<Stored.Held> replaced = new ArrayList<>();
        for (var source : sources.entrySet()) {
            BlockPos to = source.getKey().offset(offset);
            String no = reachable(level, to);
            if (no != null) {
                return no;
            }
            if (plan.put.containsKey(to) || plan.floors.containsKey(to)) {
                return "collide";
            }
            BlockState there = level.getBlockState(to);
            if (!plan.left.contains(to) && !there.isAir()) {
                // Only what was marked, and still is what was marked, gives way.
                BlockState marked = group.marks().get(controller.local(to));
                if (marked == null || !there.is(marked.getBlock()) || Movable.refusal(there, level, to) != null) {
                    return "blocked";
                }
                replaced.add(held(Stored.Kind.REPLACED, to, there, null));
            }
            plan.put.put(to, source.getValue());
            plan.draw(source.getKey(), to, source.getValue(), null, group, group.distance(), controller.way(group));
            moved.add(held(Stored.Kind.MOVED, source.getKey(), source.getValue(), to));
        }
        keep(controller, index, plan, moved, replaced);
        return null;
    }

    /** A shifted group holds something only when it took the place of blocks. */
    private static void keep(ControllerBlockEntity controller, int index, Plan plan, List<Stored.Held> moved,
                             List<Stored.Held> replaced) {
        if (replaced.isEmpty()) {
            return;
        }
        ControllerBlockEntity.Group group = controller.groups().get(index);
        List<Stored.Held> all = new ArrayList<>(moved);
        all.addAll(replaced);
        plan.parts.add(new Stored.Part(index, controller.way(group), group.distance(), all));
    }

    /**
     * Every block goes straight on until it is in a marked floor, with only air and blocks of the group before it. The
     * group goes as far as its farthest block needs.
     */
    private static @Nullable String hide(ServerLevel level, ControllerBlockEntity controller, int index,
                                         Map<BlockPos, BlockState> sources, Plan plan) {
        ControllerBlockEntity.Group group = controller.groups().get(index);
        Direction way = controller.way(group);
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
                    return "unloaded";
                }
                if (group.marks().containsKey(controller.local(next))) {
                    floor = next;
                    break;
                }
                if (!level.getBlockState(next).isAir()) {
                    return "blocked";
                }
            }
            if (floor == null) {
                return "no_floor";
            }
            if (plan.floors.containsKey(floor) || plan.put.containsKey(floor)) {
                return "collide";
            }
            BlockState state = level.getBlockState(floor);
            if (Movable.refusal(state, level, floor) != null || !state.isCollisionShapeFullBlock(level, floor)) {
                return "bad_floor";
            }
            into.put(source.getKey(), floor);
            floors.put(floor, state);
            distance = Math.max(distance, far);
            if (far < nearest.getOrDefault(floor, Integer.MAX_VALUE)) {
                nearest.put(floor, far);
                edges.put(floor, source.getValue());
            }
        }
        List<Stored.Held> held = new ArrayList<>();
        for (var source : sources.entrySet()) {
            BlockPos floor = into.get(source.getKey());
            plan.draw(source.getKey(), source.getKey().relative(way, distance), source.getValue(), floor, group,
                    distance, way);
            held.add(held(Stored.Kind.HIDDEN, source.getKey(), source.getValue(), floor));
        }
        BlockState folded = Content.folded.get().defaultBlockState();
        floors.forEach((pos, state) -> {
            held.add(new Stored.Held(Stored.Kind.FLOOR, pos, state, Optional.empty(), Optional.of(edges.get(pos))));
            plan.floors.put(pos, new Change(pos, state, folded));
        });
        plan.parts.add(new Stored.Part(index, way, distance, held));
        return null;
    }

    private static Planned closing(ServerLevel level, ControllerBlockEntity controller) {
        List<ControllerBlockEntity.Group> groups = controller.groups();
        Stored stored = controller.stored();
        List<Map<BlockPos, BlockState>> sources = new ArrayList<>();
        Plan plan = new Plan();
        for (int i = 0; i < groups.size(); i++) {
            Map<BlockPos, BlockState> found = new LinkedHashMap<>();
            // A hidden group is in no place of the world.
            if (!groups.get(i).hides()) {
                String no = gather(level, controller, groups.get(i), controller.offset(groups.get(i)), found);
                if (no != null) {
                    return Planned.no(no);
                }
            }
            sources.add(found);
            plan.left.addAll(found.keySet());
        }
        for (int i = 0; i < groups.size(); i++) {
            Stored.Part part = stored == null ? null : stored.part(i);
            String no = part != null && part.hides() ? unhide(level, controller, part, plan)
                    : shiftBack(level, controller, i, sources.get(i), part, plan);
            if (no != null) {
                return Planned.no(no);
            }
        }
        return plan.moving(level, controller, false);
    }

    private static @Nullable String shiftBack(ServerLevel level, ControllerBlockEntity controller, int index,
                                              Map<BlockPos, BlockState> sources, Stored.@Nullable Part part,
                                              Plan plan) {
        ControllerBlockEntity.Group group = controller.groups().get(index);
        Vec3i offset = controller.offset(group);
        List<Stored.Held> moved = new ArrayList<>();
        for (var source : sources.entrySet()) {
            BlockPos to = source.getKey().subtract(offset);
            String no = reachable(level, to);
            if (no != null) {
                return no;
            }
            if (plan.put.containsKey(to)) {
                return "collide";
            }
            if (!plan.left.contains(to) && !level.getBlockState(to).isAir()) {
                return "blocked";
            }
            plan.put.put(to, source.getValue());
            plan.draw(source.getKey(), to, source.getValue(), null, group, group.distance(), controller.way(group));
            moved.add(held(Stored.Kind.MOVED, to, source.getValue(), source.getKey()));
        }
        if (part == null) {
            return null;
        }
        List<Stored.Held> replaced = part.held().stream().filter(one -> one.kind() == Stored.Kind.REPLACED).toList();
        for (Stored.Held one : replaced) {
            if (!level.isLoaded(one.pos())) {
                return "unloaded";
            }
            if (plan.put.containsKey(one.pos())) {
                return "collide";
            }
            if (!plan.left.contains(one.pos()) && !level.getBlockState(one.pos()).isAir()) {
                return "blocked";
            }
            plan.put.put(one.pos(), one.state());
            plan.left.add(one.pos());
        }
        keep(controller, index, plan, moved, replaced);
        return null;
    }

    private static @Nullable String unhide(ServerLevel level, ControllerBlockEntity controller, Stored.Part part,
                                           Plan plan) {
        ControllerBlockEntity.Group group = controller.groups().get(part.group());
        BlockState folded = Content.folded.get().defaultBlockState();
        for (Stored.Held one : part.held()) {
            if (!level.isLoaded(one.pos())) {
                return "unloaded";
            }
            BlockState there = level.getBlockState(one.pos());
            if (one.kind() == Stored.Kind.HIDDEN) {
                if (plan.put.containsKey(one.pos())) {
                    return "collide";
                }
                // Another group may be there now and leaving.
                if (!there.isAir() && !plan.left.contains(one.pos())) {
                    return "blocked";
                }
                plan.put.put(one.pos(), one.state());
                plan.draw(one.pos().relative(part.way(), part.distance()), one.pos(), one.state(),
                        one.other().orElseThrow(), group, part.distance(), part.way());
            } else if (one.kind() == Stored.Kind.FLOOR) {
                if (!there.is(Content.folded.get()) && !there.isAir()) {
                    return "blocked";
                }
                plan.floors.put(one.pos(), new Change(one.pos(), one.state(), folded));
            }
        }
        plan.parts.add(part);
        return null;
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
            // Closing leaves floors alone; a signal on the way back can send it forth again, floors and all.
            turnBack(level, controller, moving.back(level.getGameTime()));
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
        List<Stored.Held> all = stored.parts().stream().flatMap(part -> part.held().stream()).toList();
        for (Stored.Held one : all) {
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
        for (Stored.Held one : all) {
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
                List.copyOf(net.values()), Optional.of(stored)));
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
