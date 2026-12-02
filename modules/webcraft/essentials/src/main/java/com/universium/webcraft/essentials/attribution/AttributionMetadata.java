package com.universium.webcraft.essentials.attribution;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class AttributionMetadata {
    private static final int MAX_VALUE_LENGTH = 16_384;
    private static final int MAX_VALUES = 16;
    private static final Pattern DNS_NAME = Pattern.compile(
            "(?i)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}");
    private static final Set<String> PRIVATE_SUFFIXES = Set.of(
            "local", "localhost", "internal", "lan", "home", "corp", "invalid", "test", "example", "onion");
    private static final Pattern EMAIL = Pattern.compile("[a-zA-Z0-9_%+.-]{1,64}@[a-zA-Z0-9.-]{1,253}");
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
            if (item instanceof String text && !text.isBlank() && text.length() <= MAX_VALUE_LENGTH
                    && text.chars().noneMatch(character -> Character.isISOControl(character)
                    && character != '\n' && character != '\r' && character != '\t')) {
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
                if (email ? projectEmail(value) : projectUrl(value)) {
                    var link = new Link(field.kind, value, scope, new Source(kind, entry, field.field));
                    if (destination.stream().noneMatch(previous -> previous.kind.equals(link.kind)
                            && previous.value.equals(link.value))) destination.add(link);
                }
            }
        }
    }

    private static boolean projectEmail(String value) {
        return EMAIL.matcher(value).matches() && publicHost(value.substring(value.indexOf('@') + 1));
    }

    private static boolean projectUrl(String value) {
        if (value.length() > 2_048) return false;
        try {
            var uri = URI.create(value);
            return ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    && publicHost(uri.getHost()) && uri.getRawUserInfo() == null && uri.getRawQuery() == null
                    && uri.getRawFragment() == null && (uri.getPort() == -1 || uri.getPort() == 80 || uri.getPort() == 443);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static boolean publicHost(String host) {
        if (host == null || !DNS_NAME.matcher(host).matches()) return false;
        String lower = host.toLowerCase(Locale.ROOT);
        return !PRIVATE_SUFFIXES.contains(lower.substring(lower.lastIndexOf('.') + 1))
                && !lower.equals("localhost.localdomain") && !lower.equals("localdomain.localdomain");
    }

    License license(License artifactLicense, boolean ambiguousNotice) {
        var declarations = new LinkedHashSet<>(licenses);
        if (artifactLicense != null) declarations.addAll(artifactLicense.declarations);
        var texts = declarations.stream().map(Value::value).distinct().limit(2).toList();
        if (texts.isEmpty()) return new License(null, ambiguousNotice ? "ambiguous" : "missing", List.of());
        if (texts.size() > 1) {
            var sourceValues = declarations.stream().collect(Collectors.groupingBy(
                    value -> new DeclarationSource(value.scope, value.source),
                    Collectors.mapping(Value::value, Collectors.toSet())));
            boolean agree = sourceValues.values().stream().distinct().limit(2).count() == 1;
            return new License(null, agree ? "multiple" : "conflicting", List.copyOf(declarations));
        }
        return new License(texts.getFirst(), "declared", List.copyOf(declarations));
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
