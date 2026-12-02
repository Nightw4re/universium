package com.universium.webcraft.core;

import com.universium.webcraft.api.WebCraftOperation;
import com.universium.webcraft.api.WebCraftNotifications;
import com.universium.webcraft.api.WebCraftReadRoute;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebCraftOperationTest {
    private static final String PATH = "/api/v1/modules/fixture/operations/record";
    private static final String TOKEN = "A".repeat(43);

    @Test
    void appliesAuthorizationAndCorrelatesConcurrentReplies() throws Exception {
        var inputs = new ArrayList<WebCraftOperation.Request>();
        var responses = new ArrayList<CompletableFuture<WebCraftReadRoute.Response>>();
        var route = new WebCraftOperation(WebCraftOperation.Kind.ACTION, input -> {
            inputs.add(input);
            var response = new CompletableFuture<WebCraftReadRoute.Response>();
            responses.add(response);
            return response;
        });
        var enabled = routes(route, Set.of(PATH), 1000, 2);
        assertEquals(404, routes(route, Set.of(), 1000, 2).dispatchAsync(request(TOKEN), false)
                .toCompletableFuture().join().response().status());
        assertEquals(401, enabled.dispatchAsync(request("B".repeat(43)), false)
                .toCompletableFuture().join().response().status());
        var first = enabled.dispatchAsync(request(TOKEN), false).toCompletableFuture();
        var second = enabled.dispatchAsync(request(TOKEN), false).toCompletableFuture();
        assertFalse(first.isDone());
        assertFalse(second.isDone());
        assertNotEquals(inputs.get(0).id(), inputs.get(1).id());
        assertEquals("{}", inputs.getFirst().body());
        assertEquals(429, enabled.dispatchAsync(request(TOKEN), false).toCompletableFuture().join().response().status());
        responses.getLast().complete(WebCraftReadRoute.Response.error(409, "second"));
        assertEquals(409, second.get(1, TimeUnit.SECONDS).response().status());
        assertFalse(first.isDone());
        responses.getFirst().complete(WebCraftReadRoute.Response.error(404, "first"));
        assertEquals(inputs.getFirst().id().toString(), first.get(1, TimeUnit.SECONDS).headers().get("X-WebCraft-Request-Id"));
        assertEquals(404, first.join().response().status());
    }

    @Test
    void timesOutOnceAndAllowsAnotherOperation() throws Exception {
        var pending = new CompletableFuture<WebCraftReadRoute.Response>();
        var route = new WebCraftOperation(WebCraftOperation.Kind.EVENT, input -> pending);
        var enabled = routes(route, Set.of(PATH), 100, 1);
        var first = enabled.dispatchAsync(request(TOKEN), false).toCompletableFuture();
        assertEquals(504, first.get(2, TimeUnit.SECONDS).response().status());
        assertTrue(pending.complete(WebCraftReadRoute.Response.error(404, "late")));
        assertEquals(504, first.join().response().status());
        assertEquals(404, enabled.dispatchAsync(request(TOKEN), false).toCompletableFuture().join().response().status());
    }

    @Test
    void fansOutNotificationsAndPublishesAnIndependentSnapshot() throws Exception {
        var channel = new WebCraftNotifications();
        var payloads = new ArrayList<String>();
        try (var first = channel.listen(event -> event.getAsJsonObject("payload").addProperty("modified", true));
             var second = channel.listen(event -> payloads.add(event.getAsJsonObject("payload").toString()))) {
            var enabled = routes(channel.incoming(), Set.of(PATH), 1000, 1);
            assertEquals(202, enabled.dispatchAsync(request(TOKEN), false).toCompletableFuture().join().response().status());
            assertEquals(List.of("{}"), payloads);
            var snapshot = channel.outgoing().readPublic(null).body().getAsJsonObject();
            assertEquals("{}", snapshot.getAsJsonObject("payload").toString());
            UUID.fromString(snapshot.get("eventId").getAsString());
        }
    }

    private static WebCraftRoutes routes(WebCraftOperation route, Set<String> allowed, int timeout, int limit) {
        var modules = Map.<ResourceLocation, Map<String, WebCraftReadRoute>>of(
                ResourceLocation.parse("fixture:operations"), Map.of("record", route));
        return new WebCraftRoutes(null, modules, null, List.of(),
                new WebCraftHttpServer.BearerToken(TOKEN, "TEST"), new ApiTransport.Policy(ApiTransport.BOTH, Map.of()),
                allowed, timeout, limit);
    }

    private static WebCraftRoutes.Request request(String token) {
        return new WebCraftRoutes.Request(URI.create(PATH), "POST", InetAddress.getLoopbackAddress(),
                List.of("Bearer " + token), WebCraftRoutes.Scope.HTTP, "{}");
    }
}
