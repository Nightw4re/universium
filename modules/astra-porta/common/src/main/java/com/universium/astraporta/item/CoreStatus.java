package com.universium.astraporta.item;

import com.universium.astraporta.AstraPorta;
import java.util.function.Consumer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jspecify.annotations.Nullable;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.GateRef;
import com.universium.astraporta.gate.GateRegistry;
import com.universium.astraporta.ui.CoreQueryPayload;
import com.universium.astraporta.ui.CoreStatusPayload;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;

/**
 * Whether a Core item is still valid. Only the server knows; a client asks while it shows a tooltip and writes nothing
 * into the item.
 */
public final class CoreStatus {
    private record Key(UUID gate, UUID core) {
    }

    private record Answer(boolean valid, long asked) {
    }

    private static final long AGAIN_MILLIS = 5_000;
    private static final Map<Key, Answer> ANSWERS = new ConcurrentHashMap<>();
    /** Set by the client of a loader; this class must load where there is no client at all. */
    public static volatile @Nullable Consumer<CustomPacketPayload> toServer;

    private CoreStatus() {
    }

    /** On a client: the last answer, asking again when it is old. Valid until the server says otherwise. */
    static boolean invalid(GateRef ref) {
        Key key = new Key(ref.id(), ref.core());
        Answer answer = ANSWERS.get(key);
        long now = System.currentTimeMillis();
        Consumer<CustomPacketPayload> send = toServer;
        if (send != null && (answer == null || now - answer.asked() > AGAIN_MILLIS)) {
            answer = new Answer(answer == null || answer.valid(), now);
            ANSWERS.put(key, answer);
            send.accept(new CoreQueryPayload(ref.id(), ref.core()));
        }
        return answer != null && !answer.valid();
    }

    /** On a client: the server answered. */
    public static void answer(CoreStatusPayload payload) {
        ANSWERS.put(new Key(payload.gate(), payload.core()),
                new Answer(payload.valid(), System.currentTimeMillis()));
    }

    /** On the server. */
    public static CoreStatusPayload status(GateRegistry registry, CoreQueryPayload query) {
        GateRecord record = registry.byId(query.gate());
        return new CoreStatusPayload(query.gate(), query.core(),
                record == null || record.core().equals(query.core()));
    }

    public static void query(ServerPlayer player, CoreQueryPayload query) {
        AstraPorta.platform().send(player, status(GateRegistry.get(player.level().getServer()), query));
    }
}
