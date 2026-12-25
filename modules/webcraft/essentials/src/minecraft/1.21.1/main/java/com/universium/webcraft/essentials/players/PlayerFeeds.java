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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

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
    private boolean bulkEnabled;
    private boolean loaded;

    private final BiFunction<MinecraftServer, List<UUID>, Map<UUID, Integer>> questCounts;

    public PlayerFeeds(IEventBus events, BiFunction<MinecraftServer, List<UUID>, Map<UUID, Integer>> questCounts) {
        this.questCounts = questCounts;
        events.addListener(this::registerFeeds);
        events.addListener(this::start);
        events.addListener(this::tick);
        events.addListener(this::join);
        events.addListener(this::logout);
        events.addListener(this::reset);
    }

    private void registerFeeds(RegisterWebCraftFeedsEvent event) {
        var server = event.server();
        historyEnabled = event.enabled(PlayerHistoryRoute.PATH);
        rosterEnabled = event.enabled(PlayerListRoute.ROSTER_PATH);
        onlineEnabled = event.enabled(PlayerListRoute.ONLINE_PATH);
        advancementsEnabled = event.enabled(AdvancementsRoute.PATH);
        bulkEnabled = event.enabled(BulkPlayerStatsRoute.PATH);
        event.register(PlayerHistoryRoute.PATH, historyRoute);
        event.register(PlayerListRoute.ROSTER_PATH, rosterRoute);
        event.register(PlayerListRoute.ONLINE_PATH, onlineRoute);
        var privacy = new PlayerPrivacyRoute(server.getWorldPath(LevelResource.ROOT).resolve("webcraft-privacy"));
        event.register(PlayerPrivacyRoute.PATH, privacy);
        var snapshots = advancementsEnabled ? new AdvancementSnapshots(server, () -> roster) : null;
        var saves = advancementsEnabled
                ? new SavedAdvancements(server.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR), server.getFixerUpper()) : null;
        if (snapshots != null) {
            event.register(AdvancementsRoute.PATH, new AdvancementsRoute(server, snapshots::capture, saves));
        }
        if (bulkEnabled) {
            boolean questsEnabled = questCounts != null && event.moduleEnabled("webcraft_quests:quests");
            event.register(BulkPlayerStatsRoute.PATH, new BulkPlayerStatsRoute(server, privacy,
                    hidden -> captureStats(server, hidden, snapshots, saves, questsEnabled)));
        }
        if (server.overworld() != null) load(server);
    }

    private BulkPlayerStatsRoute.Snapshot captureStats(MinecraftServer server, Set<UUID> hidden,
                                                        AdvancementSnapshots advancements, SavedAdvancements saves,
                                                        boolean questsEnabled) {
        if (roster == null) return null;
        var players = roster.identities().stream().filter(player -> !hidden.contains(player.uuid())).toList();
        var quests = questsEnabled ? questCounts.apply(server, players.stream().map(PlayerRoster.NamedPlayer::uuid).toList()) : null;
        var questState = !questsEnabled ? "disabled" : quests == null ? "unavailable" : "ready";
        var visible = advancements == null ? null : advancements.catalog().stream().collect(Collectors.toUnmodifiableMap(
                AdvancementSnapshots.Entry::id, AdvancementSnapshots.Entry::requirements));
        var list = server.getPlayerList();
        var rows = new ArrayList<BulkPlayerStatsRoute.Player>(players.size());
        for (var player : players) {
            var uuid = player.uuid();
            var online = list.getPlayer(uuid);
            var name = player.name() == null ? "" : player.name();
            var operator = list.isOp(new com.mojang.authlib.GameProfile(uuid, name));
            var completed = advancements == null ? null : advancements.countOnline(online, visible.keySet());
            rows.add(new BulkPlayerStatsRoute.Player(uuid, player.name(), operator, completed,
                    quests == null ? null : quests.get(uuid)));
        }
        return new BulkPlayerStatsRoute.Snapshot(List.copyOf(rows),
                saves == null ? null : uuid -> saves.count(uuid, visible), questState);
    }

    private void start(ServerStartedEvent event) {
        if (!loaded) load(event.getServer());
    }

    private void load(MinecraftServer server) {
        loaded = true;
        boolean needRoster = rosterEnabled || advancementsEnabled || bulkEnabled;
        history = null;
        roster = null;
        online = null;
        if (historyEnabled || needRoster) {
            var storage = server.overworld().getDataStorage();
            history = storage.computeIfAbsent(PlayerHistoryData.FACTORY, PlayerHistoryData.FILE_NAME);
            var players = history.players();
            if (historyEnabled) historyRoute.publish(players);
            if (needRoster) {
                roster = new PlayerRoster(server.getWorldPath(LevelResource.ROOT),
                        server.getServerDirectory().resolve("usercache.json"), players, rosterEnabled);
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
        var name = player.getGameProfile().getName();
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
