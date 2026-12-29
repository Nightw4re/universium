package com.universium.astrafabrica.motion;

import com.universium.astrafabrica.air.Breathing;
import java.util.WeakHashMap;
import java.util.Collections;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.util.ProblemReporter;
import net.minecraft.server.MinecraftServer;
import net.minecraft.nbt.CompoundTag;
import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;
import java.util.Map;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.block.AmmoStoreBlockEntity;
import com.universium.astrafabrica.block.CannonBlock;
import com.universium.astrafabrica.core.Aim;
import com.universium.astrafabrica.turret.Shots;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.universium.astrafabrica.turret.BulletItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A group of the turret kind in somebody's hands. Its blocks stay where they were picked and are drawn turned after the
 * eyes of who steers it; its cannons shoot from where they are drawn, with what the ammunition stores beside the
 * controller hold.
 */
public final class Turret {
    /** Ticks between two shots. */
    private static final int COOLDOWN = 20;
    /** Who goes this far from the controller lets go of it. */
    private static final double REACH = 8;

    /** Marks the invisible stand a pilot sits on, so that one left behind is known. */
    private static final String SEAT = "astrafabrica.seat";
    /** Where on the controller the seat is, from its middle. */
    private static final double RISE = 0.6;

    private record Seat(Entity stand, ControllerBlockEntity controller, Vec3 back) {
    }

    private static final Map<UUID, Seat> SEATS = new ConcurrentHashMap<>();
    /** What a shot of each cannon costs, in the units ships count energy by. */
    private static final int ROCKET = 20;
    private static final int BULLET = 5;
    /** The controllers with a turret that are loaded, so that what is part of one can find it. */
    private static final Set<ControllerBlockEntity> TURRETS = Collections.newSetFromMap(new WeakHashMap<>());

    static void known(ControllerBlockEntity controller) {
        TURRETS.add(controller);
    }

    /** Where a block that is part of a turret is: at its own place, turned with the turret while it is steered. */
    public static final class Mount {
        private final BlockPos power;
        private final Vec3 at;
        /** Null while nobody steers: the turret is as it stands. */
        private final @Nullable Vec3 pivot;
        private final float rest;
        private final @Nullable ServerPlayer pilot;

        private Mount(BlockPos power, Vec3 at, @Nullable Vec3 pivot, float rest, @Nullable ServerPlayer pilot) {
            this.power = power;
            this.at = at;
            this.pivot = pivot;
            this.rest = rest;
            this.pilot = pilot;
        }

        public BlockPos power() {
            return power;
        }

        public Vec3 at() {
            return at;
        }

        /** Where a place of the turret at rest is drawn now. */
        public Vec3 drawn(Vec3 place) {
            return pilot == null ? place : pivot.add(turned(place.subtract(pivot), rest, pilot));
        }

        /** The place at rest of what is now at a place: {@link #drawn} the other way. */
        public Vec3 rest(Vec3 place) {
            if (pilot == null) {
                return place;
            }
            Vec3 arm = place.subtract(pivot);
            return pivot.add(arm.dot(turned(new Vec3(1, 0, 0), rest, pilot)),
                    arm.dot(turned(new Vec3(0, 1, 0), rest, pilot)), arm.dot(turned(new Vec3(0, 0, 1), rest, pilot)));
        }
    }

    /** The turret a block belongs to, or null. Its power is what stands beside the controller. */
    public static @Nullable Mount mounted(ServerLevel level, BlockPos pos) {
        for (ControllerBlockEntity controller : TURRETS) {
            if (controller.getLevel() != level || controller.isRemoved()) {
                continue;
            }
            for (ControllerBlockEntity.Group group : ready(controller)) {
                if (!group.blocks().contains(controller.local(pos))) {
                    continue;
                }
                Vec3 at = Vec3.atCenterOf(pos);
                ServerPlayer pilot = controller.pilot() == null ? null
                        : level.getServer().getPlayerList().getPlayer(controller.pilot());
                Vec3 pivot = null;
                float rest = 0;
                if (pilot != null) {
                    pivot = Vec3.atCenterOf(controller.world(group.marks().keySet().iterator().next()));
                    rest = rest(level, controller, group);
                    at = pivot.add(turned(at.subtract(pivot), rest, pilot));
                }
                return new Mount(controller.getBlockPos(), at, pivot, rest, pilot);
            }
        }
        return null;
    }

