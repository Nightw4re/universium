package com.universium.additum;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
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

    static void register(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(ENDER_CHEST);
        event.register(CRAFTING);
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
