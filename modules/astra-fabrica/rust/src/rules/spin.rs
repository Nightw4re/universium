//! The angle of a constant rotation, in turns, from the ticks since it started.

/// Ticks of getting up to speed and of slowing down.
pub const RAMP: i64 = 20;
/// No stop asked.
pub const RUNNING: i64 = -1;

/// The full turns it makes when told to stop after so many ticks. A stop on the way up waits for the speed.
fn turns(stop: i64, period: i64) -> i64 {
    (stop.max(RAMP) + period - 1).div_euclid(period)
}

/// The tick it starts to slow down at, when told to stop after so many.
pub fn brakes(stop: i64, period: i64) -> i64 {
    turns(stop, period) * period
}

/// The tick it stands at.
pub fn ends(stop: i64, period: i64) -> i64 {
    brakes(stop, period) + RAMP
}

/// The turns made after so many ticks, of so many ticks a turn; `stop` as asked, or `RUNNING`.
pub fn angle(ticks: f64, stop: i64, period: i64) -> f64 {
    let time = ticks.max(0.0);
    let ramp = RAMP as f64;
    let turn = period as f64;
    if stop != RUNNING && time > brakes(stop, period) as f64 {
        let left = (ends(stop, period) as f64 - time).max(0.0);
        return turns(stop, period) as f64 - left * left / (2.0 * ramp * turn);
    }
    if time < ramp { time * time / (2.0 * ramp * turn) } else { (time - ramp / 2.0) / turn }
}
