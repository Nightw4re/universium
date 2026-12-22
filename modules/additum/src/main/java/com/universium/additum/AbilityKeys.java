package com.universium.additum;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** One key per companion ability; both can be changed in the controls settings. */
final class AbilityKeys {
    private static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(AdditumMod.ID, "companion"));
    private static final KeyMapping ENDER_CHEST =
            new KeyMapping("key.additum.ender_chest", InputConstants.KEY_H, CATEGORY);
    private static final KeyMapping CRAFTING =
            new KeyMapping("key.additum.crafting", InputConstants.KEY_J, CATEGORY);
    private static final KeyMapping MODIFIER =
            new KeyMapping("key.additum.modifier", InputConstants.KEY_LALT, CATEGORY);
    /** What the server of which connection was last told. */
    private static Object toldTo;
    private static boolean told;

    static void register(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(ENDER_CHEST);
        event.register(CRAFTING);
        event.register(MODIFIER);
    }

    /** Before the game handles this tick's clicks, so that the server knows of the key when the click arrives. */
    static void modifier(ClientTickEvent.Pre event) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(Modifiers.Alt.TYPE)) return;
        if (connection != toldTo) {
            toldTo = connection;
            told = false;
        }
        if (MODIFIER.isDown() != told) {
            told = MODIFIER.isDown();
            ClientPacketDistributor.sendToServer(new Modifiers.Alt(told));
        }
    }

    static String held(Player player) {
        var minecraft = Minecraft.getInstance();
        boolean sprint = player == minecraft.player && minecraft.player.input.keyPresses.sprint();
        return Keys.of(player.isShiftKeyDown(), sprint, player == minecraft.player && MODIFIER.isDown());
    }

    static void tick(ClientTickEvent.Post event) {
        while (ENDER_CHEST.consumeClick()) send(Abilities.ENDER_CHEST);
        while (CRAFTING.consumeClick()) send(Abilities.CRAFTING);
    }

    private static void send(String ability) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null && connection.hasChannel(Abilities.Use.TYPE)) {
            ClientPacketDistributor.sendToServer(new Abilities.Use(ability));
        }
    }
}