    private Turret() {
    }

    static boolean has(ControllerBlockEntity controller) {
        return controller.groups().stream().anyMatch(group -> group.kind() == ControllerBlockEntity.Kind.AIM);
    }

    private static List<ControllerBlockEntity.Group> ready(ControllerBlockEntity controller) {
        return controller.groups().stream().filter(group -> group.kind() == ControllerBlockEntity.Kind.AIM
                && group.marks().size() == 1 && !group.blocks().isEmpty()).toList();
    }

    /** Puts a turret into the hands of a player, or says why not. */
    public static @Nullable String take(ServerLevel level, ServerPlayer player, ControllerBlockEntity controller) {
        if (ready(controller).isEmpty()) {
            return controller.groups().stream().anyMatch(group -> group.kind() == ControllerBlockEntity.Kind.AIM
                    && !group.blocks().isEmpty()) ? "no_hinge" : "empty";
        }
        if (controller.pilot() != null && !controller.pilot().equals(player.getUUID())) {
            return "busy";
        }
        if (controller.pilot() != null) {
            return null;
        }
        // Somebody who goes over from another turret is first put down from it.
        Seat other = SEATS.get(player.getUUID());
        if (other != null) {
            release(other.controller());
        }
        controller.pilot(player.getUUID());
        ControllerBlockEntity.Group under = seated(controller);
        if (under != null) {
            mount(level, player, controller, under);
        }
        player.sendOverlayMessage(Component.translatable("astrafabrica.turret.taken"));
        return null;
    }

    /** The turret the controller is part of, as one that touches it; with none it is steered from beside. */
    private static ControllerBlockEntity.@Nullable Group seated(ControllerBlockEntity controller) {
        BlockPos at = controller.getBlockPos();
        return ready(controller).stream().filter(group -> group.blocks().stream()
                .anyMatch(local -> controller.world(local).distManhattan(at) == 1)).findFirst().orElse(null);
    }

