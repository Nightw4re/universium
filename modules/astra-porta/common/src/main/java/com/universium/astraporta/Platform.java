package com.universium.astraporta;

import com.universium.astraporta.core.energy.Costs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** What the shared code needs from a mod loader; each loader passes its own. */
public interface Platform {
    String loaderName();

    Settings settings();

    /** A person, not a fake player of some machine. */
    boolean isRealPlayer(ServerPlayer player);

    /** Where a dimension lies in the virtual universe, as the data of the server says. */
    Costs.Point dimensionPoint(MinecraftServer server, String dimension);

    /** False when something forbids this entity to use gates. */
    boolean mayTravel(Entity entity);

    void send(ServerPlayer player, CustomPacketPayload payload);
}
