package com.universium.webcraft.essentials.accounts;

import com.google.gson.JsonObject;
import com.universium.webcraft.api.WebCraftWritableFeed;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.universium.webcraft.api.WebCraftReadRoute.Response;

import java.io.IOException;
import java.io.StringReader;
import java.util.UUID;
import java.util.regex.Pattern;

record AccountLinkRoute(AccountLinks links) implements WebCraftWritableFeed {
    static final String PATH = "/api/v1/internal/account-links/redeem";
    private static final Pattern CODE = Pattern.compile("[A-Za-z0-9_-]{16}");

    @Override
    public Method writeMethod() {
        return Method.POST;
    }

    @Override
    public boolean readable() {
        return false;
    }

    @Override
    public int retryAfterSeconds() {
        return 60;
    }

    @Override
    public Response readPublic(String rawQuery) {
        return Response.error(405, "method_not_allowed");
    }

    @Override
    public Response update(String rawQuery, String body) {
        if (rawQuery != null) return Response.error(400, "unsupported_query");
        Attempt attempt = parse(body);
        if (attempt == null) return Response.error(400, "invalid_redemption");

        var redemption = links.redeem(attempt.code, attempt.id);
        return switch (redemption.outcome()) {
            case REDEEMED -> {
                var response = new JsonObject();
                response.addProperty("uuid", redemption.player().uuid().toString());
                response.addProperty("name", redemption.player().name());
                yield Response.ok(response);
            }
            case INVALID_CODE -> Response.error(404, "invalid_code");
            case ATTEMPT_CONFLICT -> Response.error(409, "attempt_conflict");
            case RATE_LIMITED -> Response.error(429, "rate_limited");
        };
    }

    private record Attempt(String code, UUID id) {}

    private static Attempt parse(String body) {
        if (body == null) return null;
        try (var reader = new JsonReader(new StringReader(body))) {
            reader.beginObject();
            String code = null;
            String attemptId = null;
            while (reader.hasNext()) {
                String field = reader.nextName();
                if (reader.peek() != JsonToken.STRING) return null;
                if (field.equals("code") && code == null) {
                    code = reader.nextString();
                } else if (field.equals("attemptId") && attemptId == null) {
                    attemptId = reader.nextString();
                } else {
                    return null;
                }
            }
            reader.endObject();
            if (reader.peek() != JsonToken.END_DOCUMENT || code == null || !CODE.matcher(code).matches()
                    || attemptId == null || attemptId.length() != 36) return null;
            UUID id = UUID.fromString(attemptId);
            return id.toString().equals(attemptId) ? new Attempt(code, id) : null;
        } catch (IOException | IllegalStateException | IllegalArgumentException exception) {
            return null;
        }
    }
}
