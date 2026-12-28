//! The rules of the mod, the Rust side of `core/`. Nothing here knows Horizon: what a rule needs from the world comes
//! in as values and closures, as on the Java side. Both sides have to answer `scenarios/rules.txt` alike.

// The whole of the rules is ported; Horizon does not use all of them yet.
#![allow(dead_code)]

pub mod aim;
pub mod barrier;
pub mod charge;
pub mod edges;
pub mod hanging;
pub mod load;
pub mod rooms;
pub mod spin;
pub mod sweep;
pub mod torn;

#[cfg(test)]
mod scenarios;

/// Java's `Math.round`: a half goes up, also below zero.
fn round(value: f64) -> i64 {
    (value + 0.5).floor() as i64
}
