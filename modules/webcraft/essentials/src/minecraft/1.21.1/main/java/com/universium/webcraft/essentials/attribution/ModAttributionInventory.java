package com.universium.webcraft.essentials.attribution;

import com.universium.webcraft.distribution.ModDistributionIndex;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.locating.IModFile;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

final class ModAttributionInventory {
    private static final String LOADER = "loader_metadata";
    private static final String NEOFORGE_TOML = "META-INF/neoforge.mods.toml";
    private static final AttributionMetadata.Source IDENTITY = new AttributionMetadata.Source(LOADER, null, null);

    record Mod(String modId, String displayName, String version, String kind, String artifactId,
               AttributionMetadata.Source identitySource, AttributionMetadata.Details metadata,
               String assetLicenseStatus, ModDistributionIndex.Identity distribution) {}

    record Artifact(String artifactId, List<String> modIds, boolean bundled, String parentArtifactId,
                    AttributionMetadata.Details metadata, List<AttributionDocuments.Document> documents,
                    List<AttributionDocuments.Issue> issues) {}

    record Snapshot(int schemaVersion, String generatedAt, List<Mod> mods, List<Artifact> artifacts,
                    ModpackAttribution.Attribution modpack) {}

    private ModAttributionInventory() {}

    static Snapshot capture(Path instance) {
        return capture(ModList.get().getMods(), instance);
    }

    static Snapshot capture(List<IModInfo> loaded, Path instance) {
        var groups = new LinkedHashMap<IModFile, List<IModInfo>>();
        loaded.stream().sorted(Comparator.comparing(IModInfo::getModId)).forEach(mod ->
                groups.computeIfAbsent(mod.getOwningFile().getFile(), file -> new ArrayList<>()).add(mod));
        var ids = new IdentityHashMap<IModFile, String>();
        groups.forEach((file, mods) -> ids.put(file, "mod:" + mods.getFirst().getModId()));
        var budget = new AttributionDocuments.Budget();
        var artifacts = new ArrayList<Artifact>();
        var mods = new ArrayList<Mod>();
        var distribution = ModDistributionIndex.read(instance, instance);
        groups.forEach((file, members) ->
                artifacts.add(captureArtifact(file, ids, members, budget, mods, distribution)));
        mods.sort(Comparator.comparing(Mod::modId));
        var modpack = new ModpackAttribution(instance).readAttribution();
        return new Snapshot(1, Instant.now().toString(), List.copyOf(mods), List.copyOf(artifacts), modpack);
    }

    private static Artifact captureArtifact(IModFile file, IdentityHashMap<IModFile, String> ids, List<IModInfo> members,
                                            AttributionDocuments.Budget budget, List<Mod> mods, ModDistributionIndex distribution) {
        var artifactId = ids.get(file);
        var modIds = members.stream().map(IModInfo::getModId).toList();
        var parent = file.getDiscoveryAttributes().parent();
        var identity = parent == null ? distribution.identify(file.getFilePath()) : null;
        var fileInfo = members.getFirst().getOwningFile();
        var metadata = new AttributionMetadata();
        var issues = new ArrayList<AttributionDocuments.Issue>();
        readLoader(metadata, field -> field.equals("license") ? fileInfo.getLicense()
                : fileInfo.getConfig().getConfigElement(field.split("\\.")).orElse(null), "artifact_metadata", issues);

        var forge = AttributionDocuments.ForgeMetadata.EMPTY;
        List<AttributionDocuments.Document> notices = List.of();
        try (var archive = AttributionArchive.open(file)) {
            var documents = new AttributionDocuments(file.getSecureJar().getRootPath(), Set.copyOf(modIds), budget,
                    entry -> archive.openEntry(entry, budget));
            forge = documents.readForgeMetadata();
            notices = documents.readNotices();
            issues.addAll(documents.issues());
        } catch (IOException | RuntimeException exception) {
            issues.add(new AttributionDocuments.Issue("unreadable_artifact", null));
        }
        if (forge.artifact() != null) {
            metadata.read(forge.artifact()::get, "jar_entry", AttributionDocuments.FORGE_TOML, "artifact_metadata");
        }

        boolean ambiguousLicense = notices.stream().anyMatch(document -> document.scope().equals("artifact")
                && (document.kind().equals("license") || document.kind().equals("copying")));
        var artifactMetadata = metadata.details(null, ambiguousLicense);
        for (var member : members) {
            String id = member.getModId();
            var details = new AttributionMetadata();
            readLoader(details, field -> member.getConfig().getConfigElement(field.split("\\.")).orElse(null),
                    "mod_metadata", issues);
            var fallback = forge.mods().get(id);
            if (fallback != null) {
                details.read(fallback::get, "jar_entry", AttributionDocuments.FORGE_TOML, "mod_metadata");
            }
            boolean assetNotice = notices.stream().anyMatch(doc -> id.equals(doc.modId()) && doc.scope().equals("assets"));
            String kind = switch (id) {
                case "minecraft" -> "minecraft";
                case "neoforge", "fabricloader", "forge" -> "loader";
                default -> parent == null ? "mod" : "bundled_mod";
            };
            mods.add(new Mod(id, member.getDisplayName(), member.getVersion().toString(), kind, artifactId, IDENTITY,
                    details.details(artifactMetadata.license(), ambiguousLicense),
                    assetNotice ? "notice_found" : "unknown", identity));
        }
        return new Artifact(artifactId, modIds, parent != null, ids.get(parent), artifactMetadata,
                notices, List.copyOf(issues));
    }

    private static void readLoader(AttributionMetadata metadata, Function<String, Object> values, String scope,
                                   List<AttributionDocuments.Issue> issues) {
        metadata.read(field -> {
            try {
                return values.apply(field);
            } catch (RuntimeException exception) {
                issues.add(new AttributionDocuments.Issue("unreadable_loader_field", NEOFORGE_TOML));
                return null;
            }
        }, LOADER, null, scope);
    }
}
