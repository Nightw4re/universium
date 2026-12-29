//! Text as published by packs and mods.

/// Space as Java's `Character.isWhitespace` sees it: the no-break spaces are not.
fn is_space(c: char) -> bool {
    matches!(c, '\u{9}'..='\u{d}' | '\u{1c}'..='\u{1f}')
        || (c.is_whitespace() && !matches!(c, '\u{85}' | '\u{a0}' | '\u{2007}' | '\u{202f}'))
}

pub fn is_blank(value: &str) -> bool {
    value.chars().all(is_space)
}

/// A modpack name or version without surrounding space; `None` for nothing and for the placeholders packs ship.
pub fn identity(value: &str) -> Option<&str> {
    let value = value.trim_matches(is_space);
    (!value.is_empty() && !value.eq_ignore_ascii_case("CHANGE_ME") && value != "??").then_some(value)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn identities() {
        assert_eq!(identity("  Pack 1 "), Some("Pack 1"));
        assert_eq!(identity("\u{a0}x"), Some("\u{a0}x"));
        for placeholder in ["", "  ", "change_me", " ?? "] {
            assert_eq!(identity(placeholder), None);
        }
    }
}
