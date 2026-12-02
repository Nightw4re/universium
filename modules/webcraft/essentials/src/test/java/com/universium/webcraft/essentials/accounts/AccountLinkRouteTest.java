package com.universium.webcraft.essentials.accounts;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class AccountLinkRouteTest {
    @Test
    void validatesAndRedeemsCodesWithAttemptIdempotency() {
        var links = new AccountLinks();
        var route = new AccountLinkRoute(links);
        var player = UUID.randomUUID();
        var attempt = UUID.randomUUID();
        String code = links.issue(player, "In-game Name");
        String request = body(code, attempt);
        assertEquals(400, route.update("unexpected=1", request).status());
        assertEquals(400, route.update(null, request.replace("\"code\":", "\"code\":\"duplicate\",\"code\":")).status());
        var redeemed = route.update(null, request);
        assertEquals(200, redeemed.status());
        assertEquals(player.toString(), redeemed.body().getAsJsonObject().get("uuid").getAsString());
        assertEquals("In-game Name", redeemed.body().getAsJsonObject().get("name").getAsString());
        assertEquals(redeemed.body(), route.update(null, request).body());
        assertEquals(404, route.update(null, body(code, UUID.randomUUID())).status());
    }

    private static String body(String code, UUID attempt) {
        var body = new JsonObject();
        body.addProperty("code", code);
        body.addProperty("attemptId", attempt.toString());
        return body.toString();
    }
}
