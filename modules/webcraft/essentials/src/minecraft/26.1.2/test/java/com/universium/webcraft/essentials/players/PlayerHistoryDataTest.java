package com.universium.webcraft.essentials.players;

import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.storage.SavedDataStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PlayerHistoryDataTest {
    @Test
    void migratesLegacyWorldHistoryAndUsesTheNewCopyAfterRestart(@TempDir Path world) throws Exception {
        var uuid = new UUID(0, 3);
        var old = new PlayerHistoryData();
        old.recordJoin(uuid, "Legacy", 1);
        var envelope = new CompoundTag();
        envelope.putInt("DataVersion", 3955);
        envelope.put("data", old.encode());
        var directory = Files.createDirectories(world.resolve("data"));
        var legacy = directory.resolve(PlayerHistoryData.FILE_NAME + ".dat");
        NbtIo.writeCompressed(envelope, legacy);

        try (var storage = new SavedDataStorage(null, directory, DataFixers.getDataFixer(), RegistryAccess.EMPTY)) {
            var history = PlayerHistoryData.load(storage, world);
            assertEquals(List.of(new PlayerHistoryData.Player(uuid, "Legacy", 1)), history.players());
            history.recordJoin(uuid, "Current", 2);
            storage.saveAndJoin();
        }
        assertTrue(Files.isRegularFile(legacy));
        try (var storage = new SavedDataStorage(null, directory, DataFixers.getDataFixer(), RegistryAccess.EMPTY)) {
            assertEquals(List.of(new PlayerHistoryData.Player(uuid, "Current", 2)),
                    PlayerHistoryData.load(storage, world).players());
        }
    }

    @Test
    void keepsTheLatestNamePerPlayerAcrossWorldSaves() {
        var id = new UUID(0, 1);
        var otherId = new UUID(0, 2);
        var history = new PlayerHistoryData();
        history.recordJoin(id, "OldName", 100);
        history.recordJoin(otherId, "OtherPlayer", 200);
        history.recordJoin(id, "NewName", 300);
        history.recordJoin(id, "OutdatedName", 250);
        assertTrue(history.isDirty());

        var loaded = PlayerHistoryData.decode(history.encode());
        assertEquals(List.of(new PlayerHistoryData.Player(id, "NewName", 300),
                new PlayerHistoryData.Player(otherId, "OtherPlayer", 200)), loaded.players());
    }
}
