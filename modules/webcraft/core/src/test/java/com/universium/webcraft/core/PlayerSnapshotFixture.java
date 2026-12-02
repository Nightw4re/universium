package com.universium.webcraft.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.universium.webcraft.api.WebCraftChanges;
import com.universium.webcraft.api.WebCraftLiveRoute;

final class PlayerSnapshotFixture implements WebCraftLiveRoute.Public {
    private final WebCraftChanges changes = new WebCraftChanges();
    private volatile JsonArray players = new JsonArray();

    void publish(JsonArray snapshot) {
        players = snapshot.deepCopy();
        changes.changed();
    }

    @Override
    public Response readPublic(String rawQuery) {
        if (rawQuery != null) return Response.error(400, "unsupported_query");
        var result = new JsonObject();
        result.add("players", players);
        return Response.ok(result);
    }

    @Override
    public WebCraftChanges changes() {
        return changes;
    }
}
