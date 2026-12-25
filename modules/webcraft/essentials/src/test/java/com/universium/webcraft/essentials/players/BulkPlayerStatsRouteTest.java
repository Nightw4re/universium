package com.universium.webcraft.essentials.players;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

final class BulkPlayerStatsRouteTest {
    @TempDir Path directory;

    @Test
    void filtersPrivatePlayersAndReadsOnlyMissingLiveProgressFromDisk() throws IOException {
        var online = new UUID(0, 1);
        var offline = new UUID(0, 2);
        var corrupt = new UUID(0, 3);
        var privatePlayer = new UUID(0, 4);
        var invalidPrivacy = new UUID(0, 5);
        var privacy = new PlayerPrivacyRoute(directory);
        assertEquals(200, privacy.update("player=" + privatePlayer, "{\"hidden\":[\"inventory\"]}").status());
        Files.writeString(directory.resolve(invalidPrivacy + ".json"), "{}");
        var savedReads = new ArrayList<UUID>();
        var route = new BulkPlayerStatsRoute(Runnable::run, privacy, hidden -> {
            assertEquals(Set.of(privatePlayer, invalidPrivacy), hidden);
            return new BulkPlayerStatsRoute.Snapshot(List.of(
                    new BulkPlayerStatsRoute.Player(online, "Online", true, 12, 4),
                    new BulkPlayerStatsRoute.Player(offline, "Offline", false, null, 4),
                    new BulkPlayerStatsRoute.Player(corrupt, null, false, null, null)), uuid -> {
                savedReads.add(uuid);
                if (uuid.equals(corrupt)) throw new IOException("invalid save");
                return 0;
            }, "ready");
        });
        var response = route.readPublic(null);
        assertEquals(200, response.status());
        var body = response.body().getAsJsonObject();
        assertEquals("ready", body.get("advancements").getAsString());
        var players = body.getAsJsonArray("players");
        assertEquals(3, players.size());
        assertTrue(players.get(0).getAsJsonObject().get("operator").getAsBoolean());
        assertEquals(12, players.get(0).getAsJsonObject().get("completedAdvancements").getAsInt());
        assertFalse(players.get(1).getAsJsonObject().get("operator").getAsBoolean());
        assertEquals(0, players.get(1).getAsJsonObject().get("completedAdvancements").getAsInt());
        assertTrue(players.get(2).getAsJsonObject().get("completedAdvancements").isJsonNull());
        assertTrue(players.get(2).getAsJsonObject().get("name").isJsonNull());
        assertEquals(List.of(offline, corrupt), savedReads);
    }

    @Test
    void respectsPrivacyChangesDuringAnOfflineSaveRead() {
        var player = new UUID(0, 1);
        var privacy = new PlayerPrivacyRoute(directory);
        var route = new BulkPlayerStatsRoute(Runnable::run, privacy, hidden -> new BulkPlayerStatsRoute.Snapshot(List.of(
                new BulkPlayerStatsRoute.Player(player, "Offline", false, null, null)), uuid -> {
            assertEquals(200, privacy.update("player=" + player, "{\"hidden\":[\"operator\"]}").status());
            return 25;
        }, "disabled"));
        var body = route.readPublic(null).body().getAsJsonObject();
        assertTrue(body.getAsJsonArray("players").isEmpty());
    }

    @Test
    void representsDisabledModulesAndRejectsQueriesBeforeSchedulingWork() {
        var privacy = new PlayerPrivacyRoute(directory.resolve("missing"));
        var invalid = new BulkPlayerStatsRoute(task -> fail("scheduled invalid query"), privacy, hidden -> null);
        assertEquals(400, invalid.readPublic("player=Example").status());
        var valid = new BulkPlayerStatsRoute(Runnable::run, privacy, hidden -> {
            assertTrue(hidden.isEmpty());
            return new BulkPlayerStatsRoute.Snapshot(List.of(
                    new BulkPlayerStatsRoute.Player(new UUID(0, 1), "Example", false, null, null)), null, "unavailable");
        });
        var body = valid.readPublic(null).body().getAsJsonObject();
        assertEquals("disabled", body.get("advancements").getAsString());
        assertEquals("unavailable", body.get("quests").getAsString());
        assertTrue(body.getAsJsonArray("players").get(0).getAsJsonObject().get("completedQuests").isJsonNull());
    }
}
