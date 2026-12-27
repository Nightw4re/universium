package com.universium.astrafabrica.motion;

import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.drill.Drill;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Which controller each player has chosen with the drill, and what the drill does to its group. */
public final class Selection {
    private static final int SEEN = 32;
    /** How far from its controller a block of a group or a hiding place may be; it is drawn from the controller. */
    public static final int REACH = 64;
    private static final int DOTS = 600;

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
            say(player, sneaking ? "storage_removed" : "removed_one", sneaking ? marks.size() : blocks.size());
            return;
        }
        String no = !pos.closerThan(controller.getBlockPos(), REACH) ? "far"
                : Movable.refusal(level.getBlockState(pos), level, pos);
        boolean turns = controller.group().kind().hinged();
        // The hinge of a turning group is often one of its own blocks.
        if (no == null && taken(controller, local)
                && !(turns && (sneaking ? blocks.contains(local) : marks.containsKey(local)))) {
            no = "other_use";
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
            say(player, "box_removed", before - blocks.size());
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
                    || Movable.refusal(level.getBlockState(pos), level, pos) != null
                    || taken(controller, local) && !(controller.group().kind().hinged()
                    && controller.group().marks().containsKey(local))) {
                refused++;
            } else {
                add.add(local);
            }
        }
        int most = largest.applyAsInt(level.getServer());
        if (count(controller, false) + add.size() > most) {
            say(player, "full", most);
            return;
        }
        blocks.addAll(add);
        controller.setChanged();
        say(player, "box_added", add.size(), refused);
    }

    private static void say(ServerPlayer player, String what, Object... with) {
        player.sendOverlayMessage(Component.translatable("astrafabrica.motion." + what, with));
    }

    /** Called after every server tick: shows the chosen group to those who hold a drill. */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 10 != 0) {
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
        BlockPos here = player.blockPosition();
        Vec3i moved = controller.open() && controller.group().kind() == ControllerBlockEntity.Kind.SHIFT
                ? controller.offset() : Vec3i.ZERO;
        dots(level, player, controller, controller.group().blocks(), moved, here,
                new DustParticleOptions(0xFFC428, 1.0F));
        dots(level, player, controller, controller.group().marks().keySet(), Vec3i.ZERO, here,
                new DustParticleOptions(0x3C8CFF, 1.0F));
        level.sendParticles(player, new DustParticleOptions(0xFFFFFF, 1.5F), false, false,
                pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5, 6, 0.15, 0.1, 0.15, 0);
        BlockPos first = Drill.corner(player);
        if (first != null) {
            level.sendParticles(player, new DustParticleOptions(0x40E0FF, 2.0F), false, false,
                    first.getX() + 0.5, first.getY() + 0.5, first.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0);
        }
    }

    /** Dots on the faces that a set of places does not share among itself, a random lot of them when there are many. */
    private static void dots(ServerLevel level, ServerPlayer player, ControllerBlockEntity controller,
                             Set<BlockPos> places, Vec3i moved, BlockPos here, DustParticleOptions dust) {
        List<Vec3> faces = new ArrayList<>();
        for (BlockPos local : places) {
            BlockPos pos = controller.world(local).offset(moved);
            if (!pos.closerThan(here, SEEN) || !level.isLoaded(pos)) {
                continue;
            }
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (!places.contains(controller.local(next.subtract(moved))) && !level.getBlockState(next).isSolidRender()) {
                    faces.add(new Vec3(pos.getX() + 0.5 + side.getStepX() * 0.55,
                            pos.getY() + 0.5 + side.getStepY() * 0.55, pos.getZ() + 0.5 + side.getStepZ() * 0.55));
                }
            }
        }
        int shown = Math.min(DOTS, faces.size());
        for (int i = 0; i < shown; i++) {
            Collections.swap(faces, i, i + level.getRandom().nextInt(faces.size() - i));
            Vec3 at = faces.get(i);
            level.sendParticles(player, dust, false, false, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    /** Called by the loader when the server is gone. */
    public static void stopped() {
        CHOSEN.clear();
    }
}
