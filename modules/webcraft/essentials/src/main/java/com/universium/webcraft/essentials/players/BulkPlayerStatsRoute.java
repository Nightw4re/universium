package com.universium.webcraft.essentials.players;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.universium.webcraft.api.WebCraftReadRoute;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;

/** Joins an immutable game-thread capture with saved progress on the API worker. */
final class BulkPlayerStatsRoute implements WebCraftReadRoute.PublicRoute {
    static final String PATH = "/api/v1/internal/players/stats";
    private final Executor gameThread;
    private final PlayerPrivacyRoute privacy;
    private final Function<Set<UUID>, Snapshot> capture;
    private CompletableFuture<Response> pending;

    BulkPlayerStatsRoute(Executor gameThread, PlayerPrivacyRoute privacy, Function<Set<UUID>, Snapshot> capture) {
        this.gameThread = gameThread;
        this.privacy = privacy;
        this.capture = capture;
    }

    @Override
    public Response readPublic(String rawQuery) {
        if (rawQuery != null) return Response.error(400, "invalid_query");
        CompletableFuture<Response> request;
        boolean owner;
        synchronized (this) {
            owner = pending == null;
            if (owner) pending = new CompletableFuture<>();
            request = pending;
        }
        if (!owner) return request.join();
        try {
            var response = read();
            request.complete(response);
            return response;
        } catch (RuntimeException | Error failure) {
            request.completeExceptionally(failure);
            throw failure;
        } finally {
            synchronized (this) {
                pending = null;
            }
        }
    }

    private Response read() {
        long privacyRevision = privacy.revision();
        final Set<UUID> hidden;
        try {
            hidden = privacy.hiddenPlayers();
        } catch (IOException exception) {
            return Response.error(503, "privacy_unavailable");
        }
        var task = new FutureTask<>(() -> capture.apply(hidden));
        gameThread.execute(task);
        final Snapshot snapshot;
        try {
            snapshot = task.get(2, TimeUnit.SECONDS);
        } catch (TimeoutException exception) {
            return Response.error(503, "server_busy");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return Response.error(503, "server_busy");
        } catch (ExecutionException exception) {
            throw new IllegalStateException("Could not capture player statistics", exception.getCause());
        } finally {
            task.cancel(false);
        }
        if (snapshot == null) return Response.error(503, "server_busy");

        var rows = new JsonArray();
        for (var player : snapshot.players()) {
            if (hidden.contains(player.uuid())) continue;
            var row = new JsonObject();
            row.addProperty("uuid", player.uuid().toString());
            row.addProperty("name", player.name());
            row.addProperty("operator", player.operator());
            Integer count = player.advancements();
            if (snapshot.saved() != null && count == null) {
                try {
                    count = snapshot.saved().count(player.uuid());
                } catch (IOException exception) {
                    // Keep the other players and quest standings available.
                }
            }
            addCount(row, "completedAdvancements", count);
            addCount(row, "completedQuests", player.quests());
            rows.add(row);
        }
        if (privacy.revision() != privacyRevision) {
            try {
                var newlyHidden = privacy.hiddenPlayers();
                rows.asList().removeIf(row -> newlyHidden.contains(UUID.fromString(row.getAsJsonObject().get("uuid").getAsString())));
            } catch (IOException exception) {
                return Response.error(503, "privacy_unavailable");
            }
        }
        var body = new JsonObject();
        body.addProperty("advancements", snapshot.saved() != null ? "ready" : "disabled");
        body.addProperty("quests", snapshot.questState());
        body.add("players", rows);
        return Response.ok(body);
    }

    private static void addCount(JsonObject row, String field, Integer count) {
        if (count == null) row.add(field, JsonNull.INSTANCE);
        else row.addProperty(field, count);
    }

    @FunctionalInterface
    interface SavedCount {
        int count(UUID uuid) throws IOException;
    }

    record Player(UUID uuid, String name, boolean operator, Integer advancements, Integer quests) {}

    record Snapshot(List<Player> players, SavedCount saved, String questState) {}
}
