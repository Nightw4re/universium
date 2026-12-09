package com.universium.webcraft.exporter;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

final class ExportSettings {
    static final String FILE_NAME = "webcraft-export.toml";
    private static final List<String> SECTION_IDS = Arrays.stream(ExportSection.values()).map(ExportSection::id).toList();

    final ModConfigSpec spec;
    private final ModConfigSpec.ConfigValue<List<? extends String>> sections;
    private final ModConfigSpec.BooleanValue previewAtlas;
    private final ModConfigSpec.BooleanValue experimentalBackgroundBoost;

    ExportSettings() {
        var builder = new ModConfigSpec.Builder();
        var defaults = List.of(ExportSection.ITEMS.id(), ExportSection.RECIPES.id(),
                ExportSection.TOOLTIPS.id());
        sections = builder.comment("Data sections to export from this client instance.",
                        "Available sections: " + String.join(", ", SECTION_IDS))
                .defineListAllowEmpty("sections", defaults, () -> ExportSection.ITEMS.id(),
                        value -> value instanceof String id && ExportSection.byId(id) != null);
        previewAtlas = builder.comment("Pack static item previews into lossless WebP atlases in WebP exports.")
                .define("previewAtlas", false);
        experimentalBackgroundBoost = builder.comment("Allow longer capture batches in automatic background exports.")
                .define("experimentalBackgroundBoost", false);
        spec = builder.build();
    }

    EnumSet<ExportSection> sections() {
        var selected = EnumSet.noneOf(ExportSection.class);
        for (String id : sections.get()) {
            selected.add(ExportSection.byId(id));
        }
        return selected;
    }

    void saveSections(Set<ExportSection> selected) {
        sections.set(selected.stream().sorted().map(ExportSection::id).toList());
        sections.save();
    }

    boolean previewAtlas() {
        return previewAtlas.get();
    }

    boolean experimentalBackgroundBoost() {
        return experimentalBackgroundBoost.get();
    }
}
