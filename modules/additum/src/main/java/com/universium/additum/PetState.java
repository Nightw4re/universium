package com.universium.additum;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Which companions another player has with them. A client does not know others' inventories, so the server tells
 * those nearby; without this they would only see a pet while its item is held.
 */
record PetState(UUID owner, List<Pet> pets) implements CustomPacketPayload {
    record Pet(String companion, Stay stay) {
    }

    private static final int MOST = 64;
    private static final double SEEN = 128;
    /** What the client was last told; an entry that is not renewed is forgotten. */
    private static final Map<UUID, Map.Entry<Long, PetState>> KNOWN = new ConcurrentHashMap<>();
    private static final long FRESH_NANOS = 3_000_000_000L;
    /** A server cannot make the client remember more owners than this. */
    private static final int MOST_OWNERS = 512;

    static final Type<PetState> TYPE = new Type<>(Identifier.fromNamespaceAndPath(AdditumMod.ID, "pets"));
    static final StreamCodec<FriendlyByteBuf, PetState> CODEC = StreamCodec.of((buffer, state) -> {
        buffer.writeUUID(state.owner);
        buffer.writeVarInt(state.pets.size());
        for (Pet pet : state.pets) {
            buffer.writeUtf(pet.companion, 48);
            buffer.writeBoolean(pet.stay != null);
            if (pet.stay == null) continue;
            buffer.writeUtf(pet.stay.dimension(), 256);
            buffer.writeDouble(pet.stay.x());
            buffer.writeDouble(pet.stay.y());
            buffer.writeDouble(pet.stay.z());
            buffer.writeFloat(pet.stay.yaw());
            buffer.writeVarInt(pet.stay.pose());
        }
    }, buffer -> {
        UUID owner = buffer.readUUID();
        int count = buffer.readVarInt();
        if (count < 0 || count > MOST) throw new IllegalArgumentException("too many companions: " + count);
        List<Pet> pets = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String companion = buffer.readUtf(48);
            Stay stay = buffer.readBoolean() ? new Stay(buffer.readUtf(256), buffer.readDouble(), buffer.readDouble(),
                    buffer.readDouble(), buffer.readFloat(), buffer.readVarInt()) : null;
            pets.add(new Pet(companion, stay));
        }
        return new PetState(owner, pets);
    });

    @Override
    public Type<PetState> type() {
        return TYPE;
    }

    static void received(PetState state, IPayloadContext context) {
        // Only of players this client has around it; the next report covers one that has not arrived yet.
        if (context.player().level().getPlayerByUUID(state.owner) != null) remember(state, System.nanoTime());
    }

    static void remember(PetState state, long now) {
        KNOWN.values().removeIf(known -> now - known.getKey() > FRESH_NANOS);
        if (KNOWN.size() < MOST_OWNERS || KNOWN.containsKey(state.owner)) {
            KNOWN.put(state.owner, Map.entry(now, state));
        }
    }

    static int remembered() {
        return KNOWN.size();
    }

    /** Client side: the companion of another player, or null. */
    static Pet of(UUID owner, String companion) {
        var known = KNOWN.get(owner);
        if (known == null || System.nanoTime() - known.getKey() > FRESH_NANOS) return null;
        for (Pet pet : known.getValue().pets) {
            if (pet.companion.equals(companion)) return pet;
        }
        return null;
    }

    static void forget() {
        KNOWN.clear();
    }

    /** Server side, twice a second. */
    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) return;
        List<ServerPlayer> viewers = player.level().players().stream()
                .filter(v -> v != player && v.distanceToSqr(player) <= SEEN * SEEN && v.connection.hasChannel(TYPE))
                .toList();
        if (viewers.isEmpty()) return;
        List<Pet> pets = new ArrayList<>();
        for (Companion c : Definitions.local().companions) {
            if (pets.size() < MOST && c.needsItem() && !player.isSpectator() && Bonuses.has(player, c)) {
                pets.add(new Pet(c.id, GenericItem.find(player, c).get(AdditumMod.STAY.get())));
            }
        }
        PetState state = new PetState(player.getUUID(), pets);
        for (ServerPlayer viewer : viewers) PacketDistributor.sendToPlayer(viewer, state);
    }
}
