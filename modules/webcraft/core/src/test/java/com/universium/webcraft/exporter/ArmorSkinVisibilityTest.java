package com.universium.webcraft.exporter;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ArmorSkinVisibilityTest {
    @Test
    void readsExplicitRegionsFromAnyItemNamespace() {
        var regions = ArmorSkinVisibility.read(path -> {
            assertEquals("example:webcraft/armor/gear/helmet.json", path);
            return resource("""
                    {"hideSkin":["head","chest","head"]}
                    """);
        }, "example:gear/helmet");
        assertEquals("[\"head\",\"chest\"]", regions.toString());
    }

    @Test
    void leavesSkinVisibleWhenNoValidRegionsAreDeclared() {
        assertNull(ArmorSkinVisibility.read(path -> null, "example:helmet"));
        assertNull(ArmorSkinVisibility.read(path -> resource("{\"hideSkin\":[true]}"), "example:helmet"));
        assertNull(ArmorSkinVisibility.read(path -> resource("{\"hideSkin\":[\"eyes\"]}"), "example:helmet"));
        assertNull(ArmorSkinVisibility.read(path -> resource("["), "example:helmet"));
        assertEquals("[]", ArmorSkinVisibility.read(path -> resource("{\"hideSkin\":[]}"), "example:helmet").toString());
    }

    private static ByteArrayInputStream resource(String json) {
        return new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
    }
}
