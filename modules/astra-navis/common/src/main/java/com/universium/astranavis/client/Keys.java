package com.universium.astranavis.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.universium.astranavis.Content;
import com.universium.astranavis.ship.ShipAuto;
import com.universium.astranavis.ship.ShipEntity;
import com.universium.astranavis.ship.ShipGuns;
import com.universium.astranavis.ship.ShipKeys;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * The keys of the mod at the helm, which players bind as they like. Moving, climbing and sinking use the game's own
 * keys. Each loader registers {@link #all} and calls {@link #tick} every client tick.
 */
public final class Keys {
    public static final Identifier CATEGORY = Content.id("keys");
    public static KeyMapping fire;
    public static KeyMapping travel;
    public static KeyMapping hud;
    public static KeyMapping camera;
    public static KeyMapping settings;
    public static KeyMapping group;
    public static KeyMapping guns;
    public static KeyMapping autopilot;
    public static KeyMapping recall;
    public static KeyMapping stop;
    private static ShipKeys sent = ShipKeys.NONE;

    private Keys() {
    }

    public static List<KeyMapping> all(KeyMapping.Category category) {
        fire = new KeyMapping("key.astranavis.fire", InputConstants.KEY_R, category);
        travel = new KeyMapping("key.astranavis.travel", InputConstants.KEY_V, category);
        hud = new KeyMapping("key.astranavis.hud", InputConstants.KEY_H, category);
        camera = new KeyMapping("key.astranavis.camera", InputConstants.KEY_N, category);
        settings = new KeyMapping("key.astranavis.settings", InputConstants.KEY_O, category);
        group = new KeyMapping("key.astranavis.group", InputConstants.KEY_B, category);
        guns = new KeyMapping("key.astranavis.guns", InputConstants.KEY_J, category);
        autopilot = new KeyMapping("key.astranavis.autopilot", InputConstants.KEY_K, category);
        recall = new KeyMapping("key.astranavis.recall", InputConstants.KEY_U, category);
        stop = new KeyMapping("key.astranavis.stop", InputConstants.KEY_Z, category);
        return List.of(fire, travel, hud, camera, settings, group, guns, autopilot, recall, stop);
    }

    public static void tick(LocalPlayer player, Consumer<CustomPacketPayload> send) {
        ShipAim.sender(send::accept);
        ShipKeys now = player.getVehicle() instanceof ShipEntity
                ? new ShipKeys(fire.isDown(), travel.isDown()) : ShipKeys.NONE;
        if (!now.equals(sent)) {
            sent = now;
            send.accept(now);
        }
        while (hud.consumeClick()) {
            Settings.toggleHud();
        }
        while (camera.consumeClick()) {
            player.sendOverlayMessage(Component.translatable(
                    "astranavis.camera." + Settings.nextCamera().name().toLowerCase(Locale.ROOT)));
        }
        while (group.consumeClick()) {
            if (player.getVehicle() instanceof ShipEntity) {
                send.accept(new ShipGuns(BlockPos.ZERO, ShipGuns.NEXT));
            }
        }
        while (guns.consumeClick()) {
            if (player.getVehicle() instanceof ShipEntity ship) {
                Minecraft.getInstance().gui.setScreen(new GunsScreen(ship, send::accept));
            }
        }
        while (autopilot.consumeClick()) {
            if (player.getVehicle() instanceof ShipEntity) {
                send.accept(new ShipAuto(ShipAuto.CYCLE));
            }
        }
        while (recall.consumeClick()) {
            send.accept(new ShipAuto(ShipAuto.RECALL));
        }
        while (stop.consumeClick()) {
            if (player.getVehicle() instanceof ShipEntity) {
                send.accept(new ShipAuto(ShipAuto.STOP));
            }
        }
        while (settings.consumeClick()) {
            Minecraft.getInstance().gui.setScreen(new SettingsScreen());
        }
        Chase.tick(player);
        if (!Minecraft.getInstance().isPaused()) {
            Effects.tick((ClientLevel) player.level());
        }
    }
}
