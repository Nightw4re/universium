//! The colours a portal surface comes in: that of water, and the dyes.

pub const COLORS: [(&str, u32); 17] = [
    ("water", 0xFF3F76E4),
    ("white", 0xFFF9FFFE),
    ("orange", 0xFFF9801D),
    ("magenta", 0xFFC74EBD),
    ("light_blue", 0xFF3AB3DA),
    ("yellow", 0xFFFED83D),
    ("lime", 0xFF80C71F),
    ("pink", 0xFFF38BAA),
    ("gray", 0xFF474F52),
    ("light_gray", 0xFF9D9D97),
    ("cyan", 0xFF169C9C),
    ("purple", 0xFF8932B8),
    ("blue", 0xFF3C44AA),
    ("brown", 0xFF835432),
    ("green", 0xFF5E7C16),
    ("red", 0xFFB02E26),
    ("black", 0xFF1D1D21),
];

/// The place of a colour in the list; water for a name that is not there.
pub fn index(name: &str) -> usize {
    COLORS.iter().position(|(known, _)| *known == name).unwrap_or(0)
}

/// Its name, in the game's own words where it has them.
pub fn word(color: usize) -> crate::words::Msg {
    match COLORS[color].0 {
        "water" => crate::words::WATER.msg(),
        name => crate::words::Msg::Theirs(format!("color.minecraft.{name}"), name.to_string()),
    }
}
