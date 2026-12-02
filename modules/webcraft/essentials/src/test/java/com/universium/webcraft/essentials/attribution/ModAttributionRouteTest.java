package com.universium.webcraft.essentials.attribution;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

final class ModAttributionRouteTest {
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
