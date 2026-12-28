package com.universium.astranavis.ship;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.block.AmmoStoreBlockEntity;
import com.universium.astrafabrica.block.CannonBlock;
import com.universium.astrafabrica.motion.ControllerBlock;
import com.universium.astrafabrica.motion.ControllerBlockEntity;
import com.universium.astrafabrica.turret.BulletItem;
import com.universium.astranavis.core.ShipWorld;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The turrets of Astra Fabrica aboard flying ships. Their controllers stand in the shipyard, where that mod cannot put
 * them into anybody's hands, so this does: a gunner sits at the controller, looks to aim, fires with jump and gets off
 * with sneak, as on the ground.
 */
final class ShipTurrets {
    private static final int COOLDOWN = 20;
    /** What a shot costs, as in that mod, in the units ships count energy by. */
    private static final int ROCKET = 20;
    private static final int BULLET = 5;

    private static final class Gunner {
        private final int ship;
        private final BlockPos controller;
        private final ArmorStand stand;
        /** Where in the grid they got on from. */
        private final Vec3 back;
        private long next;

        private Gunner(int ship, BlockPos controller, ArmorStand stand, Vec3 back) {
            this.ship = ship;
            this.controller = controller;
            this.stand = stand;
            this.back = back;
        }
    }

    private final Map<UUID, Gunner> gunners = new HashMap<>();
    private final Guns guns;

    ShipTurrets(Guns guns) {
        this.guns = guns;
    }

    /** The turrets of a controller of a ship, as far as the ship still has their blocks. */
    private static List<Turret> turrets(ShipEntity entity, ServerLevel shipyard, BlockPos at, BlockPos local,
                                        int stand, int gunner) {
        List<Turret> turrets = new ArrayList<>();
        if (!(shipyard.getBlockEntity(at) instanceof ControllerBlockEntity controller)) {
            return turrets;
        }
        BlockPos plot = at.subtract(local);
        for (ControllerBlockEntity.Group group : controller.groups()) {
            if (group.kind() != ControllerBlockEntity.Kind.AIM || group.marks().size() != 1) {
                continue;
            }
            List<BlockPos> cells = group.blocks().stream().map(block -> controller.world(block).subtract(plot))
                    .filter(entity.blocks()::containsKey).toList();
            if (cells.isEmpty()) {
                continue;
            }
            BlockPos hinge = controller.world(group.marks().keySet().iterator().next()).subtract(plot);
            // As on the ground: the way of the first level cannon, else that of the controller.
            float rest = cells.stream().map(entity.blocks()::get)
                    .filter(state -> state.getBlock() instanceof CannonBlock
                            && state.getValue(CannonBlock.FACING).getAxis() != Direction.Axis.Y)
                    .map(state -> state.getValue(CannonBlock.FACING).toYRot()).findFirst()
                    .orElseGet(() -> shipyard.getBlockState(at).getValue(ControllerBlock.FACING).toYRot());
            turrets.add(new Turret(stand, gunner, local, Vec3.atCenterOf(hinge), rest, cells));
        }
        return turrets;
    }

