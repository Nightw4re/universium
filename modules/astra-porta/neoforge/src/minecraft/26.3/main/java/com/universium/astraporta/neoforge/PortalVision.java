package com.universium.astraporta.neoforge;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.core.geometry.GateShape;
import com.universium.astraporta.core.geometry.Plane;
import com.universium.astraporta.core.geometry.Pos;
import com.universium.astraporta.core.geometry.Vec;
import com.universium.astraporta.gate.GateRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.night.ipreforged.api.ReforgedApi;
import net.night.ipreforged.core.geom.Rect2D;
import net.night.ipreforged.core.geom.RectUnionShape;
import net.night.ipreforged.core.math.Quat;
import net.night.ipreforged.core.math.Vec3D;
import net.night.ipreforged.core.portal.PortalFlags;
import net.night.ipreforged.portal.PortalEntity;

/**
 * The view through a gate, drawn by Immersive Portals Reforged: two one-sided portals in the origin's opening, one for
 * each face. They are only visible. Nothing teleports through them and nothing is reached through them, so shields,
 * permissions and fit stay with the gate. The library draws upright views between two dimensions; elsewhere the water
 * stays.
 */
final class PortalVision {
    static final String LIBRARY = "ipreforged";

    private PortalVision() {
    }

    static boolean open(MinecraftServer server, GateRecord from, GateShape fromShape, GateRecord to,
                        GateShape toShape) {
        if (from.dimension().equals(to.dimension()) || !fromShape.plane().vertical() || !toShape.plane().vertical()) {
            return false;
        }
        ServerLevel level = level(server, from);
        ResourceKey<Level> destination = key(to);
        if (level == null || server.getLevel(destination) == null) {
            return false;
        }
        try {
            // Where a traveller comes out, so the view looks the same way.
            Vec3 out = axis(toShape.plane()).scale(to.exitSide);
            for (int side : new int[]{1, -1}) {
                Direction front = Direction.getApproximateNearest(axis(fromShape.plane()).scale(side));
                // Whoever stands in front looks against the face's direction.
                Vec3 in = axis(fromShape.plane()).scale(-side);
                ReforgedApi.get().portals().builder(level)
                        .origin(center(fromShape))
                        .facing(front)
                        .shape(outline(fromShape, front))
                        .destination(destination, center(toShape))
                        .rotation(Quat.axisAngle(new Vec3D(0, 1, 0), Math.atan2(out.x, out.z) - Math.atan2(in.x, in.z)))
                        .flags(PortalFlags.VISIBLE | PortalFlags.OCCLUSION_CULLABLE)
                        .groupId(id(from, side))
                        .build();
            }
            return true;
        } catch (RuntimeException e) {
            AstraPorta.LOGGER.warn("No view through the gate {}", from.address, e);
            close(server, from, fromShape);
            return false;
        }
    }

    static void close(MinecraftServer server, GateRecord from, GateShape fromShape) {
        ServerLevel level = level(server, from);
        if (level == null || fromShape == null) {
            return;
        }
        AABB around = AABB.ofSize(center(fromShape), 4 + fromShape.width() * 2, 4 + fromShape.height() * 2,
                4 + fromShape.width() * 2);
        level.getEntitiesOfClass(PortalEntity.class, around,
                        portal -> portal.getUUID().equals(id(from, 1)) || portal.getUUID().equals(id(from, -1)))
                .forEach(PortalEntity::discard);
    }

    private static UUID id(GateRecord gate, int side) {
        return new UUID(ViewFilter.MARK, gate.id.getLeastSignificantBits() ^ (side > 0 ? 0 : 1));
    }

    private static Vec3 axis(Plane plane) {
        return plane == Plane.XY ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
    }

    private static Vec3 center(GateShape shape) {
        Vec at = shape.center();
        return new Vec3(at.x(), at.y(), at.z());
    }

    /** The opening, cell by cell, seen from the face: its width runs the other way on two of the four faces. */
    private static RectUnionShape outline(GateShape shape, Direction front) {
        int mirror = front == Direction.SOUTH || front == Direction.WEST ? 1 : -1;
        Vec middle = shape.center();
        List<Rect2D> cells = new ArrayList<>();
        for (Pos cell : shape.opening()) {
            double u = (shape.plane().u(cell) + 0.5 - shape.plane().u(middle)) * mirror;
            double v = shape.plane().v(cell) + 0.5 - shape.plane().v(middle);
            cells.add(new Rect2D(u - 0.5, v - 0.5, u + 0.5, v + 0.5));
        }
        return RectUnionShape.of(cells);
    }

    private static ResourceKey<Level> key(GateRecord gate) {
        return ResourceKey.create(Registries.DIMENSION, Identifier.parse(gate.dimension()));
    }

    private static ServerLevel level(MinecraftServer server, GateRecord gate) {
        return server.getLevel(key(gate));
    }
}
