package com.universium.astranavis.ship;

import com.universium.astrafabrica.core.Aim;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

/**
 * A turret of Astra Fabrica that somebody is at aboard a flying ship, the same on both sides. All places are in the
 * grid of the ship, so that the turret turns with the ship and after the eyes of its gunner.
 *
 * @param stand the entity the gunner sits on
 * @param pivot the middle of the hinge
 * @param rest  which way the turret faces as it was built, as a yaw
 * @param cells its blocks
 */
public record Turret(int stand, int gunner, BlockPos controller, Vec3 pivot, float rest, List<BlockPos> cells) {
    private static final int MOST_TOLD = 30_000;
    /** Where above the middle of the controller the gunner sits. */
    private static final double RISE = 0.6;

    /** A look of the world in the grid of a ship turned like this. */
    public Vec3 look(Vec3 world, Quaternionfc ship) {
        Vector3f local = new Quaternionf(ship).normalize().conjugate()
                .transform(new Vector3f((float) world.x, (float) world.y, (float) world.z));
        return new Vec3(local.x, local.y, local.z);
    }

    /** An arm of the turret as it was built, turned after a look in the grid. */
    public Vec3 turned(Vec3 arm, Vec3 look) {
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        float pitch = (float) Math.toDegrees(-Math.asin(Math.clamp(look.y / Math.max(1.0E-6, look.length()), -1, 1)));
        double[] now = Aim.turn(arm.x, arm.y, arm.z, rest, yaw, pitch);
        return new Vec3(now[0], now[1], now[2]);
    }

    /** The same turning, as a model takes it. */
    public Quaternionf turn(Vec3 look) {
        Matrix3f matrix = new Matrix3f();
        Vec3 x = turned(new Vec3(1, 0, 0), look);
        Vec3 y = turned(new Vec3(0, 1, 0), look);
        Vec3 z = turned(new Vec3(0, 0, 1), look);
        matrix.set((float) x.x, (float) x.y, (float) x.z, (float) y.x, (float) y.y, (float) y.z,
                (float) z.x, (float) z.y, (float) z.z);
        return new Quaternionf().setFromNormalized(matrix);
    }

    /** Where the gunner sits: on the controller, which goes round with a turret that it touches. */
    public Vec3 seat(Vec3 look) {
        Vec3 at = Vec3.atCenterOf(controller).add(0, RISE, 0);
        return cells.stream().anyMatch(cell -> cell.distManhattan(controller) == 1)
                ? pivot.add(turned(at.subtract(pivot), look)) : at;
    }

    static String write(List<Turret> turrets) {
        StringBuilder told = new StringBuilder();
        for (Turret one : turrets) {
            told.append(one.stand).append(' ').append(one.gunner).append(' ').append(one.controller.getX()).append(' ')
                    .append(one.controller.getY()).append(' ').append(one.controller.getZ()).append(' ')
                    .append(one.pivot.x).append(' ').append(one.pivot.y).append(' ').append(one.pivot.z).append(' ')
                    .append(one.rest);
            for (BlockPos cell : one.cells) {
                // What a synced string holds is limited; blocks of a huge turret past it are drawn standing.
                if (told.length() > MOST_TOLD) {
                    break;
                }
                told.append(' ').append(cell.getX()).append(' ').append(cell.getY()).append(' ').append(cell.getZ());
            }
            told.append(';');
        }
        return told.toString();
    }

    static List<Turret> read(String told) {
        List<Turret> turrets = new ArrayList<>();
        for (String one : told.split(";")) {
            String[] parts = one.split(" ");
            if (parts.length < 9) {
                continue;
            }
            List<BlockPos> cells = new ArrayList<>();
            for (int i = 9; i + 2 < parts.length; i += 3) {
                cells.add(new BlockPos(Integer.parseInt(parts[i]), Integer.parseInt(parts[i + 1]),
                        Integer.parseInt(parts[i + 2])));
            }
            turrets.add(new Turret(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]),
                    new BlockPos(Integer.parseInt(parts[2]), Integer.parseInt(parts[3]), Integer.parseInt(parts[4])),
                    new Vec3(Double.parseDouble(parts[5]), Double.parseDouble(parts[6]),
                            Double.parseDouble(parts[7])), Float.parseFloat(parts[8]), cells));
        }
        return turrets;
    }
}
