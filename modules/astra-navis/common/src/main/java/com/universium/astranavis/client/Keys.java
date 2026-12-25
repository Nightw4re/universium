package com.universium.astranavis.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.universium.astranavis.Content;
import com.universium.astranavis.ship.ShipEntity;
import com.universium.astranavis.ship.ShipKeys;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;

/**
 * The keys of the mod at the helm, which players bind as they like. Moving, climbing and sinking use the game's own
 * keys. Each loader registers {@link #all} and calls {@link #tick} every client tick.
 */
public final class Keys {
    public static final Identifier CATEGORY = Content.id("keys");
    public static KeyMapping fire;
    public static KeyMapping travel;
    private static ShipKeys sent = ShipKeys.NONE;

    private Keys() {
    }

    public static List<KeyMapping> all(KeyMapping.Category category) {
        fire = new KeyMapping("key.astranavis.fire", InputConstants.KEY_R, category);
        travel = new KeyMapping("key.astranavis.travel", InputConstants.KEY_V, category);
        return List.of(fire, travel);
    }

    public static void tick(LocalPlayer player, Consumer<ShipKeys> send) {
        ShipKeys now = player.getVehicle() instanceof ShipEntity
                ? new ShipKeys(fire.isDown(), travel.isDown()) : ShipKeys.NONE;
        if (!now.equals(sent)) {
            sent = now;
            send.accept(now);
        }
    }
}
