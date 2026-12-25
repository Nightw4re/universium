package com.universium.astranavis.client;

import com.universium.astranavis.ship.Hull;
import com.universium.astranavis.ship.ShipEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/** Keeps the third person view of a pilot behind the ship, if they want it so. */
final class Chase {
    /** The mouse has to rest this many ticks before the view goes back. */
    private static final int REST = 60;
    private static float left = Float.NaN;
    private static int rested;

    private Chase() {
    }

    static void tick(LocalPlayer player) {
        Settings.CameraMode mode = Settings.camera();
        if (!(player.getVehicle() instanceof ShipEntity ship) || mode == Settings.CameraMode.FREE
                || Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            left = Float.NaN;
            return;
        }
        // Turned since this last set it: by the mouse.
        rested = !Float.isNaN(left) && Math.abs(Mth.wrapDegrees(player.getYRot() - left)) < 0.5F ? rested + 1 : 0;
        if (mode == Settings.CameraMode.BEHIND || rested >= REST) {
            float behind = (float) -Math.toDegrees(Hull.yaw(ship.turning()));
            player.setYRot(player.getYRot() + Mth.wrapDegrees(behind - player.getYRot()) * 0.15F);
        }
        left = player.getYRot();
    }
}
