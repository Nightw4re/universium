package com.universium.astraporta;

import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.world.ExplorationData;
import com.universium.astraporta.core.geometry.GateShape;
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
    default Costs.Point dimensionPoint(MinecraftServer server, String dimension) {
        return ExplorationData.point(dimension);
    }

    /** False when something forbids this entity to use gates. */
    default boolean mayTravel(Entity entity) {
        return !entity.entityTags().contains("astraporta.no_travel");
    }

    void send(ServerPlayer player, CustomPacketPayload payload);

    /** Whether a mod that draws views through gates is installed; without one the vision module is not offered. */
    default boolean viewsAvailable() {
        return false;
    }

    /** Shows the destination in the origin's opening; false where that cannot be done. */
    default boolean openView(MinecraftServer server, GateRecord from, GateShape fromShape, GateRecord to,
                             GateShape toShape) {
        return false;
    }

    /** Takes a view away again. */
    default void closeView(MinecraftServer server, GateRecord from, GateShape fromShape) {
    }
}
