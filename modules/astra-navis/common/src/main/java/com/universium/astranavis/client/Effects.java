package com.universium.astranavis.client;

import com.universium.astrafabrica.shield.ShieldBlock;
import com.universium.astranavis.Content;
import com.universium.astranavis.ship.ShipEntity;
import com.universium.astranavis.ship.Thrust;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/** What is seen of the engines and shields of the ships around: particles only, nothing lights the world. */
public final class Effects {
    /** The most engines of a ship that show at once. */
    private static final int MOST = 24;
    /** How many ticks a struck shield stays visible. */
    private static final int FLASH = 12;
    private static final Map<Integer, int[]> struck = new HashMap<>();
    /** Counted for the test of the client. */
    public static int shown;

    private Effects() {
    }

    static void tick(ClientLevel level) {
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof ShipEntity ship && !ship.parts().isEmpty()) {
                exhaust(level, ship);
                shield(level, ship);
            }
        }
    }

    private static void exhaust(ClientLevel level, ShipEntity ship) {
        Settings.Exhaust what = Settings.exhaust();
        if (what == Settings.Exhaust.OFF) {
            return;
        }
        Thrust thrust = ship.thrust();
        var engines = ship.parts().stream()
                .filter(part -> BuiltInRegistries.BLOCK.getKey(part.state().getBlock()).getPath().endsWith("engine"))
                .toList();
        RandomSource random = level.getRandom();
        for (int i = 0; i < Math.min(MOST, engines.size()); i++) {
            var part = engines.get(engines.size() <= MOST ? i : random.nextInt(engines.size()));
            Direction facing = part.state().getValue(BlockStateProperties.FACING);
            Vec3 out = away(facing, part.at().getX(), part.at().getZ(), thrust);
            if (out == null) {
                continue;
            }
            Vec3 middle = Vec3.atCenterOf(part.at());
            Vec3 from = ship.toWorld(middle.add(out.scale(0.6)), ship.position(), ship.turning());
            Vec3 way = ship.toWorld(middle.add(out), ship.position(), ship.turning())
                    .subtract(ship.toWorld(middle, ship.position(), ship.turning())).scale(0.25);
            if (what != Settings.Exhaust.PARTICLES) {
                level.addParticle(ParticleTypes.FLAME, from.x, from.y, from.z, way.x, way.y, way.z);
                shown++;
            }
            if (what != Settings.Exhaust.FLAME) {
                level.addParticle(ParticleTypes.SMOKE, from.x, from.y, from.z, way.x, way.y, way.z);
                shown++;
            }
        }
    }

    /** Which way in the grid an engine blows, or null when it is idle. */
    private static Vec3 away(Direction facing, int x, int z, Thrust thrust) {
        if (facing.getAxis() == Direction.Axis.Y) {
            int up = thrust.lifting() ? 1 : thrust.climb();
            return up == 0 ? null : new Vec3(0, -up, 0);
        }
        // Turning towards +x takes a push forward on the -x side and a push to +x ahead of the middle.
        int push = facing.getAxis() == Direction.Axis.Z
                ? Integer.signum(thrust.forward() - thrust.turn() * Integer.signum(x))
                : Integer.signum(thrust.turn() * Integer.signum(z));
        if (push == 0) {
            return null;
        }
        return facing.getAxis() == Direction.Axis.Z ? new Vec3(0, 0, -push) : new Vec3(-push, 0, 0);
    }

    /** Whether a shield aboard is set to show itself. */
    private static boolean shown(ShipEntity ship) {
        return ship.parts().stream().anyMatch(part -> part.state().is(Content.projector.get())
                || part.state().getBlock() instanceof ShieldBlock && part.state().getValue(ShieldBlock.SHOWN));
    }

    private static void shield(ClientLevel level, ShipEntity ship) {
        Settings.Shields when = Settings.shields();
        // Blows seen before this client knew the ship do not flash.
        int[] last = struck.computeIfAbsent(ship.getId(), id -> new int[] {ship.hits(), 0});
        if (ship.hits() != last[0]) {
            last[0] = ship.hits();
            last[1] = FLASH;
        } else if (last[1] > 0) {
            last[1]--;
        }
        // A shield set to be seen is seen all the time, as on the ground; a hidden one only when something hits it.
        // Fabrica draws it where its block is, which for a ship nobody looks at, so it is drawn here.
        int dots = when == Settings.Shields.OFF || ship.shield() <= 0 ? 0
                : last[1] > 0 ? 80 : when == Settings.Shields.ALWAYS || shown(ship) ? 12 : 0;
        if (dots == 0) {
            return;
        }
        // Red when nearly gone, through yellow, to blue when full.
        int colour = Mth.hsvToRgb(ship.shield() * 0.58F, 0.9F, 1.0F);
        var dust = new DustParticleOptions(colour, 1.5F);
        Vec3 middle = ShipView.target(ship, 1.0F);
        double around = ship.radius() + 1;
        RandomSource random = level.getRandom();
        for (int i = 0; i < dots; i++) {
            Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            level.addParticle(dust, middle.x + way.x * around, middle.y + way.y * around, middle.z + way.z * around,
                    0, 0, 0);
            shown++;
        }
    }
}
