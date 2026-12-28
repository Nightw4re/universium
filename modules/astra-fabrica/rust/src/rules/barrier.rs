//! Where a shot meets the shield of an emitter. Shields that overlap are one: only the surface around both counts.

use std::collections::HashSet;

use super::edges::Cell;

/// A ball about the middle of an emitter.
#[derive(Clone, Copy)]
pub struct Ball {
    pub middle: [f64; 3],
    pub radius: f64,
}

impl Ball {
    fn holds(&self, at: [f64; 3]) -> bool {
        (0..3).map(|i| (at[i] - self.middle[i]) * (at[i] - self.middle[i])).sum::<f64>() <= self.radius * self.radius
    }
}

fn steps(from: [f64; 3], to: [f64; 3]) -> u32 {
    let length = (0..3).map(|i| (to[i] - from[i]) * (to[i] - from[i])).sum::<f64>().sqrt();
    ((length / 0.2).ceil() as u32).max(1)
}

fn point(from: [f64; 3], to: [f64; 3], along: f64) -> [f64; 3] {
    std::array::from_fn(|i| from[i] + (to[i] - from[i]) * along)
}

/// How far along a way it first enters a shape made of whole cubes. Going towards `emitter` is coming in, which
/// `stop_in` stops; going from it is stopped by `stop_out`.
pub fn entering(
    shape: &HashSet<Cell>,
    emitter: [f64; 3],
    from: [f64; 3],
    to: [f64; 3],
    stop_in: bool,
    stop_out: bool,
) -> Option<f64> {
    let cell = |at: [f64; 3]| Cell { x: at[0].floor() as i32, y: at[1].floor() as i32, z: at[2].floor() as i32 };
    let steps = steps(from, to);
    let mut inside = shape.contains(&cell(from));
    for i in 1..=steps {
        let at = point(from, to, f64::from(i) / f64::from(steps));
        let towards: f64 = (0..3).map(|axis| (to[axis] - from[axis]) * (emitter[axis] - at[axis])).sum();
        let now = shape.contains(&cell(at));
        if now && !inside && (if towards > 0.0 { stop_in } else { stop_out }) {
            return Some(f64::from(i - 1) / f64::from(steps));
        }
        inside = now;
    }
    None
}

/// How far along the way, from 0 to 1, it first crosses the surface of `own` where none of the `others` covers it.
pub fn crossing(
    own: Ball,
    others: &[Ball],
    from: [f64; 3],
    to: [f64; 3],
    stop_in: bool,
    stop_out: bool,
) -> Option<f64> {
    let steps = steps(from, to);
    let mut inside = own.holds(from);
    for i in 1..=steps {
        let along = f64::from(i) / f64::from(steps);
        let now = own.holds(point(from, to, along));
        if now == inside {
            continue;
        }
        // The point of the two that is outside this ball says whether another covers the surface here.
        let outside = point(from, to, if now { f64::from(i - 1) / f64::from(steps) } else { along });
        if (if now { stop_in } else { stop_out }) && !others.iter().any(|ball| ball.holds(outside)) {
            return Some(f64::from(i - 1) / f64::from(steps));
        }
        inside = now;
    }
    None
}
