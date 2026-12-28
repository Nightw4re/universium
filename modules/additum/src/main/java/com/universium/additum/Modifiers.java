package com.universium.additum;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Which keys a player holds. The server hears of sneak and sprint from the game; the mod's own key, "alt" unless
 * rebound, the client reports when it changes.
 */
final class Modifiers {
    record Alt(boolean down) implements CustomPacketPayload {
        static final Type<Alt> TYPE = new Type<>(Identifier.fromNamespaceAndPath(AdditumMod.ID, "modifier"));
        static final StreamCodec<FriendlyByteBuf, Alt> CODEC = StreamCodec.of(
                (buffer, p) -> buffer.writeBoolean(p.down), buffer -> new Alt(buffer.readBoolean()));

        @Override
        public Type<Alt> type() {
            return TYPE;
        }
    }

    /** Set by the client for its own player. */
    static Function<Player, String> client = player -> Keys.PLAIN;
    private static final Set<UUID> ALT = ConcurrentHashMap.newKeySet();

    static void received(Alt payload, IPayloadContext context) {
        if (payload.down) ALT.add(context.player().getUUID());
        else ALT.remove(context.player().getUUID());
    }

    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        ALT.remove(event.getEntity().getUUID());
    }

    static String held(Player player) {
        if (player instanceof ServerPlayer server) {
            return Keys.of(server.isShiftKeyDown(), server.getLastClientInput().sprint(), ALT.contains(server.getUUID()));
        }
        return client.apply(player);
    }
}
