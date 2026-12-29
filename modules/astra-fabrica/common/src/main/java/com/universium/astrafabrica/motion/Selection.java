package com.universium.astrafabrica.motion;

import net.minecraft.core.Direction;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Collection;
import com.universium.astrafabrica.core.Hanging;
import com.universium.astrafabrica.core.Edges;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.shield.ShieldBlock;
import com.universium.astrafabrica.shield.Shaping;
import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.drill.Drill;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Which controller each player has chosen with the drill, and what the drill does to its group. */
public final class Selection {
    /** How far from its controller a block of a group or a hiding place may be; it is drawn from the controller. */
    public static final int REACH = 64;

    /** How many blocks a group may hold; the settings of the server, unless a test says otherwise. */
    public static ToIntFunction<MinecraftServer> largest = server -> Breathing.of(server).largestGroup();

    private record Chosen(GlobalPos controller, boolean box) {
    }

    private static final Map<UUID, Chosen> CHOSEN = new ConcurrentHashMap<>();

    private Selection() {
    }

    public static boolean chosen(ServerPlayer player) {
        return CHOSEN.containsKey(player.getUUID());
    }

    /** Whether the next use of the chosen controller's drill takes a corner of a box. */
    public static boolean boxes(ServerPlayer player) {
        Chosen chosen = CHOSEN.get(player.getUUID());
        return chosen != null && chosen.box();
    }

