package com.universium.astranavis.ship;

import com.universium.astrafabrica.api.Shields;
import com.universium.astranavis.core.ShipWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The shields of Astra Fabrica that keep mobs or players out stop ships too. */
final class ShieldWalls {
    /** The outside of a ship in its grid, and the blocks it was worked out from. */
    private record Outside(List<BlockPos> of, List<Vec3> points) {
    }

    private final Map<Integer, Outside> outsides = new HashMap<>();

    /** Whether a shield stops the step a ship has just made. */
    boolean stops(ServerLevel level, ShipRecords.Ship ship, ShipWorld.Pose was, ShipWorld.Pose now) {
        if (was.x() == now.x() && was.y() == now.y() && was.z() == now.z() && was.qx() == now.qx()
                && was.qy() == now.qy() && was.qz() == now.qz() && was.qw() == now.qw()) {
            return false;
        }
        Outside outside = outsides.get(ship.id);
        // A ship that loses blocks gets a new list of them.
        if (outside == null || outside.of() != ship.cells) {
            outside = new Outside(ship.cells, outside(ship.cells));
            outsides.put(ship.id, outside);
        }
        return Shields.stops(level, placed(outside.points(), was), placed(outside.points(), now));
    }

    void forget(int ship) {
        outsides.remove(ship);
    }

    /** Corners of the blocks on the outside: all that stick out, and one every few blocks of the rest. */
    private static List<Vec3> outside(List<BlockPos> cells) {
        Map<BlockPos, Integer> corners = new HashMap<>();
        for (BlockPos cell : cells) {
            for (int corner = 0; corner < 8; corner++) {
                corners.merge(cell.offset(corner & 1, corner >> 1 & 1, corner >> 2), 1, Integer::sum);
            }
        }
        List<Vec3> points = new ArrayList<>();
        corners.forEach((at, blocks) -> {
            if (blocks == 1 || blocks < 8 && Math.floorMod(at.getX() + at.getY() + at.getZ(), 3) == 0) {
                points.add(Vec3.atLowerCornerOf(at));
            }
        });
        return points;
    }

    private static List<Vec3> placed(List<Vec3> points, ShipWorld.Pose pose) {
        Quaterniond rotation = new Quaterniond(pose.qx(), pose.qy(), pose.qz(), pose.qw());
        return points.stream().map(point -> {
            Vector3d at = rotation.transform(new Vector3d(point.x, point.y, point.z));
            return new Vec3(pose.x() + at.x, pose.y() + at.y, pose.z() + at.z);
        }).toList();
    }
}
