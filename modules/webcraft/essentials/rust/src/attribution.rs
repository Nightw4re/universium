//! Which declared values, links and licenses are worth publishing.

use std::collections::{BTreeMap, BTreeSet};

use crate::text::is_blank;

const MAX_VALUE_LENGTH: usize = 16_384;

/// A declared value: not blank, not huge and without control characters other than line breaks and tabs.
pub fn value(text: &str) -> bool {
    !is_blank(text)
        && text.encode_utf16().count() <= MAX_VALUE_LENGTH
        && !text.chars().any(|c| c.is_control() && !matches!(c, '\n' | '\r' | '\t'))
}

/// A DNS name under a public suffix.
pub fn public_host(host: &str) -> bool {
    let labels: Vec<&str> = host.split('.').collect();
    let Some((top, rest)) = labels.split_last() else { return false };
    let label = |label: &&str| {
        let bytes = label.as_bytes();
        (1..=63).contains(&bytes.len())
            && bytes.iter().all(|b| b.is_ascii_alphanumeric() || *b == b'-')
            && bytes[0] != b'-'
            && bytes[bytes.len() - 1] != b'-'
    };
    let top = top.to_ascii_lowercase();
    let host = host.to_ascii_lowercase();
    !rest.is_empty()
        && rest.iter().all(label)
        && (2..=63).contains(&top.len())
        && top.bytes().all(|b| b.is_ascii_lowercase())
        && !matches!(top.as_str(), "local" | "localhost" | "internal" | "lan" | "home" | "corp" | "invalid" | "test" | "example" | "onion")
        && host != "localhost.localdomain"
        && host != "localdomain.localdomain"
}

/// A contact address at a public host.
pub fn project_email(value: &str) -> bool {
    value.split_once('@').is_some_and(|(user, host)| {
        (1..=64).contains(&user.len())
            && user.bytes().all(|b| b.is_ascii_alphanumeric() || b"_%+.-".contains(&b))
            && host.len() <= 253
            && public_host(host)
    })
}

/// A plain web address at a public host: no user, query, fragment or unusual port.
pub fn project_url(value: &str) -> bool {
    if value.encode_utf16().count() > 2_048 {
        return false;
    }
    let Some((scheme, rest)) = value.split_once("://") else { return false };
    if !scheme.eq_ignore_ascii_case("http") && !scheme.eq_ignore_ascii_case("https") {
        return false;
    }
    let (authority, path) = rest.split_at(rest.find('/').unwrap_or(rest.len()));
    let (host, port) = authority.split_once(':').unwrap_or((authority, ""));
    let port_allowed = port.is_empty() || (port.bytes().all(|b| b.is_ascii_digit()) && matches!(port.parse::<u32>(), Ok(80 | 443)));
    public_host(host) && port_allowed && plain_path(path)
}

/// The characters a URI path may hold; a query or fragment is not part of it.
fn plain_path(path: &str) -> bool {
    let mut characters = path.chars();
    while let Some(c) = characters.next() {
        let allowed = match c {
            '%' => (0..2).all(|_| characters.next().is_some_and(|c| c.is_ascii_hexdigit())),
            c if c.is_ascii() => c.is_ascii_alphanumeric() || "/-_.!~*'();:@&=+$,".contains(c),
            c => !c.is_control() && !c.is_whitespace(),
        };
        if !allowed {
            return false;
        }
    }
    true
}

#[derive(Debug, PartialEq)]
pub enum License {
    Missing,
    Ambiguous,
    Declared,
    Multiple,
    Conflicting,
}

/// `declarations` are (where it was said, what was said). Several texts agree when every place says all of them.
pub fn license(declarations: &[(&str, &str)], ambiguous_notice: bool) -> License {
    let texts: BTreeSet<&str> = declarations.iter().map(|d| d.1).collect();
    match texts.len() {
        0 if ambiguous_notice => License::Ambiguous,
        0 => License::Missing,
        1 => License::Declared,
        _ => {
            let mut places: BTreeMap<&str, BTreeSet<&str>> = BTreeMap::new();
            for (place, text) in declarations {
                places.entry(place).or_default().insert(text);
            }
            let said: BTreeSet<&BTreeSet<&str>> = places.values().collect();
            if said.len() == 1 { License::Multiple } else { License::Conflicting }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn links() {
        assert!(project_url("https://Example.org"));
        assert!(project_url("http://a.example.org:443/p%20a/ü;x"));
        for bad in ["ftp://a.org", "https://a.local", "https://a", "https://1.2.3.4", "https://u@a.org", "https://a.org?q",
                    "https://a.org/#f", "https://a.org:8080", "https://a.org/a b", "https://a.org/%2", "https://a.org/[x]"] {
            assert!(!project_url(bad), "{bad}");
        }
        assert!(project_email("team+x@example.org"));
        assert!(!project_email("team@localhost"));
        assert!(!project_email("te am@example.org"));
    }

    #[test]
    fn licenses() {
        assert_eq!(license(&[], true), License::Ambiguous);
        assert_eq!(license(&[("a", "MIT"), ("b", "MIT")], false), License::Declared);
        assert_eq!(license(&[("a", "MIT"), ("a", "GPL")], false), License::Multiple);
        assert_eq!(license(&[("a", "MIT"), ("b", "GPL")], false), License::Conflicting);
    }
}
