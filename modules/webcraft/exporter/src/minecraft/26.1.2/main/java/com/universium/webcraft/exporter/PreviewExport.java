package com.universium.webcraft.exporter;

import com.google.common.hash.Hashing;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

final class PreviewExport implements AutoCloseable {
    private final Minecraft minecraft;
    private final ClientLevel level;
    private final HolderLookup.Provider registries;
    private final Set<ExportSection> sections;
    private final List<ItemStack> items;
    private final List<CatalogPreviewVariant> variants = new ArrayList<>();
    private final int catalogStart;
    private final JsonArray catalog = new JsonArray();
    private final JsonObject additionalItemPreviews = new JsonObject();
    private final JsonObject advancementPreviews = new JsonObject();
    private final CompletableFuture<List<AdvancementIcon>> advancementIcons;
    private final RecipeExport recipes;
    private final MachineRecipeExport machineRecipes;
    private final List<Phase> phases;
    private final Phase itemPhase;
    private final Map<String, JsonObject> listings = new HashMap<>();
    private final Set<String> exportedKeys = new HashSet<>();
    private InventoryIconRenderer renderer;
    private final Path output;
    private final Path gameDirectory;
    private final ExportArchive archive;
    private final StaticPreviewWriter staticPreviews;
    private final ExportDiagnostics diagnostics = new ExportDiagnostics();
    private Supplier<Iterator<ItemStack>> catalogSource;
    private Iterator<ItemStack> catalogItems;
    private Iterator<Identifier> additionalItems;
    private Iterator<AdvancementIcon> pendingAdvancementIcons;
    private Iterator<List<CatalogPreviewVariant>> villagerVariants;
    private int dyedIndex;
    private int processed;
    private int skipped;
    private boolean prepared;
    private boolean recipesCaptured;
    private boolean additionalItemPreviewsCaptured;
    private boolean advancementPreviewsCaptured;
    private boolean machineRecipesCaptured;
    private boolean armorCaptured;
    private ModernArmorDesign armor;
    private final CompletableFuture<ModernArmorDesign.TrimItems> trimItems;
    private boolean finishRequested;
    private int fullArchiveQueueChecks;

    PreviewExport(Minecraft minecraft, List<ItemStack> inventory, Supplier<Iterator<ItemStack>> catalogSource, Path output,
                  StaticPreviewWriter.Format staticFormat, Set<ExportSection> sections, boolean previewAtlas) {
        this.minecraft = minecraft;
        this.level = minecraft.level;
        this.registries = level.registryAccess();
        this.sections = Set.copyOf(sections);
        this.items = new ArrayList<>(inventory);
        this.catalogSource = catalogSource;
        this.catalogStart = catalogSource == null ? -1 : inventory.size();
        dyedIndex = catalogStart;
        prepared = catalogStart < 0;
        boolean exportRecipes = sections.contains(ExportSection.RECIPES);
        var server = minecraft.getSingleplayerServer();
        if (exportRecipes && server == null) throw new IllegalArgumentException("Recipe export requires a local world.");
        recipes = exportRecipes ? new RecipeExport(registries, SlotDisplayContext.fromLevel(level),
                server.submit(() -> List.copyOf(server.getRecipeManager().getRecipes()))) : null;
        this.output = output;
        staticPreviews = new StaticPreviewWriter(staticFormat);
        machineRecipes = exportRecipes ? MachineRecipeExport.start(diagnostics) : null;
        boolean exportPreviews = sections.contains(ExportSection.ITEMS);
        advancementPreviewsCaptured = !exportPreviews || catalogStart < 0;
        advancementIcons = advancementPreviewsCaptured ? null : loadAdvancementIcons(minecraft);
        itemPhase = exportPreviews ? Phase.PREVIEWS : Phase.TOOLTIPS;
        var selectedPhases = new ArrayList<Phase>();
        if (!prepared) selectedPhases.add(Phase.CATALOG);
        if (exportPreviews || sections.contains(ExportSection.TOOLTIPS)) selectedPhases.add(itemPhase);
        if (exportRecipes) selectedPhases.add(Phase.RECIPES);
        armorCaptured = !exportPreviews || catalogStart < 0;
        trimItems = armorCaptured ? null : ModernArmorDesign.trimItems(minecraft);
        additionalItemPreviewsCaptured = !exportPreviews || (!exportRecipes && armorCaptured);
        if (!additionalItemPreviewsCaptured) selectedPhases.add(Phase.ADDITIONAL_ITEM_PREVIEWS);
        if (!advancementPreviewsCaptured) selectedPhases.add(Phase.ADVANCEMENT_PREVIEWS);
        if (machineRecipes != null) selectedPhases.add(Phase.MACHINE_RECIPES);
        if (!armorCaptured) selectedPhases.add(Phase.ARMOR);
        selectedPhases.add(Phase.ARCHIVE);
        phases = List.copyOf(selectedPhases);
        gameDirectory = minecraft.gameDirectory.toPath();
        archive = new ExportArchive(output, previewAtlas && exportPreviews && staticPreviews.supportsWebp() ? staticPreviews : null);
    }

