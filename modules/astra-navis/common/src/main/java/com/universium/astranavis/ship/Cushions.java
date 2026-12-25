package com.universium.astranavis.ship;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The cushions of flying ships. A cushion is an entity held by the block under it, which a flying ship has no more of
 * in the world: it rides the ship instead. The ship's record is what counts, and the entities are made from it.
 */
final class Cushions {
    private record Seated(Cushion entity, ShipRecords.Seat seat) {
    }

    private final Map<Integer, List<Seated>> seated = new HashMap<>();

    /** The cushions lying on any of these blocks of the world. */
    static List<Cushion> on(ServerLevel level, Set<BlockPos> blocks) {
        AABB around = null;
        for (BlockPos at : blocks) {
            around = around == null ? new AABB(at) : around.minmax(new AABB(at));
        }
        return around == null ? List.of() : level.getEntitiesOfClass(Cushion.class, around.inflate(1),
                cushion -> !cushion.isPassenger() && (blocks.contains(cushion.blockPosition())
                        || blocks.contains(BlockPos.containing(cushion.position().add(0, -0.1, 0)))));
    }

    /** Takes cushions found {@link #on} the blocks of a ship onto it, once the ship is there. */
    static void take(ShipEntity ship, ShipRecords.Ship record, List<Cushion> found) {
        record.cushions = found.stream()
                .map(cushion -> new ShipRecords.Seat(ship.toShip(cushion.position()),
                        Mth.wrapDegrees(cushion.getYRot() - yaw(ship)), cushion.getColor()))
                .toList();
        found.forEach(Entity::discard);
    }

    /** Which way the front of a ship is, as entities tell their turning. */
    private static float yaw(ShipEntity ship) {
        return (float) -Math.toDegrees(Hull.yaw(ship.turning()));
    }

    private static Cushion make(ServerLevel level, ShipRecords.Seat seat, Vec3 at, float yaw) {
        Cushion cushion = EntityTypes.CUSHION.create(level, EntitySpawnReason.LOAD);
        cushion.setColor(seat.color());
        cushion.setPos(at);
        cushion.setYRot(yaw);
        return cushion;
    }

    /** Puts the cushions of a record on its ship's entity, instead of any there were. */
    void board(ShipEntity ship, ShipRecords.Ship record) {
        clear(record.id);
        List<Seated> boarded = new ArrayList<>();
        ServerLevel level = (ServerLevel) ship.level();
        for (ShipRecords.Seat seat : record.cushions) {
            Cushion cushion = make(level, seat, ship.toWorld(seat.at(), ship.position(), ship.turning()),
                    yaw(ship) + seat.yaw());
            level.addFreshEntity(cushion);
            cushion.startRiding(ship, true, false);
            boarded.add(new Seated(cushion, seat));
        }
        seated.put(record.id, boarded);
        tell(ship, boarded);
    }

    /** Takes the entities away, with the record as it is. Before the ship's own entity goes. */
    void clear(int id) {
        List<Seated> gone = seated.remove(id);
        if (gone != null) {
            gone.forEach(one -> one.entity().discard());
        }
    }

    /** Forgets cushions that somebody broke, and moves whoever sits on one with the ship. */
    boolean tick(ShipEntity ship, ShipRecords.Ship record) {
        List<Seated> all = seated.getOrDefault(record.id, List.of());
        boolean broken = all.removeIf(one -> one.entity().isRemoved());
        if (broken) {
            record.cushions = all.stream().map(Seated::seat).toList();
            tell(ship, all);
        }
        all.forEach(one -> one.entity().getPassengers().forEach(one.entity()::positionRider));
        return broken;
    }

    /** Drops the cushions that lay on blocks a ship has lost. */
    void knockOut(ShipEntity ship, ShipRecords.Ship record, Set<BlockPos> gone) {
        List<Seated> all = seated.getOrDefault(record.id, List.of());
        for (Seated one : List.copyOf(all)) {
            if (gone.contains(BlockPos.containing(one.seat().at().add(0, -0.1, 0)))) {
                drop(one.entity());
                all.remove(one);
            }
        }
        record.cushions = all.stream().map(Seated::seat).toList();
        tell(ship, all);
    }

    /** Drops them all where they are: the ship is destroyed. */
    void wreck(ShipRecords.Ship record) {
        seated.getOrDefault(record.id, List.of()).forEach(one -> drop(one.entity()));
        record.cushions = List.of();
    }

    private static void drop(Cushion cushion) {
        ServerLevel level = (ServerLevel) cushion.level();
        cushion.ejectPassengers();
        level.addFreshEntity(new ItemEntity(level, cushion.getX(), cushion.getY(), cushion.getZ(),
                cushion.getPickResult()));
        cushion.discard();
    }

    /** Puts them down with a ship's blocks, turned as the blocks are; {@code to} tells where a grid place went. */
    static void land(ServerLevel level, ShipRecords.Ship record, java.util.function.Function<Vec3, Vec3> to,
                     float turned) {
        for (ShipRecords.Seat seat : record.cushions) {
            level.addFreshEntity(make(level, seat, to.apply(seat.at()), turned + seat.yaw()));
        }
    }

    private static void tell(ShipEntity ship, List<Seated> all) {
        StringBuilder places = new StringBuilder();
        for (Seated one : all) {
            Vec3 at = one.seat().at();
            places.append(one.entity().getId()).append(' ').append((float) at.x).append(' ').append((float) at.y)
                    .append(' ').append((float) at.z).append(';');
        }
        ship.seats(places.toString());
    }
}