    /** A use on a controller: chooses it, or lets it go when it is the chosen one. */
    public static void choose(ServerLevel level, ServerPlayer player, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof ControllerBlockEntity controller)) {
            return;
        }
        GlobalPos at = GlobalPos.of(level.dimension(), pos.immutable());
        Drill.forget(player);
        Chosen before = CHOSEN.get(player.getUUID());
        if (before != null && before.controller().equals(at) && player.isShiftKeyDown()) {
            next(player, controller);
            return;
        }
        if (before != null && before.controller().equals(at)) {
            CHOSEN.remove(player.getUUID());
            say(player, "unchosen");
            return;
        }
        if (!mayChange(level, player, controller)) {
            say(player, "not_yours");
            return;
        }
        // One that no player placed goes to the first who takes it.
        // The owner choosing it again brings their name up to date.
        if (controller.owner() == null || controller.owner().equals(player.getUUID())) {
            controller.own(player);
        }
        CHOSEN.put(player.getUUID(), new Chosen(at, false));
        say(player, "chosen");
    }

    /** Goes to the next group of the chosen controller; after a last one that holds something comes a new one. */
    private static void next(ServerPlayer player, ControllerBlockEntity controller) {
        if (controller.busy()) {
            say(player, controller.spinning() ? "signal_off" : "close_first");
            return;
        }
        int next = controller.editing() + 1;
        boolean more = next < controller.groups().size()
                || next < ControllerBlockEntity.MOST_GROUPS && !controller.group().blocks().isEmpty();
        controller.edit(more ? next : 0);
        say(player, "group", controller.editing() + 1, controller.groups().size());
    }

    /** Whether any group of the controller holds or marks a place. */
    private static boolean taken(ControllerBlockEntity controller, BlockPos local) {
        return controller.groups().stream()
                .anyMatch(group -> group.blocks().contains(local) || group.marks().containsKey(local));
    }

    private static int count(ControllerBlockEntity controller, boolean marks) {
        return controller.groups().stream()
                .mapToInt(group -> marks ? group.marks().size() : group.blocks().size()).sum();
    }

    static boolean mayChange(ServerLevel level, ServerPlayer player, ControllerBlockEntity controller) {
        return controller.owner() == null || controller.owner().equals(player.getUUID())
                || level.getServer().getPlayerList().isOp(player.nameAndId());
    }

    /** The chosen controller, or null after telling the player why there is none any more. */
    private static @Nullable ControllerBlockEntity controller(ServerLevel level, ServerPlayer player) {
        Chosen chosen = CHOSEN.get(player.getUUID());
        if (chosen == null) {
            return null;
        }
        BlockPos pos = chosen.controller().pos();
        if (chosen.controller().dimension() == level.dimension() && level.isLoaded(pos)
                && level.getBlockEntity(pos) instanceof ControllerBlockEntity found
                && mayChange(level, player, found)) {
            return found;
        }
        CHOSEN.remove(player.getUUID());
        Drill.forget(player);
        say(player, "gone");
        return null;
    }

    public static void toggleBoxes(ServerPlayer player) {
        CHOSEN.computeIfPresent(player.getUUID(), (id, chosen) -> new Chosen(chosen.controller(), !chosen.box()));
        Drill.forget(player);
        say(player, boxes(player) ? "mode_box" : "mode_single");
    }

    /** A use on one block: adds it to the group or takes it out; sneaking does that for where the group hides. */
    public static void block(ServerLevel level, ServerPlayer player, BlockPos pos) {
        ControllerBlockEntity controller = controller(level, player);
        if (controller == null) {
            return;
        }
        if (controller.busy()) {
            say(player, controller.spinning() ? "signal_off" : "close_first");
            return;
        }
        BlockPos local = controller.local(pos);
        Set<BlockPos> blocks = controller.group().blocks();
        Map<BlockPos, BlockState> marks = controller.group().marks();
        boolean sneaking = player.isShiftKeyDown();
        if (sneaking ? marks.remove(local) != null : blocks.remove(local)) {
            controller.setChanged();
            if (!sneaking && warned(level, player, controller)) {
                return;
            }
            say(player, sneaking ? "storage_removed" : "removed_one", sneaking ? marks.size() : blocks.size());
            return;
        }
        String no = !pos.closerThan(controller.getBlockPos(), REACH) ? "far"
                : Movable.carried(level.getBlockState(pos)) ? null
                : Movable.refusal(level.getBlockState(pos), level, pos);
        boolean turns = controller.group().kind().hinged();
        // The hinge of a turning group is often one of its own blocks.
        if (no == null && taken(controller, local)
                && !(turns && (sneaking ? blocks.contains(local) : marks.containsKey(local)))) {
            no = "other_use";
        }
        if (no == null && !sneaking && !loose(level, controller, List.of(local)).isEmpty()) {
            no = "loose";
        }
        if (no != null) {
            player.sendOverlayMessage(Component.translatable("astrafabrica.motion.refused." + no));
            return;
        }
        int most = largest.applyAsInt(level.getServer());
        // There is one hinge: a new mark moves it.
        if (sneaking && turns) {
            marks.clear();
        }
        if (count(controller, sneaking) >= most) {
            say(player, "full", most);
            return;
        }
        if (sneaking) {
            marks.put(local, level.getBlockState(pos));
        } else {
            blocks.add(local);
        }
        controller.setChanged();
        // Somebody who wanted to shape an emitter and has a controller chosen is told how.
        if (!sneaking && level.getBlockState(pos).getBlock() instanceof ShieldBlock) {
            say(player, "added_emitter", blocks.size());
            return;
        }
        say(player, sneaking ? "storage_added" : "added_one", sneaking ? marks.size() : blocks.size());
    }

    /** A box between two corners goes into the group, or out of it. */
    public static void box(ServerLevel level, ServerPlayer player, BlockPos from, BlockPos to, boolean out) {
        ControllerBlockEntity controller = controller(level, player);
        if (controller == null) {
            return;
        }
        if (controller.busy()) {
            say(player, controller.spinning() ? "signal_off" : "close_first");
            return;
        }
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            if (!level.isLoaded(pos)) {
                say(player, "unloaded");
                return;
            }
        }
        Set<BlockPos> blocks = controller.group().blocks();
        if (out) {
            int before = blocks.size();
            for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
                blocks.remove(controller.local(pos));
            }
            controller.setChanged();
            if (!warned(level, player, controller)) {
                say(player, "box_removed", before - blocks.size());
            }
            return;
        }
        List<BlockPos> add = new ArrayList<>();
        int refused = 0;
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            BlockPos local = controller.local(pos);
            if (blocks.contains(local) || level.getBlockState(pos).isAir()) {
                continue;
            }
            if (!pos.closerThan(controller.getBlockPos(), REACH)
                    || !Movable.carried(level.getBlockState(pos))
                    && Movable.refusal(level.getBlockState(pos), level, pos) != null
                    || taken(controller, local) && !(controller.group().kind().hinged()
                    && controller.group().marks().containsKey(local))) {
                refused++;
            } else {
                add.add(local);
            }
        }
        Set<BlockPos> alone = loose(level, controller, add);
        add.removeAll(alone);
        int most = largest.applyAsInt(level.getServer());
        if (count(controller, false) + add.size() > most) {
            say(player, "full", most);
            return;
        }
        blocks.addAll(add);
        controller.setChanged();
        if (alone.isEmpty()) {
            say(player, "box_added", add.size(), refused);
        } else {
            say(player, "box_loose", add.size(), alone.size());
        }
    }

    /**
     * Which of some places of a controller, picked beside what it has, do not hang together with it: no chain of picked
     * blocks leads to them from the controller or from a motion receiver.
     */
    private static Set<BlockPos> loose(ServerLevel level, ControllerBlockEntity controller, Collection<BlockPos> more) {
        Map<Edges.Cell, BlockPos> picked = new HashMap<>();
        controller.groups().forEach(group -> group.blocks().forEach(local -> cell(controller, local, picked)));
        more.forEach(local -> cell(controller, local, picked));
        BlockPos base = controller.getBlockPos();
        var alone = Hanging.loose(picked.keySet(), at -> {
            BlockPos pos = new BlockPos(at.x(), at.y(), at.z());
            if (pos.distManhattan(base) == 1 || level.getBlockState(pos).is(Content.receiver.get())) {
                return true;
            }
            for (Direction side : Direction.values()) {
                if (level.getBlockState(pos.relative(side)).is(Content.receiver.get())) {
                    return true;
                }
            }
            return false;
        });
        Set<BlockPos> found = new HashSet<>();
        more.forEach(local -> {
            BlockPos pos = controller.world(local);
            if (alone.contains(new Edges.Cell(pos.getX(), pos.getY(), pos.getZ()))) {
                found.add(local);
            }
        });
        return found;
    }

    private static void cell(ControllerBlockEntity controller, BlockPos local, Map<Edges.Cell, BlockPos> into) {
        BlockPos pos = controller.world(local);
        into.put(new Edges.Cell(pos.getX(), pos.getY(), pos.getZ()), local);
    }

    /** Tells the player when taking blocks out left others hanging loose. They stay picked. */
    private static boolean warned(ServerLevel level, ServerPlayer player, ControllerBlockEntity controller) {
        List<BlockPos> all = controller.groups().stream().flatMap(group -> group.blocks().stream()).toList();
        int alone = loose(level, controller, all).size();
        if (alone > 0) {
            say(player, "left_loose", alone);
        }
        return alone > 0;
    }

    private static void say(ServerPlayer player, String what, Object... with) {
        player.sendOverlayMessage(Component.translatable("astrafabrica.motion." + what, with));
    }

    /** Called after every server tick: shows the chosen group to those who hold a drill. */
    public static void tick(MinecraftServer server) {
        Turret.sweep(server);
        if (server.getTickCount() % 5 != 0) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (chosen(player) && (player.getMainHandItem().getItem() instanceof Drill
                    || player.getOffhandItem().getItem() instanceof Drill)) {
                show(player.level(), player);
            }
        }
    }

    private static void show(ServerLevel level, ServerPlayer player) {
        Chosen chosen = CHOSEN.get(player.getUUID());
        BlockPos pos = chosen.controller().pos();
        if (chosen.controller().dimension() != level.dimension() || !level.isLoaded(pos)
                || !(level.getBlockEntity(pos) instanceof ControllerBlockEntity controller)) {
            return;
        }
        Vec3i moved = controller.open() && controller.group().kind() == ControllerBlockEntity.Kind.SHIFT
                ? controller.offset() : Vec3i.ZERO;
        List<Outline.Bar> bars = new ArrayList<>();
        BlockPos first = Drill.corner(player);
        if (first != null) {
            Outline.around(bars, List.of(first), Outline.CORNER);
        }
        Outline.around(bars, controller.group().marks().keySet().stream().map(controller::world).toList(),
                Outline.MARK);
        Outline.around(bars, controller.group().blocks().stream()
                .map(local -> controller.world(local).offset(moved)).toList(), Outline.EDITED);
        for (ControllerBlockEntity.Group group : controller.groups()) {
            if (group != controller.group()) {
                Outline.around(bars, group.blocks().stream().map(controller::world).toList(), Outline.OTHER);
            }
        }
        Outline.around(bars, List.of(pos), Outline.CONTROLLER);
        controller.outline(player, new Outline(bars));
    }

    /** Called by the loader when the server is gone. */
    public static void stopped() {
        CHOSEN.clear();
        Turret.stopped();
        Shaping.stopped();
    }
}
