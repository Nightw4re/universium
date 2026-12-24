package com.universium.astraporta.portals;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.core.geometry.GateShape;
import com.universium.astraporta.core.geometry.Plane;
import com.universium.astraporta.core.geometry.Pos;
import com.universium.astraporta.core.geometry.Vec;
import com.universium.astraporta.gate.GateRecord;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import qouteall.imm_ptl.core.portal.Portal;
import qouteall.imm_ptl.core.portal.shape.SpecialFlatPortalShape;
import qouteall.q_misc_util.my_util.DQuaternion;
import qouteall.q_misc_util.my_util.Mesh2D;

/**
 * The view through a gate, drawn by Immersive Portals Continued (or another build of Immersive Portals): two one-sided portals in the origin's opening, one for
 * each face. They are only visible. Nothing teleports through them and nothing is reached through them, so shields,
 * permissions and fit stay with the gate. As with the other view library, only upright gates between two
 * dimensions are shown. Loaded only when the library is there.
 */
public final class ImmersivePortalsVision {
    private ImmersivePortalsVision() {
    }

    public static boolean open(MinecraftServer server, GateRecord from, GateShape fromShape, GateRecord to,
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
                // Towards whoever stands in front of this face, who looks against it.
                Vec3 normal = axis(fromShape.plane()).scale(side);
                Vec3 up = new Vec3(0, 1, 0);
                Vec3 across = up.cross(normal);
                Portal portal = new Portal(Portal.ENTITY_TYPE, level);
                portal.setUUID(Views.id(from, side));
                portal.setOriginPos(center(fromShape));
                portal.setDestinationDimension(destination);
                portal.setDestination(center(toShape));
                portal.setOrientationAndSize(across, up, fromShape.width(), fromShape.height());
                portal.setRotationTransformation(DQuaternion.rotationByRadians(up,
                        Math.atan2(out.x, out.z) - Math.atan2(-normal.x, -normal.z)));
                portal.setPortalShape(new SpecialFlatPortalShape(outline(fromShape, across)));
                portal.setTeleportable(false);
                portal.setInteractable(false);
                portal.setCrossPortalCollisionEnabled(false);
                Views.OPEN.add(portal.getUUID());
                if (!level.addFreshEntity(portal)) {
                    throw new IllegalStateException("the level refused the portal");
                }
            }
            return true;
        } catch (RuntimeException e) {
            AstraPorta.LOGGER.warn("No view through the gate {}", from.address, e);
            Views.close(server, from);
            return false;
        }
    }

    private static Vec3 axis(Plane plane) {
        return plane == Plane.XY ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
    }

    private static Vec3 center(GateShape shape) {
        Vec at = shape.center();
        return new Vec3(at.x(), at.y(), at.z());
    }

    /** The opening, cell by cell, in the portal's own measure: from -1 to 1 across and up. */
    private static Mesh2D outline(GateShape shape, Vec3 across) {
        Vec middle = shape.center();
        double direction = across.x + across.z;
        double halfWidth = shape.width() / 2.0;
        double halfHeight = shape.height() / 2.0;
        Mesh2D mesh = new Mesh2D();
        for (Pos cell : shape.opening()) {
            double u = (shape.plane().u(cell) + 0.5 - shape.plane().u(middle)) * direction;
            double v = shape.plane().v(cell) + 0.5 - shape.plane().v(middle);
            mesh.addQuad((u - 0.5) / halfWidth, (v - 0.5) / halfHeight,
                    (u + 0.5) / halfWidth, (v + 0.5) / halfHeight);
        }
        return mesh;
    }

    private static ResourceKey<Level> key(GateRecord gate) {
        return ResourceKey.create(Registries.DIMENSION, Identifier.parse(gate.dimension()));
    }

    private static ServerLevel level(MinecraftServer server, GateRecord gate) {
        return server.getLevel(key(gate));
    }
}
