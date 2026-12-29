package com.universium.webcraft.essentials.players;

import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.SavedDataStorage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class PlayerHistoryData extends SavedData {
    static final String FILE_NAME = "webcraft_player_history";
    static final SavedDataType<PlayerHistoryData> TYPE = SavedDataTypes.create(
            Identifier.fromNamespaceAndPath("webcraft", "player_history"), PlayerHistoryData::new,
            CompoundTag.CODEC.xmap(PlayerHistoryData::decode, PlayerHistoryData::encode));

    private final Map<UUID, Player> players = new LinkedHashMap<>();

    record Player(UUID uuid, String name, long lastSeenAt) {}

    static PlayerHistoryData load(SavedDataStorage storage, Path world) {
        var existing = storage.get(TYPE);
        if (existing != null) return existing;
        var legacy = world.resolve("data").resolve(FILE_NAME + ".dat");
        try {
            var root = NbtIo.readCompressed(legacy, NbtAccounter.create(64L * 1024 * 1024));
            var data = root.getCompound("data").orElseThrow(() -> new IOException("Missing player history payload"));
            if (data.getList("players").isEmpty()) throw new IOException("Missing player history entries");
            var migrated = decode(data);
            storage.set(TYPE, migrated);
            return migrated;
        } catch (NoSuchFileException exception) {
            return storage.computeIfAbsent(TYPE);
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not migrate WebCraft player history from " + legacy, exception);
        }
    }

    static PlayerHistoryData decode(CompoundTag tag) {
        var history = new PlayerHistoryData();
        var entries = tag.getListOrEmpty("players");
        for (int index = 0; index < entries.size(); index++) {
            if (!(entries.get(index) instanceof CompoundTag entry)) continue;
            var uuid = entry.read("uuid", UUIDUtil.CODEC);
            var name = entry.getString("name");
            if (uuid.isPresent() && name.isPresent()) {
                var player = new Player(uuid.get(), name.get(), entry.getLongOr("lastSeenAt", 0));
                history.players.put(player.uuid(), player);
            }
        }
        return history;
    }

    void recordJoin(UUID uuid, String name, long lastSeenAt) {
        var previous = players.get(uuid);
        if (previous == null || lastSeenAt >= previous.lastSeenAt()) {
            players.put(uuid, new Player(uuid, name, lastSeenAt));
            setDirty();
        }
    }

    List<Player> players() {
        return List.copyOf(players.values());
    }

    CompoundTag encode() {
        var tag = new CompoundTag();
        var entries = new ListTag();
        for (var player : players.values()) {
            var entry = new CompoundTag();
            entry.store("uuid", UUIDUtil.CODEC, player.uuid());
            entry.putString("name", player.name());
            entry.putLong("lastSeenAt", player.lastSeenAt());
            entries.add(entry);
        }
        tag.put("players", entries);
        return tag;
    }
}
