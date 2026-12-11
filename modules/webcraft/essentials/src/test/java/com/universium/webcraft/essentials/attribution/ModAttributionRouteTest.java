package com.universium.webcraft.essentials.attribution;

import com.google.gson.JsonParser;
import com.universium.webcraft.distribution.ModDistributionIndex;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ModAttributionRouteTest {
    @Test
    void addsOnlyVerifiedDistributionFieldsAndKeepsExistingNulls() {
        var matched = new ModAttributionInventory.Mod("first", "First", "1", "mod", "mod:first", null, null,
                "unknown", new ModDistributionIndex.Identity("curseforge", "42", "84"));
        var unknown = new ModAttributionInventory.Mod("second", "Second", "1", "mod", "mod:second", null, null,
                "unknown", null);
        var snapshot = new ModAttributionInventory.Snapshot(1, "2024-01-02T03:04:05Z",
                List.of(matched, unknown), List.of(), new ModpackAttribution.Attribution(List.of(), List.of()));
        var mods = ModAttributionRoute.document(snapshot).getAsJsonArray("mods");
        var first = mods.get(0).getAsJsonObject();
        var second = mods.get(1).getAsJsonObject();
        assertEquals("curseforge", first.get("provider").getAsString());
        assertEquals("42", first.get("projectId").getAsString());
        assertEquals("84", first.get("fileId").getAsString());
        assertFalse(second.has("provider"));
        assertFalse(second.has("projectId"));
        assertFalse(second.has("fileId"));
        assertFalse(first.has("distribution"));
        assertTrue(second.get("metadata").isJsonNull());
    }

    @Test
    void serializesOnceAndReportsLoadingUntilCaptureCompletes() {
        var tasks = new ArrayList<Runnable>();
        var calls = new AtomicInteger();
        var route = new ModAttributionRoute(() -> {
            calls.incrementAndGet();
            return new ModAttributionInventory.Snapshot(1, "2024-01-02T03:04:05Z", List.of(), List.of(),
                    new ModpackAttribution.Attribution(List.of(), List.of()));
        }, tasks::add);
        assertEquals(503, route.readPublic(null).status());
        assertEquals(400, route.readPublic("modId=one").status());
        assertEquals(0, calls.get());
        assertEquals(1, tasks.size());
        tasks.getFirst().run();
        var response = route.readPublic(null);
        assertEquals(200, response.status());
        assertEquals("application/json; charset=utf-8", response.imageContentType());
        var document = JsonParser.parseString(new String(response.image(), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(1, document.get("schemaVersion").getAsInt());
        assertEquals("2024-01-02T03:04:05Z", document.get("generatedAt").getAsString());
        assertSame(response, route.readPublic(null));
        assertEquals(1, calls.get());
    }
}
