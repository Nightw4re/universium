package com.universium.webcraft.exporter;

import com.electronwill.nightconfig.core.CommentedConfig;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class ExportSectionCompatibilityTest {
    @Test
    void dropsTheRetiredSectionFromExistingConfigs() {
        var config = CommentedConfig.inMemory();
        config.set("sections", List.of("recipes", "licenses"));
        new ExportSettings().spec.correct(config);
        assertEquals(List.of("recipes"), config.get("sections"));
        assertThrows(IllegalArgumentException.class, () -> ExportSection.parse("licenses"));
    }
}