    boolean finished() throws IOException {
        return archive.finished();
    }

    boolean captureNext() throws IOException {
        if (minecraft.level != level) throw new IOException("The client world changed during preview export");
        if (finishRequested) return false;
        if (!archive.hasRoom(1)) {
            fullArchiveQueueChecks++;
            return false;
        }
        if (renderer == null && sections.contains(ExportSection.ITEMS)) {
            renderer = new InventoryIconRenderer(minecraft);
            return true;
        }
        if (!prepared) {
            prepareNext();
            return true;
        }
        if (processed < items.size() + variants.size()) {
            exportNextStack();
            return true;
        }
        if (recipes != null && !recipesCaptured) {
            if (!recipes.ready()) return false;
            recipesCaptured = !recipes.captureNext();
            return true;
        }
        if (!additionalItemPreviewsCaptured) {
            if (trimItems != null && !trimItems.isDone()) return false;
            captureAdditionalItemPreview();
            return true;
        }
        if (!advancementPreviewsCaptured) return captureAdvancementPreview();
        if (machineRecipes != null && !machineRecipesCaptured) {
            machineRecipesCaptured = !machineRecipes.captureNext();
            return true;
        }
        if (!armorCaptured) {
            if (armor == null) {
                armor = new ModernArmorDesign(minecraft, registries, archive, trimItems.join());
                return true;
            }
            armorCaptured = !armor.captureNext();
            return true;
        }
        archive.finish(this::writeDocuments);
        finishRequested = true;
        return false;
    }

    private void prepareNext() {
        if (catalogSource != null) {
            catalogItems = catalogSource.get();
            catalogSource = null;
        } else if (catalogItems != null) {
            if (catalogItems.hasNext()) {
                items.add(catalogItems.next());
            } else {
                catalogItems = null;
                villagerVariants = EasyVillagerVariants.batches(registries);
            }
        } else if (villagerVariants.hasNext()) {
            variants.addAll(villagerVariants.next());
        } else if (dyedIndex < items.size()) {
            variants.addAll(DyedItemVariants.collect(items.get(dyedIndex++)));
        } else {
            prepared = true;
        }
    }

    private void writeDocuments(ExportArchive.EntryWriter writer) throws IOException {
        writer.write("format.txt", "webcraft-previews-v1/1.21.1\n".getBytes(StandardCharsets.US_ASCII));
        if (sections.contains(ExportSection.LICENSES)) {
            ExportMetadata.writeModLicenses(writer, gameDirectory);
        }
        var metadata = ExportMetadata.read(gameDirectory);
        if (metadata != null) {
            writer.write("metadata.json", metadata.toString().getBytes(StandardCharsets.UTF_8));
        }
        if (catalogStart >= 0) {
            writer.write("catalog.json", catalog.toString().getBytes(StandardCharsets.UTF_8));
        }
        if (recipes != null) recipes.write(writer);
        if (!additionalItemPreviews.isEmpty()) {
            writer.write("catalog-data/recipe-item-previews.json", additionalItemPreviews.toString().getBytes(StandardCharsets.UTF_8));
        }
        if (!advancementPreviews.isEmpty()) {
            writer.write("catalog-data/advancement-previews.json", advancementPreviews.toString().getBytes(StandardCharsets.UTF_8));
        }
        if (machineRecipes != null) machineRecipes.write(writer);
        diagnostics.write(writer, sections, catalogStart >= 0, catalog.size(), machineRecipes != null && machineRecipes.available(),
                machineRecipes == null ? 0 : machineRecipes.skipped(), null);
    }

