package com.universium.webcraft.essentials.attribution;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import com.universium.webcraft.api.WebCraftReadRoute;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

public final class ModAttributionRoute implements WebCraftReadRoute.PublicRoute {
    public static final String PATH = "/api/v1/internal/mod-attributions";
    private static final Gson JSON = new GsonBuilder().serializeNulls().create();
    private static final Response LOADING = Response.error(503, "mod_attributions_loading");
    private static final Response UNAVAILABLE = Response.error(503, "mod_attributions_unavailable");

    private final CompletableFuture<Response> cached;

    ModAttributionRoute(Supplier<ModAttributionInventory.Snapshot> capture, Executor executor) {
        cached = CompletableFuture.supplyAsync(() -> Response.bytes(
                        JSON.toJson(capture.get()).getBytes(StandardCharsets.UTF_8), "application/json; charset=utf-8"), executor)
                .exceptionally(error -> {
                    LogUtils.getLogger().warn("WebCraft mod attribution inventory could not be captured ({})",
                            error.getCause() == null ? error.getClass().getSimpleName()
                                    : error.getCause().getClass().getSimpleName());
                    return UNAVAILABLE;
                });
    }

    /** Builds a single snapshot over the life of the feed. */
    public ModAttributionRoute(java.nio.file.Path instance, Executor executor) {
        this(() -> ModAttributionInventory.capture(instance), executor);
    }

    @Override
    public Response readPublic(String rawQuery) {
        return rawQuery == null ? cached.getNow(LOADING) : Response.error(400, "unsupported_query");
    }
}
