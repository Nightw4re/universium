package com.universium.webcraft.core;

import com.google.gson.JsonNull;
import com.universium.webcraft.api.WebCraftWritableFeed;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class PlayerPrivacyRouteTest {
    private static final String TOKEN = "i".repeat(43);
    private static final String PATH = "/api/v1/internal/players/privacy?player=12345678-1234-1234-1234-123456789abc";

    @Test
    void protectsWritableFeedsWithLoopbackAuthenticationAndAnExplicitAllowlist() throws Exception {
        var local = InetAddress.getByName("127.0.0.1");
        var external = InetAddress.getByName("192.0.2.2");
        var routes = routes(Set.of("/api/v1/internal/players/privacy"));
        var valid = "{\"hidden\":[\"inventory\",\"playTime\"]}";
        assertEquals(403, request(routes, external, TOKEN, "PUT", valid).status());
        assertEquals(401, request(routes, local, "j".repeat(43), "PUT", valid).status());
        assertEquals(405, request(routes(Set.of()), local, TOKEN, "PUT", valid).status());
        assertEquals(200, request(routes, local, TOKEN, "PUT", valid).status());
        assertEquals(200, request(routes(Set.of()), local, TOKEN, "GET", null).status());
    }

    private static WebCraftRoutes routes(Set<String> allowedWrites) {
        var fixture = new WebCraftWritableFeed() {
            public Response readPublic(String query) {
                return Response.ok(JsonNull.INSTANCE);
            }

            public Response update(String query, String body) {
                return Response.ok(JsonNull.INSTANCE);
            }
        };
        return new WebCraftRoutes(null, Map.of(), null,
                List.of(new WebCraftHttpServer.Feed("/api/v1/players/privacy", FeedExposure.INTERNAL,
                        fixture, true, ApiTransport.HTTP)),
                new WebCraftHttpServer.BearerToken(TOKEN, "test token"),
                new ApiTransport.Policy(ApiTransport.BOTH, Map.of()), allowedWrites, 1000, 4);
    }

    private static com.universium.webcraft.api.WebCraftReadRoute.Response request(WebCraftRoutes routes, InetAddress peer,
            String token, String method, String body) {
        return routes.dispatch(new WebCraftRoutes.Request(WebCraftRoutes.target(PATH), method, peer,
                List.of("Bearer " + token), WebCraftRoutes.Scope.HTTP, body), false).response();
    }
}
