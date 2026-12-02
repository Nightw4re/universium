package com.universium.webcraft.api;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** An extension-owned notification channel for local listeners and live WebSocket updates. */
public final class WebCraftNotifications {
    private final CopyOnWriteArrayList<Consumer<JsonObject>> listeners = new CopyOnWriteArrayList<>();
    private final WebCraftChanges changes = new WebCraftChanges();
    private volatile JsonObject latest;

    /** Registers a prompt listener. The callback runs on the thread that publishes the notification. */
    public WebCraftChanges.Registration listen(Consumer<JsonObject> listener) {
        Objects.requireNonNull(listener, "listener");
        Consumer<JsonObject> registration = listener::accept;
        listeners.add(registration);
        return () -> listeners.remove(registration);
    }

    /** Publishes one notification without collecting listener responses. */
    public void publish(JsonObject payload) {
        var event = new JsonObject();
        event.addProperty("eventId", UUID.randomUUID().toString());
        event.add("payload", payload.deepCopy());
        latest = event;
        changes.changed();
        for (var listener : listeners) {
            try {
                listener.accept(event.deepCopy());
            } catch (RuntimeException exception) {
                LogUtils.getLogger().warn("A WebCraft notification listener failed ({})", exception.getClass().getSimpleName());
            }
        }
    }

    /** Returns a route using the existing snapshot and update protocol. Updates can coalesce. */
    public WebCraftLiveRoute.Public outgoing() {
        return new WebCraftLiveRoute.Public() {
            @Override
            public Response readPublic(String rawQuery) {
                if (rawQuery != null) return Response.error(400, "unsupported_query");
                var event = latest;
                return Response.ok(event == null ? JsonNull.INSTANCE : event.deepCopy());
            }

            @Override
            public WebCraftChanges changes() {
                return changes;
            }
        };
    }

    /** Returns an operator-gated event route that accepts JSON objects and acknowledges publication. */
    public WebCraftOperation incoming() {
        return new WebCraftOperation(WebCraftOperation.Kind.EVENT, request -> {
            if (request.rawQuery() != null || request.body() == null) {
                return CompletableFuture.completedFuture(WebCraftReadRoute.Response.error(400, "invalid_event"));
            }
            try {
                var payload = JsonParser.parseString(request.body());
                if (!payload.isJsonObject()) {
                    return CompletableFuture.completedFuture(WebCraftReadRoute.Response.error(400, "invalid_event"));
                }
                publish(payload.getAsJsonObject());
                return CompletableFuture.completedFuture(new WebCraftReadRoute.Response(202, JsonNull.INSTANCE));
            } catch (JsonParseException exception) {
                return CompletableFuture.completedFuture(WebCraftReadRoute.Response.error(400, "invalid_event"));
            }
        });
    }
}
