package com.universium.astrafabrica.client;

import com.universium.astrafabrica.api.Outlines;
import com.universium.astrafabrica.outline.ShownOutline;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;

/** Draws the edges a server asked for. Each loader calls {@link #tick} every client tick. */
public final class Outlining {
    /** How long what was told is drawn, in ticks. */
    private static final int LASTS = 12;

    private static List<ShownOutline.Bar> bars = List.of();
    private static ClientLevel where;
    private static int left;

    private Outlining() {
    }

    public static void receive(ShownOutline told) {
        bars = told.bars();
        where = Minecraft.getInstance().level;
        left = LASTS;
    }

    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (left <= 0 || minecraft.level != where) {
            return;
        }
        if (!minecraft.isPaused()) {
            left--;
        }
        try (var drawing = minecraft.collectPerTickGizmos()) {
            for (ShownOutline.Bar bar : bars) {
                // The colours of concrete, which the edges of the drill are made of.
                boolean corner = bar.around() == Outlines.CORNER;
                double thick = corner ? 0.09 : 0.06;
                double x = bar.from().getX() - thick / 2;
                double y = bar.from().getY() - thick / 2;
                double z = bar.from().getZ() - thick / 2;
                Gizmos.cuboid(new AABB(x, y, z, x + thick + (bar.axis() == 0 ? bar.length() : 0),
                        y + thick + (bar.axis() == 1 ? bar.length() : 0),
                        z + thick + (bar.axis() == 2 ? bar.length() : 0)),
                        GizmoStyle.fill(corner ? 0xFF2489C7 : 0xFFCFD5D6));
            }
        }
    }
}
