package com.universium.webcraft.core;

import com.google.gson.JsonObject;
import com.universium.webcraft.api.WebCraftChanges;
import com.universium.webcraft.api.WebCraftLiveRoute;

final class ServerInfoFixture implements WebCraftLiveRoute.Public {
    static final String PATH = "/api/v1/server-info";
    private final JsonObject metadata = new JsonObject();
    private final WebCraftChanges changes = new WebCraftChanges();
    private volatile Payload published;

    ServerInfoFixture(String name, String address) {
        if (!name.isBlank()) metadata.addProperty("serverName", name.strip());
        if (!address.isBlank()) metadata.addProperty("joinAddress", address);
        publish(new JsonObject(), null, null);
    }

    void modpackVersion(String version) {
        var pack = new JsonObject();
        pack.addProperty("version", version);
        metadata.add("modpack", pack);
        publish(new JsonObject(), null, null);
    }

    void publish(JsonObject fields, String png, String webp) {
        var body = metadata.deepCopy();
        fields.entrySet().forEach(entry -> body.add(entry.getKey(), entry.getValue()));
        if (png != null) body.addProperty("serverIcon", png);
        var preferred = body.deepCopy();
        if (webp != null) preferred.addProperty("serverIcon", webp);
        published = new Payload(body, preferred);
        changes.changed();
    }

    @Override
    public Response readPublic(String rawQuery) {
        var payload = published;
        return switch (rawQuery) {
            case null -> Response.ok(payload.png());
            case "iconFormat=webp" -> Response.ok(payload.webp());
            default -> Response.error(400, "unsupported_query");
        };
    }

    @Override
    public WebCraftChanges changes() {
        return changes;
    }

    private record Payload(JsonObject png, JsonObject webp) {}
}
