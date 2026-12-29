package com.universium.webcraft.essentials.attribution;

import com.universium.webcraft.essentials.wasm.EssentialsRules;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

final class AttributionMetadata {
    private static final int MAX_VALUES = 16;
    private static final List<LinkField> LINK_FIELDS = List.of(
            new LinkField("website", "displayURL"), new LinkField("website", "website"),
            new LinkField("download", "modUrl"), new LinkField("documentation", "documentationURL"),
            new LinkField("documentation", "docsURL"), new LinkField("source", "sourceURL"),
            new LinkField("source", "repository"), new LinkField("issues", "issueTrackerURL"),
            new LinkField("website", "contact.homepage"), new LinkField("documentation", "contact.docs"),
            new LinkField("source", "contact.sources"), new LinkField("issues", "contact.issues"));
    private static final List<LinkField> CONTACT_FIELDS = List.of(
            new LinkField("contact", "contactURL"), new LinkField("support", "supportURL"),
            new LinkField("email", "contactEmail"), new LinkField("email", "projectEmail"),
            new LinkField("contact", "contact"), new LinkField("email", "contact"),
            new LinkField("support", "contact.support"), new LinkField("email", "contact.email"));

    record Source(String kind, String entry, String field) {}

    record Value(String value, String scope, Source source) {}

    record Link(String kind, String value, String scope, Source source) {}

    record License(String declared, String status, List<Value> declarations) {}

    record Details(License license, String authorsStatus, List<Value> authors, List<Value> contributors,
                   List<Value> credits, List<Value> copyrightNotices, String contactsStatus,
                   List<Link> contacts, List<Link> projectLinks) {}

    private record LinkField(String kind, String field) {}
    private record DeclarationSource(String scope, Source source) {}

    private final Set<Value> licenses = new LinkedHashSet<>();
    private final List<Value> authors = new ArrayList<>();
    private final List<Value> contributors = new ArrayList<>();
    private final List<Value> credits = new ArrayList<>();
    private final List<Value> copyright = new ArrayList<>();
    private final List<Link> contacts = new ArrayList<>();
    private final List<Link> links = new ArrayList<>();

    void read(Function<String, Object> metadata, String kind, String entry, String scope) {
        add(licenses, metadata.apply("license"), scope, new Source(kind, entry, "license"));
        addIfMissing(authors, metadata, "authors", scope, kind, entry);
        addIfMissing(authors, metadata, "author", scope, kind, entry);
        addIfMissing(contributors, metadata, "contributors", scope, kind, entry);
        addIfMissing(credits, metadata, "credits", scope, kind, entry);
        addIfMissing(copyright, metadata, "copyright", scope, kind, entry);
        addIfMissing(copyright, metadata, "copyrightNotice", scope, kind, entry);
        addIfMissing(copyright, metadata, "copyrightNotices", scope, kind, entry);
        readLinks(contacts, CONTACT_FIELDS, metadata, scope, kind, entry);
        readLinks(links, LINK_FIELDS, metadata, scope, kind, entry);
    }

    private static void addIfMissing(List<Value> target, Function<String, Object> metadata, String field,
                                     String scope, String kind, String entry) {
        if (target.isEmpty()) {
            add(target, metadata.apply(field), scope, new Source(kind, entry, field));
        }
    }

    private static void add(Collection<Value> target, Object raw, String scope, Source source) {
        values(raw).forEach(value -> target.add(new Value(value, scope, source)));
    }

    private static List<String> values(Object raw) {
        var values = new ArrayList<String>();
        List<?> items = raw instanceof List<?> list ? list : raw == null ? List.of() : List.of(raw);
        for (Object item : items.subList(0, Math.min(MAX_VALUES, items.size()))) {
            if (item instanceof String text && EssentialsRules.value(text)) {
                values.add(text);
            }
        }
        return values;
    }

    private static void readLinks(List<Link> destination, List<LinkField> fields, Function<String, Object> metadata,
                                  String scope, String kind, String entry) {
        var existingKinds = destination.stream().map(Link::kind).toList();
        for (var field : fields) {
            if (existingKinds.contains(field.kind)) continue;
            boolean email = field.kind.equals("email");
            for (String value : values(metadata.apply(field.field))) {
                if (email ? EssentialsRules.projectEmail(value) : EssentialsRules.projectUrl(value)) {
                    var link = new Link(field.kind, value, scope, new Source(kind, entry, field.field));
                    if (destination.stream().noneMatch(previous -> previous.kind.equals(link.kind)
                            && previous.value.equals(link.value))) destination.add(link);
                }
            }
        }
    }

    License license(License artifactLicense, boolean ambiguousNotice) {
        var declarations = new LinkedHashSet<>(licenses);
        if (artifactLicense != null) declarations.addAll(artifactLicense.declarations);
        var said = new ArrayList<String>();
        for (var declaration : declarations) {
            said.add(new DeclarationSource(declaration.scope, declaration.source).toString());
            said.add(declaration.value);
        }
        return switch (EssentialsRules.license(said, ambiguousNotice)) {
            case 0 -> new License(null, "missing", List.of());
            case 1 -> new License(null, "ambiguous", List.of());
            case 2 -> new License(declarations.getFirst().value, "declared", List.copyOf(declarations));
            case 3 -> new License(null, "multiple", List.copyOf(declarations));
            default -> new License(null, "conflicting", List.copyOf(declarations));
        };
    }

    Details details(License artifactLicense, boolean ambiguousNotice) {
        return new Details(license(artifactLicense, ambiguousNotice), status(authors), List.copyOf(authors),
                List.copyOf(contributors), List.copyOf(credits), List.copyOf(copyright), status(contacts),
                List.copyOf(contacts), List.copyOf(links));
    }

    private static String status(List<?> values) {
        return values.isEmpty() ? "missing" : "declared";
    }
}
