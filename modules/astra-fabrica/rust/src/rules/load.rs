//! What a shield spends, in FE.

/// What a shot takes that hurts less by its blow than by what it brings.
pub const BURST: i64 = 500;
/// What a shot of no known harm takes.
pub const TRIFLE: i64 = 100;

/// The blocks of the surface of a ball.
pub fn surface(radius: f64) -> i64 {
    super::round(4.0 * std::f64::consts::PI * radius * radius)
}

/// A number of blocks held for a number of ticks.
pub fn passive(blocks: i64, ticks: i32, per_block: f64) -> i64 {
    (blocks as f64 * f64::from(ticks) * per_block).ceil() as i64
}

/// A fireball caught before it went off: it grows with the space its blast would have filled.
pub fn fireball(power: i32, per_block: f64) -> i64 {
    BURST + (per_block * f64::from(power) * f64::from(power) * f64::from(power)).ceil() as i64
}

pub fn bullet(damage: f64) -> i64 {
    (35.0 * damage).ceil() as i64
}

pub fn arrow(damage: f64) -> i64 {
    (150.0 * damage).ceil() as i64
}
