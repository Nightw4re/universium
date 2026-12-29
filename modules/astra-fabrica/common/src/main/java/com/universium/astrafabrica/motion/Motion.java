package com.universium.astrafabrica.motion;

import com.universium.astrafabrica.camo.Camouflage;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.api.Movers;
import com.universium.astrafabrica.core.Spin;
import com.universium.astrafabrica.air.Breathing;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.StairsShape;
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

    /** A movement ready to start, or why it cannot. */
    private record Planned(@Nullable String no, @Nullable Moving moving, List<BlockPos> blocking) {
        /** As many obstacles are shown. */
        private static final int SHOWN = 64;

        Planned(@Nullable String no, @Nullable Moving moving) {
            this(no, moving, List.of());
        }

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

    /** The reasons with words of their own; a rule of another mod may give any. */
    static final List<String> REASONS = List.of("unloaded", "changed", "empty", "collide", "blocked", "far",
            "no_floor", "bad_floor", "one_slat", "no_hinge", "shape", "outside", "aboard", "occupied", "hangs",
            "journal", "claimed", "other");

    static String known(String why) {
        return REASONS.contains(why) ? why : "other";
    }

    /** A signal came: starts the movement, and tells the owner why when it cannot. */
    static void follow(ServerLevel level, ControllerBlockEntity controller) {
        boolean spins = controller.groups().stream()
                .anyMatch(group -> group.kind() == ControllerBlockEntity.Kind.SPIN);
        String no = null;
        if (spins && controller.powered()) {
            no = spin(level, controller);
        }
        // With nothing but spinning groups there is nothing to open. A held one moves only to agree with its signal.
        boolean headed = controller.moving() != null ? controller.moving().open() : controller.open();
        if ((!controller.held() || headed != controller.powered())
                && (!spins || controller.open() || controller.moving() != null || controller.groups().stream()
                .anyMatch(group -> !group.kind().stays() && !group.blocks().isEmpty()))) {
            String stopped = move(level, controller);
            no = stopped != null ? stopped : no;
        }
        if (no == null) {
            return;
        }
        ServerPlayer owner = controller.owner() == null ? null
                : level.getServer().getPlayerList().getPlayer(controller.owner());
        if (owner != null) {
            owner.sendOverlayMessage(Component.translatable("astrafabrica.motion.stopped." + known(no)));
            for (BlockPos pos : controller.blocking()) {
                level.sendParticles(owner, new DustParticleOptions(0xFF3030, 2.0F), false, false, pos.getX() + 0.5,
                        pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0);
            }
        }
        // Whoever stands in the way will leave; the movement is tried again.
        if (no.equals("occupied")) {
            controller.ask(level.getGameTime() + 20);
        }
    }

    /**
     * What opening a closed controller would do, without doing it. Who stands in the way and what would not hold where
     * it goes is only found out by moving.
     */
    static Preview preview(ServerLevel level, ControllerBlockEntity controller, ControllerMenu menu) {
        if (controller.busy()) {
            menu.reason(null);
            return Preview.of(List.of(), List.of(), controller);
        }
        String no = Movers.refusal(level, controller.owner(), List.of(controller.getBlockPos()));
        List<Moving.Drawn> drawn = List.of();
        List<BlockPos> blocking = List.of();
        boolean spinsOnly = controller.groups().stream()
                .allMatch(group -> group.blocks().isEmpty() || group.kind().stays())
                && controller.groups().stream().anyMatch(group -> !group.blocks().isEmpty());
        if (no == null && !spinsOnly) {
            Planned planned = opening(level, controller);
            no = planned.no();
            blocking = planned.blocking();
            if (planned.moving() != null) {
                drawn = planned.moving().drawn();
                no = Movers.refusal(level, controller.owner(),
                        planned.moving().all().stream().map(Change::pos).toList());
            }
        }
        if (no == null && controller.groups().stream().anyMatch(group -> group.kind() == ControllerBlockEntity.Kind.SPIN
                && !group.blocks().isEmpty() && group.marks().size() != 1)) {
            no = "no_hinge";
        }
        menu.reason(no);
        return Preview.of(drawn, blocking, controller);
    }

    /** Whether a state is a block of the world, not air or a stand-in of this mod. */
    static boolean real(BlockState state) {
        return !state.isAir() && !state.is(Content.movingPart.get()) && !state.is(Content.folded.get());
    }

    /** How long a turn of a spinning group takes: four blocks for each quarter. */
    private static int period(ControllerBlockEntity.Group group) {
        return Math.max(1, 16 * group.speed());
    }

    /** The spinning groups of a controller that have a hinge, as clients draw them; none while they stand. */
    static List<View.Spinner> spinners(ControllerBlockEntity controller) {
        if (!controller.spinning()) {
            return List.of();
        }
        return controller.groups().stream()
                .filter(group -> group.kind() == ControllerBlockEntity.Kind.SPIN && group.marks().size() == 1
                        && !group.blocks().isEmpty())
                .map(group -> new View.Spinner(
                        controller.world(group.marks().keySet().iterator().next()).asLong(), controller.way(group),
                        group.blocks().stream().mapToLong(pos -> controller.world(pos).asLong()).toArray(),
                        period(group), controller.spinSince(), controller.spinStop()))
                .toList();
    }

    /** A signal for the spinning groups: they start, or give up a stop they have not begun. */
    static @Nullable String spin(ServerLevel level, ControllerBlockEntity controller) {
        List<BlockPos> places = new ArrayList<>(List.of(controller.getBlockPos()));
        controller.groups().stream().filter(group -> group.kind() == ControllerBlockEntity.Kind.SPIN)
                .forEach(group -> group.blocks().forEach(local -> places.add(controller.world(local))));
        String no = Movers.refusal(level, controller.owner(), places);
        if (no != null) {
            return no;
        }
        if (controller.spinning()) {
            // Once slowing down it stops first; spun() starts it again.
            long passed = level.getGameTime() - controller.spinSince();
            if (controller.spinStop() != Spin.RUNNING && passed <= slowsAt(controller)) {
                controller.spin(controller.spinSince(), Spin.RUNNING);
            }
            return null;
        }
        boolean any = false;
        for (ControllerBlockEntity.Group group : controller.groups()) {
            if (!group.kind().stays() || group.blocks().isEmpty()) {
                continue;
            }
            if (group.marks().size() != 1) {
                return "no_hinge";
            }
            any = true;
        }
        if (!any) {
            return "empty";
        }
        controller.spin(level.getGameTime(), Spin.RUNNING);
        return null;
    }

    /** The first tick after the start at which one of the groups would begin to slow down. */
    private static long slowsAt(ControllerBlockEntity controller) {
        return spinners(controller).stream().mapToLong(one -> Spin.brakes(one.stop(), one.period())).min().orElse(0);
    }

    /** Every tick while spinning: tells it to stop when the signal is gone, and ends it when all stand. */
    static void spun(ServerLevel level, ControllerBlockEntity controller) {
        long passed = level.getGameTime() - controller.spinSince();
        if (controller.spinStop() == Spin.RUNNING) {
            if (!controller.powered()) {
                controller.spin(controller.spinSince(), passed);
            }
            return;
        }
        long end = spinners(controller).stream().mapToLong(one -> Spin.ends(one.stop(), one.period())).max().orElse(0);
        if (passed >= end) {
            controller.spin(-1, Spin.RUNNING);
            if (controller.powered()) {
                spin(level, controller);
            }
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
        String no = Movers.refusal(level, controller.owner(), List.of(controller.getBlockPos()));
        if (no != null) {
            return no;
        }
        Moving on = controller.moving();
        if (on != null) {
            return turnBack(level, controller, on.back(level.getGameTime()));
        }
        Planned planned = controller.open() ? closing(level, controller) : opening(level, controller);
        controller.blocking(planned.blocking());
        if (planned.no() != null) {
            return planned.no();
        }
        Moving moving = planned.moving();
        List<Change> all = moving.all();
        no = Movers.refusal(level, controller.owner(), all.stream().map(Change::pos).toList());
        if (no != null) {
            return no;
        }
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
        if (!Claims.allow(level, controller, all)) {
            return "claimed";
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
            if (disguised(level, at)) {
                return "disguised";
            }
            found.put(at, carried(state));
        }
        return null;
    }

    /** A look belongs to its place, so a block that would leave it is not moved. A turret moves none. */
    private static boolean disguised(ServerLevel level, BlockPos pos) {
        return Camouflage.look(level, pos) != null;
    }

    /** A block as it is taken along. A pressed button would stay pressed: its own timer stays behind. */
    private static BlockState carried(BlockState state) {
        return state.getBlock() instanceof ButtonBlock ? state.setValue(ButtonBlock.POWERED, false) : state;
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
        /** Where the real blocks of telescopes end, which closing reads. */
        final Set<BlockPos> ends = new HashSet<>();
        /** What stands where a group would go. */
        final Set<BlockPos> blocking = new LinkedHashSet<>();
        /** The ways already worked out: blocks along one axis share theirs. */
        final Map<BlockPos, List<BlockPos>> paths = new HashMap<>();

        void draw(BlockPos from, BlockPos to, BlockState state, @Nullable BlockPos floor,
                  ControllerBlockEntity.Group group, int distance, Direction way) {
            drawn.add(new Moving.Drawn(from, to, state, Optional.ofNullable(floor), group.delay(),
                    distance * group.speed(), way));
        }

        Planned moving(ServerLevel level, ControllerBlockEntity controller, boolean open) {
            // Closing goes ahead with nothing left to carry: the group must not stay open for good.
            if (drawn.isEmpty() && open) {
                return Planned.no("empty");
            }
            int total = drawn.stream().mapToInt(one -> one.delay() + one.length()).max().orElse(1);
            // Closing is opening with time running backwards.
            List<Moving.Drawn> timed = open ? drawn : drawn.stream().map(one -> new Moving.Drawn(one.from(), one.to(),
                    one.state(), one.floor(), total - one.delay() - one.length(), one.length(), one.way(), one.lag(),
                    one.slat(), one.turn())).toList();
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
            // Spinning blocks stay where they are.
            String no = group.kind().stays() ? null
                    : gather(level, controller, group, Vec3i.ZERO, found);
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
            String no = switch (groups.get(i).kind()) {
                case SPIN, AIM -> null;
                case SHIFT -> shift(level, controller, i, sources.get(i), plan);
                case HIDE -> hide(level, controller, i, sources.get(i), plan);
                case TELESCOPE -> telescope(level, controller, i, sources.get(i), plan);
                case ROTATE -> rotate(level, controller, i, sources.get(i), plan);
            };
            if (no != null) {
                return new Planned(no, null, plan.blocking.stream().limit(Planned.SHOWN).toList());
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
        Set<BlockPos> ends = new HashSet<>(plan.ends);
        for (ControllerBlockEntity.Group group : controller.groups()) {
            Turn turn = group.kind() == ControllerBlockEntity.Kind.ROTATE ? turn(controller, group) : null;
            if (group.kind() != ControllerBlockEntity.Kind.SHIFT && turn == null) {
                continue;
            }
            for (BlockPos local : group.blocks()) {
                BlockPos closed = controller.world(local);
                BlockPos end = turn == null ? closed.offset(controller.offset(group)).immutable()
                        : turn.of(closed).immutable();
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
            if (Movable.refusal(state, level, floor) != null || disguised(level, floor)
                    || !state.isCollisionShapeFullBlock(level, floor)) {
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

    /**
     * The rows of the group, across its way, are slats. They set off together and each stops at the slat at the end.
     * There the block of the slat nearest the end stays real and the rest are kept; with floors marked ahead the whole
     * column goes on into them.
     */
    private static @Nullable String telescope(ServerLevel level, ControllerBlockEntity controller, int index,
                                              Map<BlockPos, BlockState> sources, Plan plan) {
        ControllerBlockEntity.Group group = controller.groups().get(index);
        Direction way = controller.way(group);
        int thickness = group.thickness();
        int front = sources.keySet().stream().mapToInt(pos -> along(pos, way)).max().orElseThrow();
        Map<BlockPos, Integer> slats = new LinkedHashMap<>();
        sources.keySet().forEach(pos -> slats.put(pos, (front - along(pos, way)) / thickness));
        int last = slats.values().stream().mapToInt(Integer::intValue).max().orElseThrow();
        if (last == 0) {
            return "one_slat";
        }
        // Of the blocks that meet in an end cell, the one of the slat nearest the end.
        Map<BlockPos, BlockPos> stays = new LinkedHashMap<>();
        slats.forEach((pos, slat) -> stays.merge(pos.relative(way, slat * thickness), pos,
                (one, other) -> slats.get(one) <= slats.get(other) ? one : other));
        for (BlockPos end : stays.keySet()) {
            String no = reachable(level, end);
            if (no != null) {
                return no;
            }
            if (plan.put.containsKey(end) || plan.floors.containsKey(end)) {
                return "collide";
            }
            if (!plan.left.contains(end) && !level.getBlockState(end).isAir()) {
                return "blocked";
            }
        }
        // No slat goes through what is not of the group.
        for (var slat : slats.entrySet()) {
            for (int k = 1; k < slat.getValue() * thickness; k++) {
                BlockPos between = slat.getKey().relative(way, k);
                if (!sources.containsKey(between) && !level.getBlockState(between).isAir()) {
                    return "blocked";
                }
            }
        }
        int most = farthest(level.getServer());
        Map<BlockPos, BlockPos> into = new LinkedHashMap<>();
        int beyond = 0;
        if (!group.marks().isEmpty()) {
            for (BlockPos end : stays.keySet()) {
                BlockPos floor = null;
                int far = 1;
                for (; far <= most; far++) {
                    BlockPos next = end.relative(way, far);
                    if (!level.isLoaded(next)) {
                        return "unloaded";
                    }
                    if (group.marks().containsKey(controller.local(next))) {
                        floor = next;
                        break;
                    }
                    if (!sources.containsKey(next) && !level.getBlockState(next).isAir()) {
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
                if (Movable.refusal(state, level, floor) != null || disguised(level, floor)
                    || !state.isCollisionShapeFullBlock(level, floor)) {
                    return "bad_floor";
                }
                into.put(end, floor);
                beyond = Math.max(beyond, far);
            }
        }
        int travel = last * thickness + beyond;
        if (travel > most) {
            return "far";
        }
        List<Stored.Held> held = new ArrayList<>();
        Map<BlockPos, BlockState> edges = new LinkedHashMap<>();
        for (var source : sources.entrySet()) {
            BlockPos pos = source.getKey();
            BlockState state = source.getValue();
            int slat = slats.get(pos);
            BlockPos end = pos.relative(way, slat * thickness);
            BlockPos floor = into.get(end);
            boolean real = floor == null && stays.get(end).equals(pos);
            BlockPos to = end.relative(way, beyond);
            int lag = (last - slat) * thickness;
            plan.drawn.add(new Moving.Drawn(pos, to, state, Optional.ofNullable(floor), group.delay(),
                    travel * group.speed(), way, lag, slat));
            held.add(new Stored.Held(real ? Stored.Kind.MOVED : Stored.Kind.HIDDEN, pos, state,
                    Optional.ofNullable(real ? to : floor), Optional.empty(), lag));
            if (real) {
                plan.put.put(to, state);
                plan.ends.add(to);
            }
            if (floor != null && stays.get(end).equals(pos)) {
                edges.put(floor, state);
            }
        }
        BlockState folded = Content.folded.get().defaultBlockState();
        edges.forEach((pos, edge) -> {
            BlockState state = level.getBlockState(pos);
            held.add(new Stored.Held(Stored.Kind.FLOOR, pos, state, Optional.empty(), Optional.of(edge)));
            plan.floors.put(pos, new Change(pos, state, folded));
        });
        plan.parts.add(new Stored.Part(index, way, travel, held));
        return null;
    }

    private static int along(BlockPos pos, Direction way) {
        return pos.getX() * way.getStepX() + pos.getY() * way.getStepY() + pos.getZ() * way.getStepZ();
    }

    /** The slats of a telescope come out again. A block that stayed real is taken as the world holds it now. */
    private static @Nullable String extend(ServerLevel level, ControllerBlockEntity controller, Stored.Part part,
                                           Map<BlockPos, BlockState> real, Plan plan) {
        ControllerBlockEntity.Group group = controller.groups().get(part.group());
        BlockState folded = Content.folded.get().defaultBlockState();
        int longest = part.held().stream().mapToInt(Stored.Held::lag).max().orElse(0);
        for (Stored.Held one : part.held()) {
            if (!level.isLoaded(one.pos())) {
                return "unloaded";
            }
            BlockState there = level.getBlockState(one.pos());
            if (one.kind() == Stored.Kind.FLOOR) {
                if (!there.is(Content.folded.get()) && !there.isAir()) {
                    return "blocked";
                }
                plan.floors.put(one.pos(), new Change(one.pos(), one.state(), folded));
                continue;
            }
            boolean moved = one.kind() == Stored.Kind.MOVED;
            BlockState state = moved ? real.get(one.other().orElseThrow()) : one.state();
            if (state == null) {
                continue;
            }
            if (plan.put.containsKey(one.pos())) {
                return "collide";
            }
            if (!there.isAir() && !plan.left.contains(one.pos())) {
                return "blocked";
            }
            plan.put.put(one.pos(), state);
            // Where it is while open: so far on from its closed place as the group went, less what it waited.
            BlockPos from = one.pos().relative(part.way(), part.distance() - one.lag());
            plan.drawn.add(new Moving.Drawn(from, one.pos(), state, moved ? Optional.empty() : one.other(),
                    group.delay(), part.distance() * group.speed(), part.way(), one.lag(),
                    (longest - one.lag()) / group.thickness()));
        }
        plan.parts.add(part);
        return null;
    }

    /** The turn of a group, or null while it has not exactly one hinge. */
    private static @Nullable Turn turn(ControllerBlockEntity controller, ControllerBlockEntity.Group group) {
        return group.marks().size() != 1 ? null : new Turn(
                controller.world(group.marks().keySet().iterator().next()).immutable(), controller.way(group),
                Math.clamp(group.distance(), 1, 2));
    }

    private static @Nullable String rotate(ServerLevel level, ControllerBlockEntity controller, int index,
                                           Map<BlockPos, BlockState> sources, Plan plan) {
        ControllerBlockEntity.Group group = controller.groups().get(index);
        Turn turn = turn(controller, group);
        if (turn == null) {
            return "no_hinge";
        }
        for (var source : sources.entrySet()) {
            BlockPos to = turn.of(source.getKey());
            BlockState turned = turn.of(source.getValue());
            if (turned == null) {
                plan.blocking.add(source.getKey());
                return "shape";
            }
            String no = arc(level, turn, source.getKey(), plan);
            if (no != null) {
                return no;
            }
            if (plan.put.containsKey(to) || plan.floors.containsKey(to)) {
                return "collide";
            }
            plan.put.put(to, turned);
            turning(plan, source.getKey(), to, source.getValue(), group, turn);
        }
        return plan.blocking.isEmpty() ? null : "blocked";
    }

    private static @Nullable String rotateBack(ServerLevel level, ControllerBlockEntity controller, int index,
                                               Map<BlockPos, BlockState> sources, Plan plan) {
        ControllerBlockEntity.Group group = controller.groups().get(index);
        Turn turn = turn(controller, group);
        if (turn == null) {
            return "no_hinge";
        }
        for (var source : sources.entrySet()) {
            BlockPos to = turn.back().of(source.getKey());
            // A raised stair takes a corner shape beside another; it was straight when it was raised.
            BlockState found = source.getValue();
            BlockState closed = turn.back().of(found.getBlock() instanceof StairBlock
                    ? found.setValue(StairBlock.SHAPE, StairsShape.STRAIGHT) : found);
            if (closed == null) {
                plan.blocking.add(source.getKey());
                return "shape";
            }
            String no = arc(level, turn, to, plan);
            if (no != null) {
                return no;
            }
            if (plan.put.containsKey(to)) {
                return "collide";
            }
            plan.put.put(to, closed);
            turning(plan, source.getKey(), to, closed, group, turn);
        }
        return plan.blocking.isEmpty() ? null : "blocked";
    }

    /** A quarter turn takes as long as going four blocks. */
    private static void turning(Plan plan, BlockPos from, BlockPos to, BlockState closed,
                                ControllerBlockEntity.Group group, Turn turn) {
        plan.drawn.add(new Moving.Drawn(from, to, closed, Optional.empty(), group.delay(),
                turn.quarters() * 4 * group.speed(), turn.axis(), 0, 0, Optional.of(turn)));
    }

    /** Notes what stands where the block of a closed place passes on a turn. */
    private static @Nullable String arc(ServerLevel level, Turn turn, BlockPos closed, Plan plan) {
        if (turn.radius(closed) > farthest(level.getServer())) {
            return "far";
        }
        // The way is that of the block level with the hinge, moved along the axis.
        BlockPos level0 = turn.level(closed);
        for (BlockPos step : plan.paths.computeIfAbsent(level0, turn::path)) {
            BlockPos pos = step.offset(closed.subtract(level0));
            String no = reachable(level, pos);
            if (no != null) {
                return no;
            }
            // What is on the axis is the pivot; the block beside it brushes its corner.
            if (turn.radius(pos) != 0 && !plan.left.contains(pos) && !level.getBlockState(pos).isAir()
                    && plan.blocking.size() < Planned.SHOWN) {
                plan.blocking.add(pos);
            }
        }
        return null;
    }

    private static Planned closing(ServerLevel level, ControllerBlockEntity controller) {
        List<ControllerBlockEntity.Group> groups = controller.groups();
        Stored stored = controller.stored();
        List<Map<BlockPos, BlockState>> sources = new ArrayList<>();
        Plan plan = new Plan();
        for (int i = 0; i < groups.size(); i++) {
            Map<BlockPos, BlockState> found = new LinkedHashMap<>();
            ControllerBlockEntity.Group group = groups.get(i);
            String no = null;
            if (group.kind() == ControllerBlockEntity.Kind.SHIFT) {
                no = gather(level, controller, group, controller.offset(group), found);
            } else if (group.kind().stays()) {
                // It never left.
                found.clear();
            } else if (group.kind() == ControllerBlockEntity.Kind.ROTATE) {
                Turn turn = turn(controller, group);
                if (turn != null) {
                    for (BlockPos local : group.blocks()) {
                        BlockPos at = turn.of(controller.world(local)).immutable();
                        if (!level.isLoaded(at)) {
                            return Planned.no("unloaded");
                        }
                        BlockState state = level.getBlockState(at);
                        if (!state.isAir()) {
                            if (Movable.refusal(state, level, at) != null) {
                                return Planned.no("changed");
                            }
                            if (disguised(level, at)) {
                                return Planned.no("disguised");
                            }
                            found.put(at, carried(state));
                        }
                    }
                }
            } else if (group.kind() == ControllerBlockEntity.Kind.TELESCOPE && stored != null
                    && stored.part(i) != null) {
                // The blocks that stayed real; the others are kept by the controller.
                for (Stored.Held one : stored.part(i).held()) {
                    if (one.kind() == Stored.Kind.MOVED) {
                        BlockPos at = one.other().orElseThrow();
                        if (!level.isLoaded(at)) {
                            return Planned.no("unloaded");
                        }
                        BlockState state = level.getBlockState(at);
                        if (!state.isAir()) {
                            if (Movable.refusal(state, level, at) != null) {
                                return Planned.no("changed");
                            }
                            if (disguised(level, at)) {
                                return Planned.no("disguised");
                            }
                            found.put(at, carried(state));
                        }
                    }
                }
            }
            if (no != null) {
                return Planned.no(no);
            }
            sources.add(found);
            plan.left.addAll(found.keySet());
        }
        for (int i = 0; i < groups.size(); i++) {
            Stored.Part part = stored == null ? null : stored.part(i);
            String no = switch (groups.get(i).kind()) {
                case SHIFT -> shiftBack(level, controller, i, sources.get(i), part, plan);
                case HIDE -> part == null ? null : unhide(level, controller, part, plan);
                case TELESCOPE -> part == null ? null : extend(level, controller, part, sources.get(i), plan);
                case SPIN, AIM -> null;
                case ROTATE -> sources.get(i).isEmpty() ? null
                        : rotateBack(level, controller, i, sources.get(i), plan);
            };
            if (no != null) {
                return new Planned(no, null, plan.blocking.stream().limit(Planned.SHOWN).toList());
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
                    lifted.put(one, carried(there));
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
