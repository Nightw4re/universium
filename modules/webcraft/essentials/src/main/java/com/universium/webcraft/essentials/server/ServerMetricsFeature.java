package com.universium.webcraft.essentials.server;

import com.universium.webcraft.core.platform.ServerCompat;
import com.mojang.logging.LogUtils;
import com.universium.webcraft.api.RegisterWebCraftFeedsEvent;
import com.universium.webcraft.api.WebCraftLegacySpec;
import com.universium.webcraft.api.WebCraftReloadEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/** Supplies the optional Minecraft server metrics and readiness feeds. */
public final class ServerMetricsFeature {
    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();
    private final ServerInfoSettings infoSettings = new ServerInfoSettings();
    private final ServerStatusSettings statusSettings = new ServerStatusSettings();
    private final WebCraftLegacySpec infoSpec = new WebCraftLegacySpec(infoSettings.spec,
            Map.of("name", "serverName", "joinAddress", "joinAddress", "exposure", "serverInfoExposure",
                    "loopbackOnly", "serverInfoLoopbackOnly"));
    private ModConfig serverInfoConfig;
    private Instant worldStart;
    private long serverStartedAt;
    private ServerStatusRoute status;
    private ServerInfoRoute infoRoute;
    private ServerInfoFeed info;
    private IdleRefresh idleRefresh;

    public ServerMetricsFeature(IEventBus modBus, IEventBus events, ModContainer container) {
        container.registerConfig(ServerCompat.serverConfig(), infoSpec, ServerInfoSettings.FILE_NAME);
        container.registerConfig(ServerCompat.serverConfig(), new WebCraftLegacySpec(statusSettings.spec,
                Map.of("exposure", "serverStatusExposure", "loopbackOnly", "serverStatusLoopbackOnly")),
                ServerStatusSettings.FILE_NAME);
        modBus.addListener(ModConfigEvent.Loading.class, this::onConfigLoaded);
        events.addListener(RegisterWebCraftFeedsEvent.class, this::registerFeeds);
        events.addListener(ServerAboutToStartEvent.class, this::aboutToStart);
        events.addListener(ServerStartedEvent.class, this::started);
        events.addListener(ServerTickEvent.Post.class, this::tick);
        events.addListener(WebCraftReloadEvent.class, this::reload);
        events.addListener(ServerStoppingEvent.class, this::stopping);
        events.addListener(ServerStoppedEvent.class, this::stopped);
    }

    private void registerFeeds(RegisterWebCraftFeedsEvent event) {
        if (infoSettings.enabled.get()) {
            String path = event.label("serverInfoPath", ServerInfoRoute.PATH);
            if (event.enabled(path)) {
                if (infoRoute == null) {
                    infoRoute = new ServerInfoRoute(event.label("serverName", ""), event.label("joinAddress", ""));
                }
                event.register(path, infoRoute, infoSettings.transport.get());
                if (info == null && !event.starting() && event.server().overworld() != null) {
                    if (serverStartedAt == 0) serverStartedAt = System.nanoTime();
                    info = initializeServerInfo(event.server(), infoRoute);
                }
            }
        }
        if (statusSettings.enabled.get()) {
            String path = event.label("serverStatusPath", "/api/v1/internal/server-status");
            if (event.enabled(path)) {
                status = new ServerStatusRoute();
                if (event.server().isReady()) status.markReady();
                event.register(path, status, statusSettings.transport.get());
            }
        }
    }

    private void aboutToStart(ServerAboutToStartEvent event) {
        if (event.getServer().isDedicatedServer() || infoRoute != null) rememberWorldStart(event.getServer());
    }

