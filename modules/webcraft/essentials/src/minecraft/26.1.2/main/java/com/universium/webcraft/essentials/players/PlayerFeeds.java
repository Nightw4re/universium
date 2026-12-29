package com.universium.webcraft.essentials.players;

import com.google.gson.JsonArray;
import com.universium.webcraft.api.RegisterWebCraftFeedsEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

/** Publishes player records and advancement data through WebCraft's public feed registry. */
public final class PlayerFeeds {
    private final PlayerHistoryRoute historyRoute = new PlayerHistoryRoute();
    private final PlayerListRoute onlineRoute = new PlayerListRoute();
    private final PlayerListRoute rosterRoute = new PlayerListRoute();
    private PlayerHistoryData history;
    private PlayerRoster roster;
    private OnlinePlayersFeed online;
    private boolean historyEnabled;
    private boolean rosterEnabled;
    private boolean onlineEnabled;
    private boolean advancementsEnabled;
    private boolean loaded;

    public PlayerFeeds(IEventBus events) {
        events.addListener(RegisterWebCraftFeedsEvent.class, this::registerFeeds);
        events.addListener(ServerStartedEvent.class, this::start);
        events.addListener(ServerTickEvent.Post.class, this::tick);
        events.addListener(PlayerEvent.PlayerLoggedInEvent.class, this::join);
        events.addListener(PlayerEvent.PlayerLoggedOutEvent.class, this::logout);
        events.addListener(ServerStoppedEvent.class, this::reset);
    }

    private void registerFeeds(RegisterWebCraftFeedsEvent event) {
        var server = event.server();
        historyEnabled = event.enabled(PlayerHistoryRoute.PATH);
        rosterEnabled = event.enabled(PlayerListRoute.ROSTER_PATH);
        onlineEnabled = event.enabled(PlayerListRoute.ONLINE_PATH);
        advancementsEnabled = event.enabled(AdvancementsRoute.PATH);
        event.register(PlayerHistoryRoute.PATH, historyRoute);
        event.register(PlayerListRoute.ROSTER_PATH, rosterRoute);
        event.register(PlayerListRoute.ONLINE_PATH, onlineRoute);
        if (event.enabled(PlayerPrivacyRoute.PATH)) {
            event.register(PlayerPrivacyRoute.PATH,
                    new PlayerPrivacyRoute(server.getWorldPath(LevelResource.ROOT).resolve("webcraft-privacy")));
        }
        if (advancementsEnabled) {
            var snapshots = new AdvancementSnapshots(server, () -> roster);
            var saves = new SavedAdvancements(server.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR), server.getFixerUpper());
            event.register(AdvancementsRoute.PATH, new AdvancementsRoute(server, snapshots::capture, saves));
        }
        if (server.overworld() != null) load(server);
    }

    private void start(ServerStartedEvent event) {
        if (!loaded) load(event.getServer());
    }

    private void load(MinecraftServer server) {
        loaded = true;
        boolean needRoster = rosterEnabled || advancementsEnabled;
        history = null;
        roster = null;
        online = null;
        if (historyEnabled || needRoster) {
            var storage = server.overworld().getDataStorage();
            history = PlayerHistoryData.load(storage, server.getWorldPath(LevelResource.ROOT));
            var players = history.players();
            if (historyEnabled) historyRoute.publish(players);
            if (needRoster) {
                roster = new PlayerRoster(server.getWorldPath(LevelResource.ROOT),
                        server.getServerDirectory().resolve("usercache.json"), players);
                if (rosterEnabled) rosterRoute.publish(roster.snapshot());
            }
        }
        if (onlineEnabled) {
            online = new OnlinePlayersFeed(onlineRoute);
            online.tick(server);
        }
    }

    private void tick(ServerTickEvent.Post event) {
        if (online != null) online.tick(event.getServer());
    }

    private void join(PlayerEvent.PlayerLoggedInEvent event) {
        if (history == null || !(event.getEntity() instanceof ServerPlayer player)) return;
        var uuid = player.getUUID();
        var name = player.getGameProfile().name();
        history.recordJoin(uuid, name, System.currentTimeMillis());
        if (historyEnabled) historyRoute.publish(history.players());
        if (roster != null) {
            roster.recordJoin(uuid, name);
            if (rosterEnabled) rosterRoute.publish(roster.snapshot());
        }
    }

    private void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (roster != null && rosterEnabled && event.getEntity() instanceof ServerPlayer player) {
            roster.recordPlayTime(player.getUUID(), player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)));
            rosterRoute.publish(roster.snapshot());
        }
    }

    private void reset(ServerStoppedEvent event) {
        loaded = false;
        history = null;
        roster = null;
        online = null;
        historyRoute.publish(List.of());
        rosterRoute.publish(new JsonArray());
        onlineRoute.publish(new JsonArray());
    }
}
