package com.universium.astranavis.client;

import com.universium.astranavis.ship.ShipEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** The third person view of a pilot: the whole ship, not the one at the helm. */
public final class ShipView {
    private ShipView() {
    }

    /** What the camera looks at while this entity sits at a helm, or null when the view is the usual one. */
    public static ShipEntity of(Entity viewer) {
        return viewer.getRootVehicle() instanceof ShipEntity ship && !ship.parts().isEmpty() ? ship : null;
    }

    public static Vec3 target(ShipEntity ship, float partial) {
        return ship.toWorld(ship.middle(), ship.getPosition(partial), ship.rotation(partial));
    }

    /**
     * Far enough for a ball around the ship to fit the height of the screen, but not so far that the helm leaves what
     * the client renders, which would hide the whole ship.
     */
    public static float distance(ShipEntity ship) {
        var options = Minecraft.getInstance().options;
        double half = Math.toRadians(options.fov().get()) / 2;
        double seen = options.getEffectiveRenderDistance() * 16 * 0.75 - ship.middle().length();
        return (float) Math.max(4, Math.min(ship.radius() / Math.sin(half), seen));
    }
}
