package com.universium.webcraft.core;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.EnumSet;
import java.util.List;

final class ServerSettings {
    static final String FILE_NAME = "webcraft-server.toml";

    final ModConfigSpec spec;
    final ModConfigSpec.BooleanValue listenerEnabled;
    final ModConfigSpec.BooleanValue singleplayerEnabled;
    final ModConfigSpec.ConfigValue<List<? extends String>> enabledModules;
    final ModConfigSpec.BooleanValue apiDocsEnabled;
    final ModConfigSpec.BooleanValue accountLinksEnabled;
    final ModConfigSpec.BooleanValue playerHistoryEnabled;
    final ModConfigSpec.BooleanValue onlinePlayersEnabled;
    final ModConfigSpec.BooleanValue playerRosterEnabled;
    final ModConfigSpec.BooleanValue playerPrivacyEnabled;
    final ModConfigSpec.BooleanValue modAttributionsEnabled;
    final ModConfigSpec.EnumValue<ApiTransport> apiTransport;
    final ModConfigSpec.ConfigValue<List<? extends String>> routeTransports;
    final ModConfigSpec.EnumValue<ApiTransport> playerHistoryTransport;
    final ModConfigSpec.EnumValue<ApiTransport> onlinePlayersTransport;
    final ModConfigSpec.EnumValue<ApiTransport> playerRosterTransport;
    final ModConfigSpec.BooleanValue advancementsEnabled;
    final ModConfigSpec.EnumValue<ApiTransport> advancementsTransport;
    final ModConfigSpec.ConfigValue<List<? extends String>> allowedOperationPaths;
    final ModConfigSpec.ConfigValue<List<? extends String>> enabledFeedPaths;
    final ModConfigSpec.IntValue operationTimeoutMillis;
    final ModConfigSpec.IntValue pendingOperationLimit;
    final ModConfigSpec.IntValue requestsPerSecond;
    final ModConfigSpec.IntValue maxHttpRequestBytes;
    final ModConfigSpec.IntValue maxHttpResponseBytes;
    final ModConfigSpec.IntValue maxConnections;

    ServerSettings() {
        var builder = new ModConfigSpec.Builder();
        listenerEnabled = builder.comment("Start the WebCraft API listener on dedicated servers.")
                .define("listenerEnabled", false);
        singleplayerEnabled = builder.comment("Start the WebCraft API listener while a singleplayer world is open.")
                .define("singleplayerEnabled", false);
        apiTransport = builder.comment("Default transport for API routes and discovery.")
                .defineEnum("apiTransport", ApiTransport.HTTP, EnumSet.of(ApiTransport.HTTP, ApiTransport.WEBSOCKET, ApiTransport.BOTH));
        routeTransports = builder.comment("Exact path overrides. These take precedence over feed and global settings.")
                .defineListAllowEmpty("routeTransports", List.of(), () -> "/api/v1/modules=BOTH", value -> value instanceof String);
        enabledModules = builder.comment("Installed WebCraft modules that may expose API routes.")
                .defineListAllowEmpty("enabledModules", List.of(), () -> "modid:module", value -> value instanceof String);
        allowedOperationPaths = builder.comment("Exact registered action and event paths enabled by the operator.")
                .defineListAllowEmpty("allowedOperationPaths", List.of(), () -> "/api/v1/modules/example/actions/save",
                        value -> value instanceof String path && path.matches("/api/v1/(?:modules|internal)/[a-z0-9_.-]+(?:/[a-z0-9_-]+)*"));
        operationTimeoutMillis = builder.defineInRange("operationTimeoutMillis", 5000, 100, 120_000);
        enabledFeedPaths = builder.comment("Exact registered internal HTTP feeds enabled by the operator.")
                .defineListAllowEmpty("enabledFeedPaths", List.of(), () -> "/api/v1/internal/example/data",
                        value -> value instanceof String path && path.matches("/api/v1/internal/[a-z0-9_-]+(?:/[a-z0-9_-]+)*"));
        pendingOperationLimit = builder.defineInRange("pendingOperationLimit", 32, 1, 256);
        requestsPerSecond = builder.defineInRange("requestsPerSecond", 64, 1, 1024);
        maxHttpRequestBytes = builder.defineInRange("maxHttpRequestBytes", 8192, 1024, 1024 * 1024);
        maxHttpResponseBytes = builder.defineInRange("maxHttpResponseBytes", 64 * 1024 * 1024,
                1024, 64 * 1024 * 1024);
        maxConnections = builder.defineInRange("maxConnections", 128, 1, 512);
        apiDocsEnabled = builder.comment("Expose authenticated Swagger UI and the OpenAPI document.")
                .define("apiDocsEnabled", false);
        accountLinksEnabled = builder.comment("Enable /webcraft link and the HTTP redemption endpoint on dedicated servers.",
                        "Requires WEBCRAFT_TOKEN and an active API listener.")
                .define("accountLinksEnabled", false);
        playerHistoryEnabled = builder.comment("Record player joins and expose the history through the token-protected internal feed.")
                .define("playerHistoryEnabled", false);
        playerHistoryTransport = builder.comment("Override apiTransport for the player history feed.")
                .defineEnum("playerHistoryTransport", ApiTransport.INHERIT);
        onlinePlayersEnabled = builder.comment("Expose listed online players and their ping through a token-protected internal feed.")
                .define("onlinePlayersEnabled", false);
        onlinePlayersTransport = builder.comment("Override apiTransport for the online player feed.")
                .defineEnum("onlinePlayersTransport", ApiTransport.INHERIT);
        playerRosterEnabled = builder.comment("Expose identities from this world's saved player records and track future logins.",
                        "Uses a token-protected internal feed.")
                .define("playerRosterEnabled", false);
        playerPrivacyEnabled = builder.comment("Enable the HTTP-only machine endpoint for storing player privacy settings.",
                        "The endpoint always requires loopback and the WebCraft feed token.")
                .define("playerPrivacyEnabled", false);
        modAttributionsEnabled = builder.comment("Expose installed mod license and attribution metadata over HTTP.",
                        "The endpoint always requires loopback and the WebCraft feed token.")
                .define("modAttributionsEnabled", false);
        playerRosterTransport = builder.comment("Override apiTransport for the player roster feed.")
                .defineEnum("playerRosterTransport", ApiTransport.INHERIT);
        advancementsEnabled = builder.comment("Expose the visible advancement catalog and selected player progress.",
                        "Uses the token-protected internal API and records player identities for name lookups.")
                .define("advancementsEnabled", false);
        advancementsTransport = builder.comment("Override apiTransport for the advancements route.")
                .defineEnum("advancementsTransport", ApiTransport.INHERIT);
        spec = builder.build();
    }

    boolean listenerEnabled(boolean dedicated) {
        return dedicated ? listenerEnabled.get()
                : !Boolean.getBoolean("webcraft.automaticExport") && singleplayerEnabled.get();
    }
}
