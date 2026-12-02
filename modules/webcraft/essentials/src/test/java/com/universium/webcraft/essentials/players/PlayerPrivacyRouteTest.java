package com.universium.webcraft.essentials.players;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class PlayerPrivacyRouteTest {
    @Test
    void validatesAndPersistsPrivacyPreferences(@TempDir Path world) {
        var route = new PlayerPrivacyRoute(world);
        String query = "player=12345678-1234-1234-1234-123456789abc";
        String valid = "{\"hidden\":[\"inventory\",\"playTime\"]}";
        assertEquals(400, route.update(query, "{\"hidden\":[\"unknown\"]}").status());
        assertEquals(200, route.update(query, valid).status());
        assertEquals(JsonParser.parseString(valid), new PlayerPrivacyRoute(world).readPublic(query).body());
        assertEquals(200, route.update(query, "{\"hidden\":[]}").status());
        assertEquals(JsonParser.parseString("{\"hidden\":[]}"), new PlayerPrivacyRoute(world).readPublic(query).body());
    }
}
