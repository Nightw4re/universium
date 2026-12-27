package com.universium.astranavis.client;

import com.universium.astranavis.ship.ShipEntity;
import com.universium.astranavis.ship.ShipStatus;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** What those aboard read about the ship, in the top left corner: at the helm and standing on it. */
public final class HelmHud {
    private static final int PLAIN = 0xFFFFFFFF;
    private static final int LOW = 0xFFFFD040;
    private static final int BAD = 0xFFFF6050;
    private static ShipStatus status;

    private HelmHud() {
    }

    public static void receive(ShipStatus told) {
        status = told;
    }

    /** The status last told about the ship the player is on, or null. */
    public static ShipStatus shown() {
        LocalPlayer player = Minecraft.getInstance().player;
        ShipEntity ship = on(player);
        return Settings.hud() && ship != null && status != null && status.entity() == ship.getId() ? status : null;
    }

    private static ShipEntity on(LocalPlayer player) {
        if (player == null) {
            return null;
        }
        return player.getVehicle() instanceof ShipEntity ridden ? ridden : Deck.aboardShip();
    }

    private record Line(Component text, int colour) {
    }

    public static void draw(GuiGraphicsExtractor graphics) {
        ShipStatus now = shown();
        if (now == null) {
            return;
        }
        ShipEntity ship = on(Minecraft.getInstance().player);
        List<Line> lines = new ArrayList<>();
        lines.add(line(now.energy() < now.used() ? BAD : now.made() < now.used() ? LOW : PLAIN, "energy",
                round(now.energy()), round(now.storage()), round(now.made()), round(now.used())));
        lines.add(line(PLAIN, "flight", round(ship.getY()), String.format("%.1f", now.speed())));
        if (now.weight() > 0) {
            if (now.lift() <= 0) {
                lines.add(line(now.upright() > 0 ? BAD : LOW, "no_lift"));
            } else {
                long share = round(100 * now.weight() / now.lift());
                lines.add(line(share > 100 ? BAD : share > 80 ? LOW : PLAIN, "lift", share));
            }
        }
        if (now.shieldCapacity() > 0) {
            lines.add(line(now.shield() < now.shieldCapacity() / 4 ? BAD
                            : now.shield() < now.shieldCapacity() ? LOW : PLAIN,
                    "shield", round(now.shield()), round(now.shieldCapacity())));
        }
        if (now.airAll() > 0) {
            lines.add(line(now.airOn() < now.airAll() ? BAD : PLAIN, "air", now.airOn(), now.airAll()));
        }
        if (now.charge() > 0) {
            lines.add(line(PLAIN, "travel", round(100 * now.charge())));
        }
        var guns = ship.guns();
        if (!guns.isEmpty()) {
            long ready = guns.stream().filter(gun -> (gun.mask() & 1 << now.group()) != 0).count();
            lines.add(line(ready == 0 ? LOW : PLAIN, "weapons", now.group() + 1, ready, guns.size()));
            lines.add(line(PLAIN, "weapon_keys", Keys.fire.getTranslatedKeyMessage(),
                    Keys.group.getTranslatedKeyMessage(), Keys.guns.getTranslatedKeyMessage()));
            boolean none = now.flight1() + now.flight2() + now.flight3() + now.bullets() == 0;
            lines.add(line(none ? BAD : PLAIN, "ammunition", now.flight1(), now.flight2(), now.flight3(),
                    now.bullets()));
        }
        if (now.auto() > 0) {
            lines.add(line(PLAIN, "auto." + now.auto()));
        }
        if (now.lost() > 0) {
            lines.add(line(BAD, "lost", now.lost()));
        }
        var font = Minecraft.getInstance().font;
        int width = lines.stream().mapToInt(line -> font.width(line.text())).max().orElse(0);
        graphics.fill(2, 2, width + 10, 6 + lines.size() * 10, 0x90000000);
        for (int i = 0; i < lines.size(); i++) {
            graphics.text(font, lines.get(i).text(), 6, 6 + i * 10, lines.get(i).colour());
        }
    }

    private static Line line(int colour, String what, Object... with) {
        return new Line(Component.translatable("astranavis.hud." + what, with), colour);
    }

    private static long round(double value) {
        return Math.round(value);
    }
}
