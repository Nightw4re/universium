package com.universium.astraporta.forge;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.gametest.AstraPortaGameTests;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.RepositorySource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Forge has no event that adds tests from code, so the shared list of tests is written out as a data pack when the
 * test server starts.
 */
final class TestPack {
    static RepositorySource source() {
        return consumer -> {
            Path folder = write();
            Pack pack = Pack.readMetaAndCreate(
                    new PackLocationInfo("astraporta_tests", Component.literal("Astra Porta tests"),
                            PackSource.BUILT_IN, Optional.empty()),
                    new PathPackResources.PathResourcesSupplier(folder), PackType.SERVER_DATA,
                    new PackSelectionConfig(true, Pack.Position.TOP, false));
            consumer.accept(pack);
        };
    }

    private static Path write() {
        try {
            Path folder = Files.createTempDirectory("astraporta-tests");
            write(folder.resolve("pack.mcmeta"), """
                    {"pack": {"description": "Astra Porta tests", "min_format": 121, "max_format": 121}}""");
            Path data = folder.resolve("data/" + AstraPorta.MOD_ID);
            Map<Holder<TestEnvironmentDefinition<?>>, String> names = new IdentityHashMap<>();
            AstraPortaGameTests.instances(batch -> {
                Holder<TestEnvironmentDefinition<?>> holder =
                        Holder.direct(new TestEnvironmentDefinition.AllOf(List.of()));
                names.put(holder, batch);
                JsonObject environment = new JsonObject();
                environment.addProperty("type", "minecraft:all_of");
                environment.add("definitions", new JsonArray());
                write(data.resolve("test_environment/" + batch + ".json"), environment.toString());
                return holder;
            }, (id, test) -> {
                JsonObject instance = new JsonObject();
                instance.addProperty("type", "minecraft:function");
                instance.addProperty("function", id.toString());
                instance.addProperty("environment", AstraPorta.MOD_ID + ":" + names.get(test.batch()));
                instance.addProperty("structure", test.structure().toString());
                instance.addProperty("max_ticks", test.maxTicks());
                instance.addProperty("required", test.required());
                instance.addProperty("padding", test.padding());
                write(data.resolve("test_instance/" + id.getPath() + ".json"), instance.toString());
            });
            return folder;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void write(Path file, String text) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private TestPack() {
    }
}
