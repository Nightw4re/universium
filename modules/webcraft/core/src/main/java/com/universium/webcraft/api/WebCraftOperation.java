package com.universium.webcraft.api;

import net.minecraft.server.MinecraftServer;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

/** An asynchronous operation registered through {@link RegisterWebCraftModulesEvent}. */
public record WebCraftOperation(Kind kind, Handler handler) implements WebCraftReadRoute {
    public WebCraftOperation {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(handler, "handler");
    }

    /** Query uses GET. Action and event use POST and require explicit operator permission. */
    public enum Kind { QUERY, ACTION, EVENT }

    /** Context for one operation, with a server-generated correlation ID. */
    public record Request(UUID id, MinecraftServer server, String rawQuery, String body) {}

    /** Schedules an operation on an API worker. Schedule live game access using the supplied server. */
    @FunctionalInterface
    public interface Handler {
        CompletionStage<Response> handle(Request request);
    }

    @Override
    public Response read(MinecraftServer server, UUID viewer) {
        return Response.error(405, "operation_dispatch_required");
    }
}
