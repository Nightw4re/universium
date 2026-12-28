//! The request budget: it refills evenly and holds at most one second's worth.

/// What is left after `elapsed_nanos` and one request, and whether that request may pass.
pub fn acquire(per_second: i32, permits: f64, elapsed_nanos: i64) -> (f64, bool) {
    let permits = f64::min(
        f64::from(per_second),
        permits + elapsed_nanos as f64 * (f64::from(per_second) / 1_000_000_000.0),
    );
    if permits < 1.0 { (permits, false) } else { (permits - 1.0, true) }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn spends_and_refills() {
        assert_eq!(acquire(2, 2.0, 0), (1.0, true));
        assert_eq!(acquire(2, 0.0, 0), (0.0, false));
        assert_eq!(acquire(2, 0.0, 500_000_000), (0.0, true));
        assert_eq!(acquire(2, 0.0, 60_000_000_000), (1.0, true));
    }
}
