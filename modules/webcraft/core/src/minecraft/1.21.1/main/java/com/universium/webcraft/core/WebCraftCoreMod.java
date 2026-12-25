package com.universium.webcraft.core;

import com.mojang.logging.LogUtils;
import com.universium.webcraft.api.RegisterWebCraftModulesEvent;
import com.universium.webcraft.api.RegisterWebCraftFeedsEvent;
import com.universium.webcraft.api.WebCraftReadRoute;
import com.universium.webcraft.api.WebCraftLegacySpec;
import com.universium.webcraft.api.WebCraftLifecycleFeed;
import com.universium.webcraft.api.WebCraftListenerOpenedEvent;
import com.universium.webcraft.api.WebCraftReloadEvent;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.slf4j.Logger;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.UUID;

@Mod(WebCraftCoreMod.MOD_ID)
public final class WebCraftCoreMod {
    public static final String MOD_ID = "webcraft_core";

    private static final Logger LOGGER = LogUtils.getLogger();

    private final ServerSettings settings = new ServerSettings();
    private final InstanceSettings instance = new InstanceSettings();
    private boolean instanceReady;
    private Map<ResourceLocation, Map<String, WebCraftReadRoute>> registeredModules = Map.of();
    private WebCraftHttpServer listener;

    public WebCraftCoreMod(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER,
                new WebCraftLegacySpec(settings.spec, InstanceConfigMigration.SERVER), ServerSettings.FILE_NAME);
        modBus.addListener(this::onCommonSetup);
        NeoForge.EVENT_BUS.addListener(this::onAboutToStart);
        NeoForge.EVENT_BUS.addListener(this::onStarted);
        NeoForge.EVENT_BUS.addListener(this::onStopping);
        NeoForge.EVENT_BUS.addListener(this::onStopped);
        NeoForge.EVENT_BUS.addListener(this::registerCommands);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(this::collectModules);
    }

    private void collectModules() {
        Map<ResourceLocation, Map<String, WebCraftReadRoute>> registrations = new HashMap<>();
        ModLoader.postEvent(new RegisterWebCraftModulesEvent((id, routes) -> {
            if (!id.getNamespace().matches("[a-z0-9][a-z0-9_.-]*") || !id.getPath().matches("[a-z0-9_-]+")
                    || routes.keySet().stream().anyMatch(key -> !key.matches("[a-z0-9_-]+"))) {
                throw new IllegalArgumentException("WebCraft module IDs and route names must use URL-safe segments: " + id);
            }
            if (registrations.putIfAbsent(id, routes) != null) {
                throw new IllegalArgumentException("WebCraft module already registered: " + id);
            }
        }));
        registeredModules = Map.copyOf(registrations);
        LOGGER.info("WebCraft registered modules: {}", registeredModules.keySet());
    }

    private void onAboutToStart(ServerAboutToStartEvent event) {
        var server = event.getServer();
        loadInstance(server);
        boolean dedicated = server.isDedicatedServer();
        boolean enabled = settings.listenerEnabled(dedicated);
        if (!dedicated && !enabled) {
            return;
        }
        if (instanceReady && enabled) {
            startListener(server, true);
        }
    }

    private void loadInstance(MinecraftServer server) {
        instanceReady = false;
        try {
            InstanceConfigMigration.load(instance, FMLPaths.CONFIGDIR.get(),
                    server.getWorldPath(LevelResource.ROOT).resolve("serverconfig"));
            instanceReady = true;
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Could not load WebCraft instance settings; the API listener will remain closed", exception);
        }
    }

    private void onStarted(ServerStartedEvent event) {
        initializeFeeds(event.getServer());
    }

    private void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("webcraft")
                .then(Commands.literal("reload").requires(source -> source.hasPermission(4))
                        .executes(context -> reload(context.getSource()))));
    }

    private int reload(CommandSourceStack source) {
        var server = source.getServer();
        closeListener();
        loadInstance(server);
        boolean refreshed = true;
        try {
            NeoForge.EVENT_BUS.post(new WebCraftReloadEvent(server));
            collectModules();
        } catch (RuntimeException exception) {
            LOGGER.error("A WebCraft add-on failed to reload", exception);
            refreshed = false;
        }
        try {
            initializeFeeds(server);
        } catch (RuntimeException exception) {
            LOGGER.error("WebCraft reload failed", exception);
            source.sendFailure(Component.literal("WebCraft reload failed. See the server log."));
            return 0;
        }
        if (listener == null && settings.listenerEnabled(server.isDedicatedServer())) {
            source.sendFailure(Component.literal("WebCraft could not reopen its API listener. See the server log."));
            return 0;
        }
        if (!refreshed) {
            source.sendFailure(Component.literal("A WebCraft add-on failed to reload. See the server log."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(listener == null
                ? "WebCraft reloaded. The API listener is disabled."
                : "WebCraft reloaded. The API listener is active."), false);
        return 1;
    }

    private void initializeFeeds(MinecraftServer server) {
        boolean dedicated = server.isDedicatedServer();
        boolean enabled = settings.listenerEnabled(dedicated);
        if (!dedicated && !enabled) {
            return;
        }
        if (!enabled || !instanceReady) {
            collectExtensionFeeds(server, false, false, Set.of());
            return;
        }
        if (listener == null) startListener(server, false);
    }

    private void startListener(MinecraftServer server, boolean starting) {
        Map<ResourceLocation, Map<String, WebCraftReadRoute>> active = new HashMap<>();
        for (String configuredId : settings.enabledModules.get()) {
            ResourceLocation id = ResourceLocation.tryParse(configuredId);
            if (id == null || !registeredModules.containsKey(id)) {
                LOGGER.warn("WebCraft module is enabled but not installed: {}", configuredId);
            } else {
                active.put(id, registeredModules.get(id));
            }
        }

        WebCraftHttpServer.BearerToken token;
        try {
            token = new WebCraftHttpServer.BearerToken(System.getenv("WEBCRAFT_TOKEN"), "WEBCRAFT_TOKEN");
        } catch (IllegalArgumentException exception) {
            LOGGER.warn("WebCraft API listener is locked. {}", exception.getMessage());
            return;
        }
        WebCraftHttpServer.ViewerAccess access = null;
        if (!instance.value(instance.viewerUuid).isBlank()) {
            try {
                String configuredUuid = instance.value(instance.viewerUuid);
                UUID uuid = UUID.fromString(configuredUuid);
                if (!uuid.toString().equalsIgnoreCase(configuredUuid)) {
                    throw new IllegalArgumentException();
                }
                access = new WebCraftHttpServer.ViewerAccess(uuid, token);
            } catch (IllegalArgumentException exception) {
                LOGGER.warn("WebCraft viewer routes require a canonical viewer UUID.");
            }
        }

        try {
            var feeds = collectExtensionFeeds(server, true, starting,
                    active.keySet().stream().map(Object::toString).collect(Collectors.toUnmodifiableSet()));
            if (starting && feeds.stream().noneMatch(feed -> feed.handler() instanceof WebCraftLifecycleFeed)) return;
            var address = new InetSocketAddress(instance.listenerHost(server.isDedicatedServer()), instance.value(instance.port));
            var policy = ApiTransport.Policy.from(settings.apiTransport.get(), settings.routeTransports.get());
            var writes = new HashSet<String>(settings.allowedOperationPaths.get());
            if (settings.playerPrivacyEnabled.get()) writes.add("/api/v1/internal/players/privacy");
            if (settings.accountLinksEnabled.get() && server.isDedicatedServer()) writes.add("/api/v1/internal/account-links/redeem");
            listener = new WebCraftHttpServer(address, server, active, access, feeds, token, settings.apiDocsEnabled.get(),
                    policy, instance.value(instance.websocketOrigins), token,
                    writes, settings.operationTimeoutMillis.get(),
                    settings.pendingOperationLimit.get(), instance.sslContext(FMLPaths.GAMEDIR.get()),
                    new WebCraftHttpServer.Limits(settings.requestsPerSecond.get(), settings.maxHttpRequestBytes.get(),
                            settings.maxHttpResponseBytes.get(), settings.maxConnections.get()));
            NeoForge.EVENT_BUS.post(new WebCraftListenerOpenedEvent(server));
            LOGGER.info("WebCraft API is listening on {}", listener.address());
        } catch (IOException | RuntimeException exception) {
            closeListener();
            LOGGER.error("WebCraft could not start its API listener", exception);
        }
    }

    private List<WebCraftHttpServer.Feed> collectExtensionFeeds(MinecraftServer server, boolean accepting, boolean starting, Set<String> modules) {
        var labels = accepting ? Map.of("serverName", instance.value(instance.serverName),
                "joinAddress", instance.value(instance.joinAddress),
                "serverInfoPath", feedPath("/api/v1/server-info", instance.value(instance.serverInfoExposure)),
                "serverStatusPath", feedPath("/api/v1/server-status", instance.value(instance.serverStatusExposure))) : Map.<String, String>of();
        var feeds = new ArrayList<WebCraftHttpServer.Feed>();
        NeoForge.EVENT_BUS.post(new RegisterWebCraftFeedsEvent(server, starting, labels, modules,
                path -> feedPolicy(path, accepting), feed -> {
            if (!accepting) return;
            boolean internal = feed.path().startsWith("/api/v1/internal/");
            String publicPath = internal ? "/api/v1" + feed.path().substring("/api/v1/internal".length()) : feed.path();
            var policy = feed.policy();
            boolean httpOnly = policy.transport() == RegisterWebCraftFeedsEvent.Transport.HTTP_ONLY;
            var transport = httpOnly ? ApiTransport.HTTP : ApiTransport.valueOf(policy.transport().name());
            feeds.add(new WebCraftHttpServer.Feed(publicPath, internal ? FeedExposure.INTERNAL : FeedExposure.PUBLIC,
                    feed.route(), policy.loopbackOnly(), transport, httpOnly));
        }));
        return feeds;
    }

    private static String feedPath(String path, FeedExposure exposure) {
        return exposure == FeedExposure.PUBLIC ? path : "/api/v1/internal" + path.substring("/api/v1".length());
    }

    private RegisterWebCraftFeedsEvent.Policy feedPolicy(String path, boolean accepting) {
        return switch (path) {
            case "/api/v1/server-info", "/api/v1/internal/server-info" -> new RegisterWebCraftFeedsEvent.Policy(accepting,
                    !instanceReady || instance.value(instance.serverInfoLoopbackOnly), RegisterWebCraftFeedsEvent.Transport.INHERIT);
            case "/api/v1/server-status", "/api/v1/internal/server-status" -> new RegisterWebCraftFeedsEvent.Policy(accepting,
                    !instanceReady || instance.value(instance.serverStatusLoopbackOnly), RegisterWebCraftFeedsEvent.Transport.INHERIT);
            case "/api/v1/internal/account-links/redeem" -> new RegisterWebCraftFeedsEvent.Policy(accepting
                    && settings.accountLinksEnabled.get(), !instanceReady || !instance.value(instance.accountLinksAllowRemote),
                    RegisterWebCraftFeedsEvent.Transport.HTTP_ONLY);
            case "/api/v1/internal/players" -> new RegisterWebCraftFeedsEvent.Policy(settings.playerHistoryEnabled.get(),
                    instanceReady ? instance.value(instance.playerHistoryLoopbackOnly) : true,
                    RegisterWebCraftFeedsEvent.Transport.valueOf(settings.playerHistoryTransport.get().name()));
            case "/api/v1/internal/players/all" -> new RegisterWebCraftFeedsEvent.Policy(settings.playerRosterEnabled.get(),
                    instanceReady ? instance.value(instance.playerRosterLoopbackOnly) : true,
                    RegisterWebCraftFeedsEvent.Transport.valueOf(settings.playerRosterTransport.get().name()));
            case "/api/v1/internal/players/online" -> new RegisterWebCraftFeedsEvent.Policy(accepting && settings.onlinePlayersEnabled.get(),
                    instanceReady ? instance.value(instance.onlinePlayersLoopbackOnly) : true,
                    RegisterWebCraftFeedsEvent.Transport.valueOf(settings.onlinePlayersTransport.get().name()));
            case "/api/v1/internal/advancements" -> new RegisterWebCraftFeedsEvent.Policy(accepting && settings.advancementsEnabled.get(),
                    instanceReady ? instance.value(instance.advancementsLoopbackOnly) : true,
                    RegisterWebCraftFeedsEvent.Transport.valueOf(settings.advancementsTransport.get().name()));
            default -> new RegisterWebCraftFeedsEvent.Policy(accepting && (settings.enabledFeedPaths.get().contains(path)
                    || path.equals("/api/v1/internal/mod-attributions") && settings.modAttributionsEnabled.get()
                    || path.equals("/api/v1/internal/players/privacy") && settings.playerPrivacyEnabled.get()),
                    true, RegisterWebCraftFeedsEvent.Transport.HTTP_ONLY);
        };
    }

    private void onStopping(ServerStoppingEvent event) {
        if (listener != null && !listener.hasLifecycleGate()) closeListener();
    }

    private void onStopped(ServerStoppedEvent event) {
        closeListener();
    }

    private void closeListener() {
        if (listener != null) {
            listener.close();
            listener = null;
        }
    }
}
