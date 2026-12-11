package com.universium.webcraft.essentials.attribution;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

final class AttributionDocuments {
    static final String FORGE_TOML = "META-INF/mods.toml";
    private static final int MAX_TOML_BYTES = 64 * 1024;
    private static final int MAX_NOTICE_BYTES = 256 * 1024;
    private static final int MAX_DOCUMENTS = 24;
    private static final int MAX_ENTRIES = 4_096;
    private static final Pattern SAFE_PATH = Pattern.compile("[a-zA-Z0-9._/-]{1,240}");
    private static final Pattern DOCUMENT_NAME = Pattern.compile(
            "(?:(?:assets?|artwork)[-_.])?(license|licence|copying|notice|attribution|copyright|exceptions?|additional[-_]terms|terms|restrictions?|third[-_]party[-_]licenses?)"
                    + "(?:[-_][a-z0-9_-]+(?:\\.[0-9]+)*)?(?:\\.(?:txt|md|rst|license))?");
    private static final Pattern ASSET_NAME = Pattern.compile("(?:^|[-_.])(?:assets?|artwork)(?:[-_.]|$)");

    record Document(String kind, String scope, String modId, String association,
                    AttributionMetadata.Source source, String text) {}

    record Issue(String code, String entry) {}

    record ForgeMetadata(Config artifact, Map<String, Config> mods) {
        static final ForgeMetadata EMPTY = new ForgeMetadata(null, Map.of());
    }

    @FunctionalInterface
    interface EntryReader {
        InputStream open(String entry) throws IOException;
    }

    static final class Budget {
        private long remaining = 16L * 1024 * 1024;
        private long nestedRemaining = 32L * 1024 * 1024;

        private boolean reserve(long size) {
            if (size > remaining) return false;
            remaining -= size;
            return true;
        }

        boolean reserveNested(long size) {
            if (size > nestedRemaining) return false;
            nestedRemaining -= size;
            return true;
        }
    }

    private record Candidate(Path path, String entry, String kind, String scope, String modId) {}

    private final Path root;
    private final Set<String> modIds;
    private final Budget budget;
    private final EntryReader reader;
    private final List<Issue> issues = new ArrayList<>();

    AttributionDocuments(Path root, Set<String> modIds, Budget budget, EntryReader reader) {
        this.root = root;
        this.modIds = modIds;
        this.budget = budget;
        this.reader = reader;
    }

