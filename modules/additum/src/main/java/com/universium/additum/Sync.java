package com.universium.additum;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.network.ConfigurationTask;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.network.configuration.ICustomConfigurationTask;
import net.neoforged.neoforge.network.event.RegisterConfigurationTasksEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** While a player connects, a server offers its definition files and waits until the client has loaded them. */
final class Sync {
    private static final ConfigurationTask.Type TASK = new ConfigurationTask.Type(AdditumMod.ID + ":sync");

    record Manifest(String json) implements CustomPacketPayload {
        static final Type<Manifest> TYPE = payloadType("manifest");
        static final StreamCodec<FriendlyByteBuf, Manifest> CODEC = StreamCodec.of(
                (buffer, p) -> buffer.writeByteArray(p.json.getBytes(StandardCharsets.UTF_8)),
                buffer -> new Manifest(new String(buffer.readByteArray(1 << 20), StandardCharsets.UTF_8)));

        @Override
        public Type<Manifest> type() {
            return TYPE;
        }
    }

    /** Hashes the client does not have yet, separated by commas. */
    record Request(String hashes) implements CustomPacketPayload {
        static final Type<Request> TYPE = payloadType("request");
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (buffer, p) -> buffer.writeUtf(p.hashes), buffer -> new Request(buffer.readUtf()));

        @Override
        public Type<Request> type() {
            return TYPE;
        }
    }

    record Chunk(String hash, int offset, byte[] data) implements CustomPacketPayload {
        static final Type<Chunk> TYPE = payloadType("chunk");
        static final StreamCodec<FriendlyByteBuf, Chunk> CODEC = StreamCodec.of((buffer, p) -> {
            buffer.writeUtf(p.hash);
            buffer.writeVarInt(p.offset);
            buffer.writeByteArray(p.data);
        }, buffer -> new Chunk(buffer.readUtf(), buffer.readVarInt(), buffer.readByteArray(Mirror.CHUNK)));

        @Override
        public Type<Chunk> type() {
            return TYPE;
        }
    }

    record Done() implements CustomPacketPayload {
        static final Type<Done> TYPE = payloadType("done");
        static final StreamCodec<FriendlyByteBuf, Done> CODEC = StreamCodec.unit(new Done());

        @Override
        public Type<Done> type() {
            return TYPE;
        }
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(String name) {
        return new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(AdditumMod.ID, name));
    }

    private static volatile Mirror.Offer offer;
    /** What each connection has been sent already: a request cannot make the server send a file twice. */
    private static final Map<Connection, Set<String>> SENT = Collections.synchronizedMap(new WeakHashMap<>());

    static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToServer(Abilities.Use.TYPE, Abilities.Use.CODEC, Abilities::requested);
        registrar.playToServer(PetCommand.TYPE, PetCommand.CODEC, PetCommand::received);
        registrar.playToServer(PetClick.TYPE, PetClick.CODEC, PetClick::received);
        registrar.playToClient(PetState.TYPE, PetState.CODEC, PetState::received);
        registrar.configurationToClient(Manifest.TYPE, Manifest.CODEC);
        registrar.configurationToClient(Chunk.TYPE, Chunk.CODEC);
        registrar.configurationToServer(Request.TYPE, Request.CODEC, Sync::send);
        registrar.configurationToServer(Done.TYPE, Done.CODEC, (done, context) -> context.finishCurrentTask(TASK));
    }

    static void registerTask(RegisterConfigurationTasksEvent event) {
        var listener = event.getListener();
        // The local player of a singleplayer world already has these files.
        if (offer == null || !listener.hasChannel(Manifest.TYPE) || listener.getConnection().isMemoryConnection()) return;
        event.register(new ICustomConfigurationTask() {
            @Override
            public void run(Consumer<CustomPacketPayload> sender) {
                sender.accept(new Manifest(offer.manifest()));
            }

            @Override
            public ConfigurationTask.Type type() {
                return TASK;
            }
        });
    }

    /** Definitions do not change while a server runs. A failure stops the server with the reason. */
    static void prepare(ServerAboutToStartEvent event) {
        try {
            offer = Mirror.offer(AdditumMod.configDir());
        } catch (IOException e) {
            throw new UncheckedIOException("Additum cannot offer its definitions to players", e);
        }
    }

    private static void send(Request request, IPayloadContext context) {
        Set<String> sent = SENT.computeIfAbsent(context.connection(), key -> new HashSet<>());
        for (String hash : request.hashes.split(",")) {
            byte[] bytes = offer.files().get(hash);
            if (bytes == null || !sent.add(hash)) continue;
            int offset = 0;
            do {
                int end = Math.min(bytes.length, offset + Mirror.CHUNK);
                context.reply(new Chunk(hash, offset, Arrays.copyOfRange(bytes, offset, end)));
                offset = end;
            } while (offset < bytes.length);
        }
    }
}
