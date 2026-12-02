package com.universium.webcraft.core;

import com.google.gson.JsonObject;
import com.universium.webcraft.api.WebCraftChanges;
import com.universium.webcraft.api.WebCraftLifecycleFeed;

final class ServerStatusFixture implements WebCraftLifecycleFeed {
    static final String PATH = "/api/v1/server-status";
    private final WebCraftChanges changes = new WebCraftChanges();
    private volatile String state = "starting";

    void markReady() {
        if (!state.equals("starting")) return;
        state = "ready";
        changes.changed();
    }

    void markStopping() {
        state = "stopping";
        changes.changed();
    }

    @Override
    public Response unavailable() {
        return state.equals("ready") ? null : Response.error(503, "server_unavailable");
    }

    @Override
    public Response readPublic(String rawQuery) {
        if (rawQuery != null) return Response.error(400, "unsupported_query");
        var body = new JsonObject();
        body.addProperty("status", state);
        return Response.ok(body);
    }

    @Override
    public WebCraftChanges changes() {
        return changes;
    }
}
