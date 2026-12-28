package com.universium.additum;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.slf4j.Logger;

/**
 * Draws a server's definitions for as long as the connection lasts. The server is not trusted: its files are
 * checked, its recipes are ignored and nothing of it is used by a local world.
 */
final class SyncClient {
    private static final Logger LOG = LogUtils.getLogger();
    /** The configuration phase that offered definitions; each takes one offer. */
    private static PacketListener phase;
    /** The connection the drawn definitions belong to. */
    private static Connection server;
    /** True once the drawn definitions have finished loading. */
    private static boolean ready;
    private static Mirror.Download download;
    /** The manifest whose definitions are being drawn; null while the local ones are. */
    private static String drawn;
    private static String incoming;

    static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(Sync.Manifest.TYPE, SyncClient::manifest);
        event.register(Sync.Chunk.TYPE, SyncClient::chunk);
    }

    private static void manifest(Sync.Manifest payload, IPayloadContext context) {
        if (context.listener() == phase) {
            fail(context, new IOException("the server offered its definitions twice"));
            return;
        }
        phase = context.listener();
        server = context.connection();
        download = null;
        try {
            if (ready && payload.json().equals(drawn)) {
                context.reply(new Sync.Done());
                return;
            }
            incoming = payload.json();
            download = new Mirror.Download(Mirror.parse(incoming), folder().resolve("cache"));
            var missing = download.missing();
            if (missing.isEmpty()) {
                apply(context);
            } else {
                // One file at a time: the server never has more than one queued for a player.
                context.reply(new Sync.Request(missing.get(0)));
            }
        } catch (Throwable e) {
            fail(context, e);
        }
    }

    private static void chunk(Sync.Chunk payload, IPayloadContext context) {
        if (download == null || context.listener() != phase) return;
        try {
            if (download.receive(payload.hash(), payload.offset(), payload.data())) {
                apply(context);
            } else if (!download.missing().contains(payload.hash())) {
                context.reply(new Sync.Request(download.missing().get(0)));
            }
        } catch (Throwable e) {
            fail(context, e);
        }
    }

    private static void apply(IPayloadContext context) throws IOException {
        Path view = folder().resolve("view");
        download.assemble(view);
        download = null;
        // Everything is checked and generated before anything that is in use changes. The two folders take turns,
        // so the one being drawn is never rewritten.
        Path first = folder().resolve("generated_a");
        Path target = Definitions.client().generated.equals(first) ? folder().resolve("generated_b") : first;
        Definitions definitions = Definitions.load(view, target, false);
        drawn = incoming;
        ready = false;
        PacketListener asking = phase;
        AdditumClient.draw(definitions).whenComplete((done, error) -> {
            // The player may have left in the meantime.
            if (asking != phase) return;
            if (error == null) {
                ready = true;
                context.reply(new Sync.Done());
            } else {
                fail(context, error);
            }
        });
    }

    private static void fail(IPayloadContext context, Throwable error) {
        download = null;
        LOG.error("Additum: refused the server's definitions", error);
        restoreLocal();
        context.disconnect(Component.literal("Additum: the server's model data was refused, see the log"));
    }

    static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) {
        phase = null;
        server = null;
        download = null;
        restoreLocal();
    }

    /** Also covers a connection that broke off before the player was in the world. */
    static void loggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        if (Minecraft.getInstance().hasSingleplayerServer() || event.getConnection() != server) restoreLocal();
    }

    private static void restoreLocal() {
        if (drawn == null) return;
        drawn = null;
        ready = false;
        AdditumClient.draw(Definitions.local());
    }

    private static Path folder() {
        return AdditumMod.configDir().resolve("server");
    }
}
