//! Who crosses the ball a shield makes around a ship.

/// Whether a step from `last` to `now` goes through the ball, `inwards` and `outwards` saying which ways count. A jump
/// that long is a teleport, not a walk.
pub fn crossed(last: [f64; 3], now: [f64; 3], middle: [f64; 3], radius: f64, inwards: bool, outwards: bool) -> bool {
    let square = |a: [f64; 3], b: [f64; 3]| (0..3).map(|i| (a[i] - b[i]) * (a[i] - b[i])).sum::<f64>();
    if square(last, now) > 64.0 {
        return false;
    }
    let was = square(last, middle) < radius * radius;
    let is = square(now, middle) < radius * radius;
    was != is && if is { inwards } else { outwards }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn crossing_counts_only_the_ways_asked_and_no_teleports() {
        let middle = [0.0; 3];
        assert!(crossed([6.0, 0.0, 0.0], [3.0, 0.0, 0.0], middle, 5.0, true, false));
        assert!(!crossed([3.0, 0.0, 0.0], [6.0, 0.0, 0.0], middle, 5.0, true, false));
        assert!(!crossed([20.0, 0.0, 0.0], [3.0, 0.0, 0.0], middle, 5.0, true, true));
    }
}