    private void captureAdditionalItemPreview() throws IOException {
        if (additionalItems == null) {
            var ids = new LinkedHashSet<Identifier>();
            if (recipes != null) recipes.ingredientItems().forEachRemaining(ids::add);
            if (!armorCaptured) {
                ModernArmorDesign.armorItems().forEachRemaining(ids::add);
                trimItems.join().ids().forEach(ids::add);
            }
            additionalItems = ids.iterator();
        }
        if (!additionalItems.hasNext()) {
            additionalItemPreviewsCaptured = true;
            return;
        }
        var id = additionalItems.next();
        String name = id.toString();
        var listing = listings.get(name);
        if (listing != null && listing.has("previewKey")) return;
        var stack = BuiltInRegistries.ITEM.getValue(id).getDefaultInstance();
        if (stack.isEmpty()) return;
        var entries = new StackEntries();
        String key = exportPreview(stack, entries, name, null);
        if (key == null) return;
        additionalItemPreviews.addProperty(name, key);
        if (!entries.work.isEmpty()) archive.submit(entries::writeAll);
    }

    private static CompletableFuture<List<AdvancementIcon>> loadAdvancementIcons(Minecraft minecraft) {
        var server = minecraft.getSingleplayerServer();
        if (server != null) {
            return server.submit(() -> advancementIcons(server.getAdvancements().tree().nodes()));
        }
        var connection = minecraft.getConnection();
        return CompletableFuture.completedFuture(connection == null ? List.of()
                : advancementIcons(connection.getAdvancements().getTree().nodes()));
    }

    static List<AdvancementIcon> advancementIcons(Collection<AdvancementNode> nodes) {
        var icons = new ArrayList<AdvancementIcon>();
        for (var node : nodes) {
            var holder = node.holder();
            var display = holder.value().display().orElse(null);
            if (display != null && !display.isHidden()
                    && !holder.id().getPath().startsWith("recipes/")) {
                icons.add(new AdvancementIcon(holder.id(), display.getIcon().create()));
            }
        }
        return List.copyOf(icons);
    }

    private boolean captureAdvancementPreview() throws IOException {
        if (pendingAdvancementIcons == null) {
            if (!advancementIcons.isDone()) return false;
            pendingAdvancementIcons = advancementIcons.join().iterator();
        }
        if (!pendingAdvancementIcons.hasNext()) {
            advancementPreviewsCaptured = true;
            return true;
        }
        var icon = pendingAdvancementIcons.next();
        var entries = new StackEntries();
        String id = icon.id().toString();
        String key = exportPreview(icon.stack(), entries, id, null);
        if (key != null) advancementPreviews.addProperty(id, key);
        if (!entries.work.isEmpty()) archive.submit(entries::writeAll);
        return true;
    }

    record AdvancementIcon(Identifier id, ItemStack stack) {}

    private void exportNextStack() throws IOException {
        var entries = new StackEntries();
        exportNextStack(entries);
        if (!entries.work.isEmpty()) archive.submit(entries::writeAll);
    }

    private void exportNextStack(StackEntries entries) throws IOException {
        int index = processed++;
        if (index >= items.size()) {
            exportVariant(variants.get(index - items.size()), entries);
            return;
        }
        ItemStack stack = items.get(index);
        String id = catalogStart >= 0 && index >= catalogStart ? BuiltInRegistries.ITEM.getKey(stack.getItem()).toString() : null;
        boolean exportPreviews = sections.contains(ExportSection.ITEMS);
        String key = exportPreviews ? exportPreview(stack, entries, id, null) : null;
        if (id != null) {
            JsonObject listing = new JsonObject();
            listing.addProperty("id", id);
            try {
                listing.addProperty("name", stack.getHoverName().getString());
                if (exportPreviews) {
                }
            } catch (RuntimeException exception) {
                listing.addProperty("name", id);
            }
            if (exportPreviews) ItemBarExport.addTo(listing, stack);
            if (key != null) {
                listing.addProperty("previewKey", key);
            }
            if (CatalogItemDataExport.write(minecraft, registries, stack, null, sections, entries)) {
                listing.addProperty("hasPublicData", true);
            }
            catalog.add(listing);
            listings.put(id, listing);
        }
    }

    private void exportVariant(CatalogPreviewVariant variant, StackEntries entries) throws IOException {
        String id = BuiltInRegistries.ITEM.getKey(variant.stack().getItem()).toString();
        var listing = listings.get(id);
        if (listing == null) {
            return;
        }
        boolean exportPreviews = sections.contains(ExportSection.ITEMS);
        String key = exportPreviews ? exportPreview(variant.stack(), entries, id, variant.id()) : null;
        boolean hasPublicData = CatalogItemDataExport.write(minecraft, registries, variant.stack(), variant.id(), sections, entries);
        if (key == null && !hasPublicData) {
            return;
        }
        if (!listing.has("variants")) {
            listing.add("variants", new JsonArray());
        }
        var row = new JsonObject();
        row.addProperty("id", variant.id());
        if (exportPreviews) ItemBarExport.addTo(row, variant.stack());
        if (key != null) row.addProperty("previewKey", key);
        var options = new JsonArray();
        for (var option : variant.options()) {
            var entry = new JsonObject();
            entry.addProperty("axis", option.axis());
            entry.addProperty("value", option.value());
            entry.addProperty("label", option.label());
            options.add(entry);
        }
        row.add("options", options);
        listing.getAsJsonArray("variants").add(row);
    }

