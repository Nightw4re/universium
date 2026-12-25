package com.universium.astraporta.fabric.client;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.client.ClientGates;
import com.universium.astraporta.portals.Views;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.Entity;
import com.universium.astraporta.ui.GateViewPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class AstraPortaFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientGates.toServer = ClientPlayNetworking::send;
        com.universium.astraporta.item.CoreStatus.toServer = ClientGates.toServer;
        ClientPlayNetworking.registerGlobalReceiver(com.universium.astraporta.ui.CoreStatusPayload.TYPE,
                (payload, context) -> com.universium.astraporta.item.CoreStatus.answer(payload));
        ClientPlayNetworking.registerGlobalReceiver(GateViewPayload.TYPE,
                (payload, context) -> ClientGates.show(payload));
        ClientGates.portalView = portalView();
        // A player who turned views off keeps seeing the water.
        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
            if (!ClientGates.portalView && minecraft.level != null) {
                List<Entity> views = new ArrayList<>();
                minecraft.level.entitiesForRendering().forEach(entity -> {
                    if (Views.ours(entity)) {
                        views.add(entity);
                    }
                });
                views.forEach(view -> minecraft.level.removeEntity(view.getId(), Entity.RemovalReason.DISCARDED));
            }
        });
        Renderers.register();
        ScreenRegistration.register();
    }

    /** {@code config/astraporta-client.properties}: {@code portalView=false} turns the views off for this player. */
    private static boolean portalView() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("astraporta-client.properties");
        Properties properties = new Properties();
        try {
            if (Files.notExists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, "# Set to false to see water instead of the view through gates.\n#portalView=true\n");
            }
            try (Reader reader = Files.newBufferedReader(file)) {
                properties.load(reader);
            }
        } catch (IOException e) {
            AstraPorta.LOGGER.warn("Views through gates stay on, {} cannot be used", file, e);
        }
        return !"false".equals(properties.getProperty("portalView", "true").trim());
    }
}