    ForgeMetadata readForgeMetadata() {
        if (root == null) return ForgeMetadata.EMPTY;
        var path = root.resolve(FORGE_TOML);
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) return ForgeMetadata.EMPTY;
        try {
            var raw = readText(path, MAX_TOML_BYTES, FORGE_TOML);
            if (raw == null) return ForgeMetadata.EMPTY;
            var config = new TomlParser().parse(new StringReader(raw));
            if (!(config.get("mods") instanceof List<?> entries)) return ForgeMetadata.EMPTY;
            var matched = new HashMap<String, Config>();
            var duplicates = new HashSet<String>();
            for (Object entry : entries) {
                if (entry instanceof Config mod && mod.get("modId") instanceof String id && modIds.contains(id)) {
                    if (matched.putIfAbsent(id, mod) != null) duplicates.add(id);
                }
            }
            if (!duplicates.isEmpty()) {
                duplicates.forEach(matched::remove);
                issues.add(new Issue("duplicate_mod_metadata", FORGE_TOML));
            }
            // A legacy file-wide value can apply only if the legacy descriptor names the same set of mods.
            Config artifact = matched.keySet().equals(modIds) && entries.size() == modIds.size() ? config : null;
            return new ForgeMetadata(artifact, Map.copyOf(matched));
        } catch (IOException | RuntimeException | StackOverflowError exception) {
            issues.add(new Issue("unreadable_metadata", FORGE_TOML));
            return ForgeMetadata.EMPTY;
        }
    }

    List<Document> readNotices() {
        if (root == null) return List.of();
        var candidates = new ArrayList<Candidate>();
        collect(candidates, "", 1, null);
        collect(candidates, "META-INF", 1, null);
        collect(candidates, "META-INF/licenses", 3, null);
        collect(candidates, "assets", 1, null);
        for (String id : modIds.stream().sorted().toList()) {
            if (id.matches("[a-z0-9_-]+")) collect(candidates, "assets/" + id, 5, id);
        }
        candidates.sort(Comparator.comparing(Candidate::entry));
        var documents = new ArrayList<Document>();
        if (candidates.size() > MAX_DOCUMENTS) issues.add(new Issue("document_limit", null));
        for (var candidate : candidates.subList(0, Math.min(MAX_DOCUMENTS, candidates.size()))) {
            try {
                String text = readText(candidate.path, MAX_NOTICE_BYTES, candidate.entry);
                if (text == null) continue;
                documents.add(new Document(candidate.kind, candidate.scope, candidate.modId,
                        candidate.modId == null ? "ambiguous" : "associated",
                        new AttributionMetadata.Source("jar_entry", candidate.entry, null), text));
            } catch (IOException | RuntimeException exception) {
                issues.add(new Issue("unreadable_document", candidate.entry));
            }
        }
        return List.copyOf(documents);
    }

    List<Issue> issues() {
        return List.copyOf(issues);
    }

    private void collect(List<Candidate> destination, String directory, int depth, String assetMod) {
        Path base = directory.isEmpty() ? root : root.resolve(directory);
        if (!Files.isDirectory(base, LinkOption.NOFOLLOW_LINKS)) return;
        try (var entries = Files.walk(base, depth)) {
            var paths = entries.limit(MAX_ENTRIES + 1).toList();
            if (paths.size() > MAX_ENTRIES) {
                issues.add(new Issue("entry_limit", directory.isEmpty() ? null : directory));
                return;
            }
            for (Path path : paths) {
                if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) continue;
                String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                var match = DOCUMENT_NAME.matcher(name);
                if (!match.matches()) continue;
                String entry = root.relativize(path).toString().replace('\\', '/');
                if (!SAFE_PATH.matcher(entry).matches()) continue;
                String modId = assetMod;
                var segments = entry.split("/");
                if (directory.equals("META-INF/licenses") && segments.length >= 4
                        && modIds.contains(segments[2])) modId = segments[2];
                String scope = entry.startsWith("assets/") || ASSET_NAME.matcher(name).find() ? "assets"
                        : modId != null ? "mod" : "artifact";
                String kind = switch (match.group(1)) {
                    case "licence" -> "license";
                    case "additional_terms" -> "additional-terms";
                    case "third-party-license", "third-party-licenses", "third_party_license", "third_party_licenses" -> "notice";
                    default -> match.group(1);
                };
                destination.add(new Candidate(path, entry, kind, scope, modId));
            }
        } catch (IOException | RuntimeException exception) {
            issues.add(new Issue("unreadable_directory", directory.isEmpty() ? null : directory));
        }
    }

    private String readText(Path path, int limit, String entry) throws IOException {
        long size = Files.size(path);
        if (size > limit) {
            issues.add(new Issue("oversized_entry", entry));
            return null;
        }
        // Check the declared size before opening the entry, and allow one extra byte to detect a mismatch.
        if (!budget.reserve(size + 1)) {
            issues.add(new Issue("byte_limit", entry));
            return null;
        }
        try (var input = reader.open(entry)) {
            byte[] bytes = input.readNBytes((int) size + 1);
            if (bytes.length != size) {
                issues.add(new Issue("entry_size_mismatch", entry));
                return null;
            }
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            if (text.isBlank() || text.chars().anyMatch(character -> Character.isISOControl(character)
                    && character != '\n' && character != '\r' && character != '\t' && character != '\f')) {
                issues.add(new Issue("invalid_text", entry));
                return null;
            }
            return text;
        }
    }
}
