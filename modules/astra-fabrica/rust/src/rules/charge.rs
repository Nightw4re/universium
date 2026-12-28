//! The charge of an energy shield: what it can take in before it goes down, and how fast it fills again.

const LOW_BLUE: i32 = 0x58C4FF;
const LOW: f64 = 0.2;

/// Light blue when full, white under a fifth, the shades between them, as 0xRRGGBB.
pub fn tint(charge: i64, capacity: i64) -> i32 {
    let full = if capacity <= 0 { 0.0 } else { charge as f64 / capacity as f64 };
    let blue = ((full - LOW) / (1.0 - LOW)).clamp(0.0, 1.0);
    [16, 8, 0].iter().fold(0, |tint, shift| {
        let part = LOW_BLUE >> shift & 0xFF;
        tint | (super::round(255.0 + f64::from(part - 255) * blue) as i32) << shift
    })
}

/// A base value and what a number of cards add to it.
pub fn raised(base: i64, per_card: i64, cards: i32) -> i64 {
    base + per_card * i64::from(cards)
}

/// What goes into a charge this tick.
pub fn filled(charge: i64, capacity: i64, rate: i64, energy: i64, reserve: i64) -> i64 {
    rate.min(capacity - charge).min(energy - reserve).max(0)
}
