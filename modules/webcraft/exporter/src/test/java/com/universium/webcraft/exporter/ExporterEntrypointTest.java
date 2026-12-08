package com.universium.webcraft.exporter;

import com.google.gson.JsonParser;
import com.universium.webcraft.core.WebCraftCoreMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

final class ExporterEntrypointTest {
    @Test
    void registersUnderCoreOnlyOnThePhysicalClient() throws IOException {
        var entrypoint = WebCraftExporterMod.class.getAnnotation(Mod.class);
        assertEquals(WebCraftCoreMod.MOD_ID, entrypoint.value());
        assertArrayEquals(new Dist[] {Dist.CLIENT}, entrypoint.dist());

        try (var config = new InputStreamReader(WebCraftExporterMod.class.getResourceAsStream("/webcraft_exporter.mixins.json"),
                StandardCharsets.UTF_8)) {
            var mixins = JsonParser.parseReader(config).getAsJsonObject();
            assertFalse(mixins.getAsJsonArray("client").isEmpty());
            assertFalse(mixins.has("server"));
            assertFalse(mixins.has("mixins"));
        }
    }
}
