package com.universium.additum;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import com.mojang.logging.LogUtils;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ConfigurationTask;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.configuration.ICustomConfigurationTask;
import net.neoforged.neoforge.network.event.RegisterConfigurationTasksEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.slf4j.Logger;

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

    /** The hash of one file the client does not have yet. */
    record Request(String hash) implements CustomPacketPayload {
        static final Type<Request> TYPE = payloadType("request");
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (buffer, p) -> buffer.writeUtf(p.hash, 64), buffer -> new Request(buffer.readUtf(64)));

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

    private static final Logger LOG = LogUtils.getLogger();
    private static volatile Mirror.Offer offer;
    private static volatile Throttle throttle;
    private static ScheduledExecutorService pump;
    /** What each connection has been sent already: a request cannot make the server send a file twice. */
    private static final Map<Connection, Set<String>> SENT = Collections.synchronizedMap(new WeakHashMap<>());

    static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToServer(Abilities.Use.TYPE, Abilities.Use.CODEC, Abilities::requested);
        registrar.playToServer(PetCommand.TYPE, PetCommand.CODEC, PetCommand::received);
        registrar.playToServer(PetClick.TYPE, PetClick.CODEC, PetClick::received);
        registrar.playToServer(Modifiers.Alt.TYPE, Modifiers.Alt.CODEC, Modifiers::received);
        registrar.playToClient(PetState.TYPE, PetState.CODEC, PetState::received);
        registrar.configurationToClient(Manifest.TYPE, Manifest.CODEC);
        registrar.configurationToClient(Chunk.TYPE, Chunk.CODEC);
        registrar.configurationToServer(Request.TYPE, Request.CODEC, Sync::send);
        registrar.configurationToServer(Done.TYPE, Done.CODEC, Sync::done);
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
            Throttle.Settings settings = Throttle.Settings.load(AdditumMod.configDir());
            stop();
            throttle = new Throttle(settings);
            start(event.getServer());
        } catch (IOException e) {
            throw new UncheckedIOException("Additum cannot offer its definitions to players", e);
        }
    }

    /**
     * Chunks go out from a thread of their own: the game may not tick at all while the only players are still
     * connecting.
     */
    private static void start(MinecraftServer server) {
        Throttle sender = throttle;
        pump = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "Additum download");
            thread.setDaemon(true);
            return thread;
        });
        long[] last = {System.nanoTime()};
        pump.scheduleWithFixedDelay(() -> {
            long now = System.nanoTime();
            long millis = (now - last[0]) / 1_000_000;
            last[0] = now;
            try {
                sender.pump(millis, server.getAverageTickTimeNanos() / 1e6);
            } catch (Throwable e) {
                // An exception would end the schedule and leave everyone waiting.
                LOG.error("Additum: sending files failed", e);
            }
        }, 50, 50, TimeUnit.MILLISECONDS);
    }

    static void stopped(ServerStoppedEvent event) {
        stop();
    }

    private static void stop() {
        if (pump != null) pump.shutdownNow();
        pump = null;
    }

    private static void send(Request request, IPayloadContext context) {
        Set<String> sent = SENT.computeIfAbsent(context.connection(), key -> new HashSet<>());
        byte[] bytes = offer.files().get(request.hash);
        Throttle.Sink sink = new Throttle.Sink() {
            @Override
            public void send(String hash, int offset, byte[] data) {
                context.reply(new Chunk(hash, offset, data));
            }

            @Override
            public boolean open() {
                return context.connection().isConnected();
            }

            @Override
            public boolean ready() {
                return context.connection().channel.isWritable();
            }

            @Override
            public void failed(Throwable error) {
                LOG.error("Additum: sending a file to a player failed", error);
                context.disconnect(Component.literal("Additum: model data could not be sent"));
            }
        };
        if (bytes == null || !sent.add(request.hash)
                || !throttle.offer(context.connection(), request.hash, bytes, sink)) {
            context.disconnect(Component.literal("Additum: unexpected request for model data"));
        }
    }

    /** The player enters the world only after this, and it does not count while a file is still being sent. */
    private static void done(Done done, IPayloadContext context) {
        if (throttle.pending(context.connection())) {
            context.disconnect(Component.literal("Additum: model data was not finished"));
        } else {
            context.finishCurrentTask(TASK);
        }
    }
}