    private String exportPreview(ItemStack stack, StackEntries entries, String item, String variant) {
        String key;
        PngPixels image;
        try {
            key = Hashing.sha256().hashString(ItemStack.CODEC
                    .encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack)
                    .getOrThrow().toString(), StandardCharsets.UTF_8).toString();
            if (exportedKeys.contains(key)) return key;
            image = renderer.render(stack);
        } catch (RuntimeException exception) {
            skipped++;
            diagnostics.skippedItem(item, variant, "render_failed");
            return null;
        }
        if (image == null) {
            skipped++;
            diagnostics.skippedItem(item, variant, "empty_render");
            return null;
        }
        entries.work.add(archive.preparePreview(staticPreviews, key, image, false));
        exportedKeys.add(key);
        return key;
    }

    Progress progress() {
        var phase = phase();
        String detail = switch (phase) {
            case PREVIEWS, TOOLTIPS -> processed + " / " + (items.size() + variants.size()) + " stacks processed";
            case RECIPES -> recipes.progress();
            case MACHINE_RECIPES -> machineRecipes.progress();
            default -> "";
        };
        return new Progress(phases, phase, detail);
    }

    Phase phase() {
        if (!prepared) return Phase.CATALOG;
        if (processed < items.size() + variants.size()) return itemPhase;
        if (recipes != null && !recipesCaptured) return Phase.RECIPES;
        if (!additionalItemPreviewsCaptured) return Phase.ADDITIONAL_ITEM_PREVIEWS;
        if (!advancementPreviewsCaptured) return Phase.ADVANCEMENT_PREVIEWS;
        if (machineRecipes != null && !machineRecipesCaptured) return Phase.MACHINE_RECIPES;
        if (!armorCaptured) return Phase.ARMOR;
        return Phase.ARCHIVE;
    }

    int fullArchiveQueueChecks() {
        return fullArchiveQueueChecks;
    }

    long archiveActiveNanos() {
        return archive.activeNanos();
    }



    enum Phase {
        CATALOG("Prepare item catalog"),
        PREVIEWS("Render item previews"),
        TOOLTIPS("Capture item tooltips"),
        RECIPES("Read world recipes"),
        ADDITIONAL_ITEM_PREVIEWS("Render additional item previews"),
        ADVANCEMENT_PREVIEWS("Render advancement icons"),
        MACHINE_RECIPES("Read machine recipes"),
        ARMOR("Capture armor designs"),
        ARCHIVE("Write and save archive");

        final String label;

        Phase(String label) {
            this.label = label;
        }
    }

    record Progress(List<Phase> phases, Phase current, String detail) {
        int step() {
            return phases.indexOf(current) + 1;
        }
    }

    String result() {
        int missing = diagnostics.missingImages();
        if (missing > 0) {
            return "Saved " + output.getFileName() + " with " + missing + " missing images. See " + ExportDiagnostics.FILE + ".";
        }
        if (recipes != null && (machineRecipes == null || !machineRecipes.available())) {
            return "Saved " + output.getFileName() + ". Recipe viewer data unavailable. See " + ExportDiagnostics.FILE + ".";
        }
        if (machineRecipes != null && machineRecipes.skipped() > 0) {
            return "Saved " + output.getFileName() + " with " + machineRecipes.skipped()
                    + " machine recipes skipped. See " + ExportDiagnostics.FILE + ".";
        }
        if (!sections.contains(ExportSection.ITEMS)) return "Saved webcraft-exports/" + output.getFileName();
        return "Saved " + exportedKeys.size() + " previews (" + skipped + " skipped) to webcraft-exports/" + output.getFileName();
    }

    @Override
    public void close() {
        archive.close();
        if (renderer != null) renderer.close();
    }

    private static final class StackEntries implements ExportArchive.EntryWriter {
        private final List<ExportArchive.Work> work = new ArrayList<>(3);

        @Override
        public void write(String name, byte[] bytes) {
            work.add(writer -> writer.write(name, bytes));
        }

        private void writeAll(ExportArchive.EntryWriter writer) throws IOException {
            for (var entry : work) entry.write(writer);
        }
    }
}