    /** Puts the turret of a controller of a ship into a player's hands, or says why not. */
    boolean take(ServerPlayer player, ShipRecords.Ship ship, ShipEntity entity, ServerLevel shipyard, BlockPos at,
                 BlockPos local) {
        Gunner mine = gunners.get(player.getUUID());
        if (mine != null && mine.ship == ship.id && mine.controller.equals(local)) {
            return true;
        }
        if (!player.getMainHandItem().isEmpty() || player.getVehicle() == entity) {
            return false;
        }
        List<Turret> found = turrets(entity, shipyard, at, local, 0, player.getId());
        if (found.isEmpty()) {
            return refuse(player, "empty");
        }
        if (gunners.values().stream().anyMatch(one -> one.ship == ship.id && one.controller.equals(local))) {
            return refuse(player, "busy");
        }
        if (mine != null) {
            drop(player.getUUID());
        }
        ServerLevel level = player.level();
        ArmorStand stand = new ArmorStand(EntityTypes.ARMOR_STAND, level);
        CompoundTag marker = new CompoundTag();
        marker.putBoolean("Marker", true);
        marker.putBoolean("Invisible", true);
        marker.putBoolean("NoGravity", true);
        stand.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), marker));
        Vec3 back = entity.toShip(player.position());
        // Facing the way the turret does, so that it does not swing round at once.
        float rest = found.getFirst().rest();
        Vector3f ahead = entity.turning().transform(new Vector3f((float) -Math.sin(Math.toRadians(rest)), 0,
                (float) Math.cos(Math.toRadians(rest))));
        player.teleportTo(level, player.getX(), player.getY(), player.getZ(), Set.of(),
                (float) Math.toDegrees(Math.atan2(-ahead.x, ahead.z)), 0, true);
        Vec3 seat = entity.toWorld(Vec3.atCenterOf(local).add(0, 0.6, 0), entity.position(), entity.turning());
        stand.setPos(seat);
        level.addFreshEntity(stand);
        stand.startRiding(entity, true, false);
        gunners.put(player.getUUID(), new Gunner(ship.id, local, stand, back));
        tell(entity, shipyard, at.subtract(local), ship.id, level);
        player.startRiding(stand, true, true);
        player.sendOverlayMessage(Component.translatable("astrafabrica.turret.taken"));
        return true;
    }

    private static boolean refuse(ServerPlayer player, String why) {
        player.sendOverlayMessage(Component.translatable("astrafabrica.motion.stopped." + why));
        return false;
    }

    /** Tells the clients which turrets of a ship somebody is at. */
    private void tell(ShipEntity entity, ServerLevel shipyard, BlockPos plot, int ship, ServerLevel level) {
        List<Turret> all = new ArrayList<>();
        gunners.forEach((id, one) -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
            if (one.ship == ship && player != null) {
                all.addAll(turrets(entity, shipyard, plot.offset(one.controller), one.controller, one.stand.getId(),
                        player.getId()));
            }
        });
        entity.turrets(all);
    }

    /**
     * Lets go of every turret of a ship. Returns where in the grid each gunner had got on from, for a ship that is set
     * down or wrecked with them.
     */
    Map<ServerPlayer, Vec3> release(int ship) {
        Map<ServerPlayer, Vec3> from = new HashMap<>();
        for (Map.Entry<UUID, Gunner> one : List.copyOf(gunners.entrySet())) {
            if (one.getValue().ship != ship) {
                continue;
            }
            ServerPlayer player = ((ServerLevel) one.getValue().stand.level()).getServer().getPlayerList()
                    .getPlayer(one.getKey());
            if (player != null) {
                from.put(player, one.getValue().back);
            }
            drop(one.getKey());
        }
        return from;
    }

    /**
     * Takes a gunner off. Where they stand then is for their client, which has the ship a little behind where it is
     * here, to say: a place told from here would be off a fast ship.
     */
    private void drop(UUID id) {
        Gunner gunner = gunners.remove(id);
        if (gunner == null) {
            return;
        }
        ServerLevel level = (ServerLevel) gunner.stand.level();
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
        if (player != null && player.level() == level && player.isAlive()) {
            if (player.getVehicle() == gunner.stand) {
                player.stopRiding();
            }
        }
        gunner.stand.discard();
    }

    void tick(ShipEntity entity, ShipRecords.Ship ship, ServerLevel shipyard, BlockPos plot, ShipWorld world,
              long time) {
        if (shipyard == null || gunners.values().stream().noneMatch(one -> one.ship == ship.id)
                && entity.turretData().isEmpty()) {
            return;
        }
        ServerLevel level = (ServerLevel) entity.level();
        for (Map.Entry<UUID, Gunner> entry : List.copyOf(gunners.entrySet())) {
            Gunner gunner = entry.getValue();
            if (gunner.ship != ship.id) {
                continue;
            }
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(entry.getKey());
            if (player == null || !player.isAlive() || player.isSpectator() || player.getVehicle() != gunner.stand
                    || gunner.stand.getVehicle() != entity || !entity.blocks().containsKey(gunner.controller)
                    || turrets(entity, shipyard, plot.offset(gunner.controller), gunner.controller,
                            gunner.stand.getId(), player.getId()).isEmpty()) {
                drop(entry.getKey());
            } else if (player.getLastClientInput().jump() && time >= gunner.next) {
                gunner.next = time + COOLDOWN;
                fire(player, ship, entity, shipyard, plot, world, gunner);
            }
        }
        tell(entity, shipyard, plot, ship.id, level);
    }

    /** Fires every cannon that has ammunition and room, as a turret on the ground does. */
    private void fire(ServerPlayer player, ShipRecords.Ship ship, ShipEntity entity, ServerLevel shipyard,
                      BlockPos plot, ShipWorld world, Gunner gunner) {
        ServerLevel level = player.level();
        BlockPos controller = plot.offset(gunner.controller);
        List<Turret> turrets = turrets(entity, shipyard, controller, gunner.controller, gunner.stand.getId(),
                player.getId());
        Set<BlockPos> own = new java.util.HashSet<>();
        own.add(gunner.controller);
        turrets.forEach(turret -> own.addAll(turret.cells()));
        Quaternionf turning = entity.turning();
        Vec3 eye = entity.toShip(player.getEyePosition());
        ShipWorld.Pose pose = world.state(ship.id).pose();
        Vec3 speed = new Vec3(pose.vx(), pose.vy(), pose.vz()).scale(0.05);
        int shots = 0;
        boolean dry = false;
        boolean dead = false;
        for (Turret turret : turrets) {
            Vec3 look = turret.look(player.getViewVector(1.0F), turning);
            Vec3 target = looked(level, entity, own, eye, look);
            Vec3 middle = Vec3.ZERO;
            int cannons = 0;
            for (BlockPos cell : turret.cells()) {
                if (entity.blocks().get(cell).getBlock() instanceof CannonBlock) {
                    middle = middle.add(turret.pivot()
                            .add(turret.turned(Vec3.atCenterOf(cell).subtract(turret.pivot()), look)));
                    cannons++;
                }
            }
            middle = middle.scale(1.0 / Math.max(1, cannons));
            for (BlockPos cell : turret.cells()) {
                BlockState state = entity.blocks().get(cell);
                if (!(state.getBlock() instanceof CannonBlock)) {
                    continue;
                }
                Direction facing = state.getValue(CannonBlock.FACING);
                // Cannons standing one behind another are one barrel: the foremost fires for all of them.
                if (alike(entity, turret, cell.relative(facing), state)) {
                    continue;
                }
                int row = 1;
                while (alike(entity, turret, cell.relative(facing.getOpposite(), row), state)) {
                    row++;
                }
                boolean bullets = state.getBlock() == Content.arrowCannon.get();
                Vec3 way = turret.turned(Vec3.atLowerCornerOf(facing.getUnitVec3i()), look);
                Vec3 muzzle = turret.pivot()
                        .add(turret.turned(Vec3.atCenterOf(cell).subtract(turret.pivot()), look)).add(way.scale(0.6));
                if (facing.toYRot() == turret.rest() && facing.getAxis() != Direction.Axis.Y) {
                    Vec3 beside = muzzle.subtract(middle);
                    way = target.add(beside.subtract(look.scale(beside.dot(look)))).subtract(muzzle).normalize();
                }
                Vec3 from = clear(level, entity, own, muzzle, way);
                if (from == null) {
                    continue;
                }
                ItemStack first = null;
                int loaded = 0;
                while (loaded < row) {
                    ItemStack ammunition = ammunition(shipyard, plot, ship.cells, bullets, first);
                    if (ammunition == null) {
                        break;
                    }
                    int cost = bullets ? BULLET : ROCKET;
                    // Free from a source beside the controller, else from the store of the ship.
                    if (!Breathing.of(level.getServer()).shoot(shipyard, controller, cost)
                            && !world.draw(ship.id, cost)) {
                        dead = true;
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
                Vector3f aimed = turning.transform(new Vector3f((float) way.x, (float) way.y, (float) way.z));
                guns.shoot(level, ship.id, player, first, entity.toWorld(from, entity.position(), turning),
                        new Vec3(aimed.x, aimed.y, aimed.z).normalize(), speed, loaded);
                shots++;
            }
        }
        if (shots == 0 && (dry || dead)) {
            player.sendOverlayMessage(Component.translatable(
                    dead ? "astrafabrica.turret.no_power" : "astrafabrica.turret.no_ammunition"));
        }
    }

    private static boolean alike(ShipEntity entity, Turret turret, BlockPos cell, BlockState cannon) {
        BlockState there = entity.blocks().get(cell);
        return turret.cells().contains(cell) && there != null && there.getBlock() == cannon.getBlock()
                && there.getValue(CannonBlock.FACING) == cannon.getValue(CannonBlock.FACING);
    }

    /** Whether something of the ship or of the world is at a place of the grid, the turret itself not counting. */
    private static boolean blocked(ServerLevel level, ShipEntity entity, Set<BlockPos> own, Vec3 at) {
        BlockPos cell = BlockPos.containing(at);
        if (own.contains(cell)) {
            return false;
        }
        if (entity.blocks().containsKey(cell)) {
            return true;
        }
        BlockPos outside = BlockPos.containing(entity.toWorld(at, entity.position(), entity.turning()));
        return !level.getBlockState(outside).getCollisionShape(level, outside).isEmpty();
    }

    private static Vec3 looked(ServerLevel level, ShipEntity entity, Set<BlockPos> own, Vec3 eye, Vec3 way) {
        double along = 5;
        while (along < 80 && !blocked(level, entity, own, eye.add(way.scale(along)))) {
            along += 0.25;
        }
        return eye.add(way.scale(along));
    }

    /** Where a shot may start: past the blocks of the turret on its way. Null when something is before the muzzle. */
    private static @Nullable Vec3 clear(ServerLevel level, ShipEntity entity, Set<BlockPos> own, Vec3 muzzle,
                                        Vec3 way) {
        double start = 0;
        for (double along = 0; along <= 6; along += 0.1) {
            if (own.contains(BlockPos.containing(muzzle.add(way.scale(along))))) {
                start = along + 0.3;
            }
        }
        for (double along = 0; along <= start + 0.5; along += 0.1) {
            if (blocked(level, entity, own, muzzle.add(way.scale(along)))) {
                return null;
            }
        }
        return muzzle.add(way.scale(start));
    }

    /** A stack of any ammunition store aboard to take a piece from; after the first piece, only more of the same. */
    private static @Nullable ItemStack ammunition(ServerLevel shipyard, BlockPos plot, List<BlockPos> cells,
                                                  boolean bullets, @Nullable ItemStack like) {
        for (BlockPos local : cells) {
            if (shipyard.getBlockEntity(plot.offset(local)) instanceof AmmoStoreBlockEntity store) {
                for (int slot = 0; slot < store.getContainerSize(); slot++) {
                    ItemStack stack = store.getItem(slot);
                    if (!stack.isEmpty() && (like != null ? ItemStack.isSameItemSameComponents(stack, like) : bullets
                            ? stack.getItem() instanceof BulletItem
                            : stack.is(Items.FIREWORK_ROCKET) || stack.is(Items.FIRE_CHARGE))) {
                        store.setChanged();
                        return stack;
                    }
                }
            }
        }
        return null;
    }
}