    private static void mount(ServerLevel level, ServerPlayer player, ControllerBlockEntity controller,
                              ControllerBlockEntity.Group group) {
        ArmorStand stand = new ArmorStand(EntityTypes.ARMOR_STAND, level);
        CompoundTag marker = new CompoundTag();
        marker.putBoolean("Marker", true);
        marker.putBoolean("Invisible", true);
        marker.putBoolean("NoGravity", true);
        stand.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), marker));
        stand.addTag(SEAT);
        Vec3 back = player.position();
        float rest = rest(level, controller, group);
        // Facing the way the turret does, so that it does not swing round at once.
        player.teleportTo(level, back.x, back.y, back.z, Set.of(), rest, 0, true);
        Vec3 at = seat(controller, group, rest, player);
        stand.setPos(at);
        level.addFreshEntity(stand);
        player.startRiding(stand, true, true);
        SEATS.put(player.getUUID(), new Seat(stand, controller, back));
        level.setBlock(controller.getBlockPos(),
                controller.getBlockState().setValue(ControllerBlock.MANNED, true), Block.UPDATE_CLIENTS);
    }

    private static Vec3 seat(ControllerBlockEntity controller, ControllerBlockEntity.Group group, float rest,
                             ServerPlayer player) {
        Vec3 pivot = Vec3.atCenterOf(controller.world(group.marks().keySet().iterator().next()));
        Vec3 arm = Vec3.atCenterOf(controller.getBlockPos()).add(0, RISE, 0).subtract(pivot);
        return pivot.add(turned(arm, rest, player));
    }

    /** Lets go: whoever sat is put back where they got in from. */
    private static void release(ControllerBlockEntity controller) {
        UUID pilot = controller.pilot();
        controller.pilot(null);
        Seat seat = pilot == null ? null : SEATS.get(pilot);
        if (seat == null || seat.controller() != controller) {
            return;
        }
        SEATS.remove(pilot);
        ServerLevel level = (ServerLevel) seat.stand().level();
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(pilot);
        if (player != null && player.level() == level && player.isAlive()) {
            player.stopRiding();
            player.teleportTo(seat.back().x, seat.back().y, seat.back().z);
        }
        seat.stand().discard();
        BlockState state = level.getBlockState(controller.getBlockPos());
        if (state.getBlock() instanceof ControllerBlock) {
            level.setBlock(controller.getBlockPos(), state.setValue(ControllerBlock.MANNED, false),
                    Block.UPDATE_CLIENTS);
        }
    }

    /**
     * After every server tick: ends the seats of turrets that are gone, and gets off whoever came back from another
     * session still sitting on one.
     */
    static void sweep(MinecraftServer server) {
        SEATS.values().stream().map(Seat::controller).filter(ControllerBlockEntity::isRemoved).toList()
                .forEach(Turret::release);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Entity stand = player.getVehicle();
            if (stand != null && stand.entityTags().contains(SEAT) && !SEATS.containsKey(player.getUUID())) {
                player.stopRiding();
                stand.discard();
            }
        }
    }

    static void stopped() {
        SEATS.clear();
        TURRETS.clear();
    }

    /** A controller that says it is manned with nobody steering, as after a crash, is put right. */
    static void vacate(ServerLevel level, ControllerBlockEntity controller) {
        level.getEntitiesOfClass(ArmorStand.class, new AABB(controller.getBlockPos()).inflate(8),
                stand -> stand.entityTags().contains(SEAT) && stand.getPassengers().isEmpty())
                .forEach(Entity::discard);
        level.setBlock(controller.getBlockPos(),
                controller.getBlockState().setValue(ControllerBlock.MANNED, false), Block.UPDATE_CLIENTS);
    }

    static void tick(ServerLevel level, ControllerBlockEntity controller) {
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(controller.pilot());
        BlockPos at = controller.getBlockPos();
        if (player == null || !player.isAlive() || player.level() != level || player.isSpectator()
                || player.getLastClientInput().shift() || ready(controller).isEmpty()) {
            release(controller);
            return;
        }
        Seat seat = SEATS.get(player.getUUID());
        ControllerBlockEntity.Group under = seated(controller);
        if (seat == null ? player.position().distanceTo(Vec3.atCenterOf(at)) > REACH
                : player.getVehicle() != seat.stand() || under == null) {
            release(controller);
            return;
        }
        if (seat != null) {
            seat.stand().setPos(seat(controller, under, rest(level, controller, under), player));
        }
        if (player.getLastClientInput().jump() && level.getGameTime() >= controller.nextShot()) {
            controller.nextShot(level.getGameTime() + COOLDOWN);
            fire(level, player, controller);
        }
    }

    /** The way the turret faces at rest, as a yaw: that of its first level cannon, else that of the controller. */
    private static float rest(ServerLevel level, ControllerBlockEntity controller, ControllerBlockEntity.Group group) {
        for (BlockPos local : group.blocks()) {
            BlockState state = level.getBlockState(controller.world(local));
            if (state.getBlock() instanceof CannonBlock && state.getValue(CannonBlock.FACING).getAxis()
                    != Direction.Axis.Y) {
                return state.getValue(CannonBlock.FACING).toYRot();
            }
        }
        return controller.getBlockState().getValue(ControllerBlock.FACING).toYRot();
    }

    /** The turrets of a controller as clients draw them; none while nobody steers. */
    public static List<View.Spinner> aimed(ServerLevel level, ControllerBlockEntity controller) {
        if (controller.pilot() == null) {
            return List.of();
        }
        return ready(controller).stream().map(group -> new View.Spinner(
                controller.world(group.marks().keySet().iterator().next()).asLong(), Direction.UP,
                group.blocks().stream().mapToLong(pos -> controller.world(pos).asLong()).toArray(), 1, 0, 0,
                Optional.of(controller.pilot()), rest(level, controller, group))).toList();
    }

    /** Fires every cannon that has ammunition and room; returns how many shot. */
    public static int fire(ServerLevel level, ServerPlayer player, ControllerBlockEntity controller) {
        int shots = 0;
        boolean dry = false;
        boolean dead = false;
        // From the seat the eyes are beside the barrels: each aims at what is looked at.
        Vec3 target = SEATS.containsKey(player.getUUID()) ? looked(level, player, controller) : null;
        for (ControllerBlockEntity.Group group : ready(controller)) {
            Vec3 pivot = Vec3.atCenterOf(controller.world(group.marks().keySet().iterator().next()));
            float rest = rest(level, controller, group);
            Set<BlockPos> own = new HashSet<>();
            group.blocks().forEach(local -> own.add(controller.world(local)));
            own.add(controller.getBlockPos());
            Vec3 middle = target == null ? null : middle(level, controller, group, pivot, rest, player);
            for (BlockPos local : group.blocks()) {
                BlockPos pos = controller.world(local);
                BlockState state = level.getBlockState(pos);
                if (!(state.getBlock() instanceof CannonBlock)) {
                    continue;
                }
                Direction facing = state.getValue(CannonBlock.FACING);
                // Cannons standing one behind another are one barrel: the foremost fires for all of them.
                if (alike(level, own, pos.relative(facing), state)) {
                    continue;
                }
                int row = 1;
                while (alike(level, own, pos.relative(facing.getOpposite(), row), state)) {
                    row++;
                }
                boolean bullets = state.getBlock() == Content.arrowCannon.get();
                Vec3 way = turned(Vec3.atLowerCornerOf(facing.getUnitVec3i()), rest, player);
                Vec3 muzzle = pivot.add(turned(Vec3.atCenterOf(pos).subtract(pivot), rest, player))
                        .add(way.scale(0.6));
                if (target != null && facing.toYRot() == rest && facing.getAxis() != Direction.Axis.Y) {
                    // The middle of the barrels aims at what is looked at; each shot keeps its place beside it, so
                    // that they never meet on the way and blow each other up.
                    Vec3 look = player.getLookAngle();
                    Vec3 beside = muzzle.subtract(middle);
                    way = target.add(beside.subtract(look.scale(beside.dot(look)))).subtract(muzzle).normalize();
                }
                Vec3 from = clear(level, own, muzzle, way);
                if (from == null) {
                    continue;
                }
                // One piece for each cannon of the row, as far as they reach; the first says what is shot. Each
                // piece costs its energy too.
                ItemStack first = null;
                int loaded = 0;
                while (loaded < row) {
                    ItemStack ammunition = ammunition(level, controller, bullets, first);
                    if (ammunition != null && !Breathing.of(level.getServer())
                            .shoot(level, controller.getBlockPos(), bullets ? BULLET : ROCKET)) {
                        dead = true;
                        break;
                    }
                    if (ammunition == null) {
                        break;
                    }
                    ItemStack one = ammunition.split(1);
                    first = first == null ? one : first;
                    loaded++;
                }
                if (first == null) {
                    dry = !dead;
                    continue;
                }
                level.addFreshEntity(Shots.make(level, player, first, from, way, loaded));
                shots++;
            }
        }
        if (shots == 0 && (dry || dead)) {
            player.sendOverlayMessage(Component.translatable(
                    dead ? "astrafabrica.turret.no_power" : "astrafabrica.turret.no_ammunition"));
        }
        return shots;
    }

    /** The first thing in the way of the eyes that is not the turret itself, no nearer than a few blocks. */
    private static Vec3 looked(ServerLevel level, ServerPlayer player, ControllerBlockEntity controller) {
        Set<BlockPos> own = new HashSet<>();
        own.add(controller.getBlockPos());
        ready(controller).forEach(group -> group.blocks().forEach(local -> own.add(controller.world(local))));
        Vec3 eye = player.getEyePosition();
        Vec3 way = player.getLookAngle();
        double along = 5;
        while (along < 80) {
            BlockPos pos = BlockPos.containing(eye.add(way.scale(along)));
            if (!own.contains(pos) && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                break;
            }
            along += 0.25;
        }
        return eye.add(way.scale(along));
    }

    /** The mean place of the cannons of a turret, as turned. */
    private static Vec3 middle(ServerLevel level, ControllerBlockEntity controller, ControllerBlockEntity.Group group,
                               Vec3 pivot, float rest, ServerPlayer player) {
        Vec3 sum = Vec3.ZERO;
        int cannons = 0;
        for (BlockPos local : group.blocks()) {
            BlockPos pos = controller.world(local);
            if (level.getBlockState(pos).getBlock() instanceof CannonBlock) {
                sum = sum.add(pivot.add(turned(Vec3.atCenterOf(pos).subtract(pivot), rest, player)));
                cannons++;
            }
        }
        return cannons == 0 ? pivot : sum.scale(1.0 / cannons);
    }

    private static boolean alike(ServerLevel level, Set<BlockPos> own, BlockPos pos, BlockState cannon) {
        BlockState there = level.getBlockState(pos);
        return own.contains(pos) && there.getBlock() == cannon.getBlock()
                && there.getValue(CannonBlock.FACING) == cannon.getValue(CannonBlock.FACING);
    }

    private static Vec3 turned(Vec3 arm, float rest, ServerPlayer player) {
        double[] now = Aim.turn(arm.x, arm.y, arm.z, rest, player.getYRot(), player.getXRot());
        return new Vec3(now[0], now[1], now[2]);
    }

    /**
     * Where a shot may start: on the server the blocks of the turret still stand at rest, so past the last of them on
     * its way. Null when something else is in front of the muzzle.
     */
    private static @Nullable Vec3 clear(ServerLevel level, Set<BlockPos> own, Vec3 muzzle, Vec3 way) {
        double start = 0;
        for (double along = 0; along <= 6; along += 0.1) {
            if (own.contains(BlockPos.containing(muzzle.add(way.scale(along))))) {
                start = along + 0.3;
            }
        }
        for (double along = 0; along <= start + 0.5; along += 0.1) {
            BlockPos pos = BlockPos.containing(muzzle.add(way.scale(along)));
            if (!own.contains(pos) && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return null;
            }
        }
        return muzzle.add(way.scale(start));
    }

    /** A stack to take a piece from; after the first piece, only more of the same. */
    private static @Nullable ItemStack ammunition(ServerLevel level, ControllerBlockEntity controller, boolean bullets,
                                                  @Nullable ItemStack like) {
        List<BlockPos> beside = new ArrayList<>();
        for (Direction side : Direction.values()) {
            beside.add(controller.getBlockPos().relative(side));
        }
        // And any store that is part of the turret, wherever in it.
        ready(controller).forEach(group -> group.blocks().forEach(local -> beside.add(controller.world(local))));
        for (BlockPos pos : beside) {
            if (level.getBlockEntity(pos) instanceof AmmoStoreBlockEntity store) {
                for (int slot = 0; slot < store.getContainerSize(); slot++) {
                    ItemStack stack = store.getItem(slot);
                    if (like != null ? ItemStack.isSameItemSameComponents(stack, like) : bullets
                            ? stack.getItem() instanceof BulletItem
                            : stack.is(Items.FIREWORK_ROCKET) || stack.is(Items.FIRE_CHARGE)) {
                        store.setChanged();
                        return stack;
                    }
                }
            }
        }
        return null;
    }
}