    private void started(ServerStartedEvent event) {
        if (serverStartedAt == 0) serverStartedAt = System.nanoTime();
        if (info == null && infoRoute != null) info = initializeServerInfo(event.getServer(), infoRoute);
        // An empty server pauses and stops ticking on Minecraft 1.21.2+; keep uptime and player counts current.
        var server = event.getServer();
        closeIdleRefresh();
        idleRefresh = new IdleRefresh(server, () -> {
            if (info != null) info.tick(server);
        }, 1, TimeUnit.SECONDS);
    }

    private void tick(ServerTickEvent.Post event) {
        if (info != null) info.tick(event.getServer());
        if (status != null && event.getServer().isReady()) status.markReady();
    }

    private void reload(WebCraftReloadEvent event) {
        stopInfo();
        status = null;
        rememberWorldStart(event.server());
    }

    private void stopping(ServerStoppingEvent event) {
        closeIdleRefresh();
        if (status != null) status.markStopping();
        stopInfo();
    }

    private void closeIdleRefresh() {
        if (idleRefresh != null) idleRefresh.close();
        idleRefresh = null;
    }

    private void stopped(ServerStoppedEvent event) {
        closeIdleRefresh();
        status = null;
        worldStart = null;
        serverInfoConfig = null;
        serverStartedAt = 0;
    }

    private void stopInfo() {
        if (info != null) info.stop();
        info = null;
        infoRoute = null;
    }

    private void rememberWorldStart(MinecraftServer server) {
        var world = server.getWorldPath(LevelResource.ROOT);
        try {
            worldStart = WorldAgeData.remember(world, server.getWorldData().overworldData().isInitialized(),
                    Instant.now(), configuredWorldStart(server));
        } catch (IOException exception) {
            LOGGER.warn("Could not remember the WebCraft world start for {}", world, exception);
        }
    }

    private void onConfigLoaded(ModConfigEvent.Loading event) {
        var config = event.getConfig();
        if (ServerInfoSettings.FILE_NAME.equals(config.getFileName())) {
            serverInfoConfig = config;
        }
    }

    private Instant configuredWorldStart(MinecraftServer server) {
        var worldConfigPath = server.getWorldPath(LevelResource.ROOT)
                .resolve(ServerCompat.WORLD_CONFIG_FOLDER).resolve(ServerInfoSettings.FILE_NAME).toAbsolutePath().normalize();
        String configured = infoSettings.worldStartTimestamp.get();
        var loaded = serverInfoConfig == null ? null : serverInfoConfig.getFullPath().toAbsolutePath().normalize();
        String value = ServerCompat.worldOnlyValue(loaded, worldConfigPath, "worldStartTimestamp", configured);
        if (value == null || value.isBlank()) {
            if (!configured.isBlank()) {
                LOGGER.warn("Ignoring worldStartTimestamp outside the current world's WebCraft config: {}", worldConfigPath);
            }
            return null;
        }
        var start = WorldAgeData.parse(value).filter(timestamp -> !timestamp.isAfter(Instant.now()));
        if (start.isEmpty()) {
            LOGGER.warn("Ignoring worldStartTimestamp in {}. Use a verified ISO-8601 timestamp in the past.", worldConfigPath);
        }
        return start.orElse(null);
    }

    private ServerInfoFeed initializeServerInfo(MinecraftServer server, ServerInfoRoute route) {
        boolean publishName = infoSettings.publishModpackName.get();
        boolean publishVersion = infoSettings.publishModpackVersion.get();
        Optional<ModpackMetadata.Identity> pack = Optional.empty();
        if (publishName || publishVersion) {
            var selection = new ModpackMetadata.Selection(infoSettings.modpackSource.get(), infoSettings.modpackFile.get(),
                    infoSettings.modpackNameKey.get(), infoSettings.modpackVersionKey.get());
            pack = new ModpackMetadata(FMLPaths.GAMEDIR.get(), ModpackMetadata::readRunningBcc).resolve(selection);
        }
        route.initializeModpack(pack, publishName, publishVersion);
        return new ServerInfoFeed(route, infoSettings, server, worldStart, serverStartedAt);
    }

}
