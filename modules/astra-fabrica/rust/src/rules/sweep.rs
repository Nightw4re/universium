//! The cells a block goes through when it turns about a hinge, seen along the axis. The hinge is in the middle of cell
//! (0, 0); a turn goes from the first coordinate towards the second.

/// Half of the side of the square that is swept.
const HALF: f64 = 0.35;
const EPSILON: f64 = 1.0e-6;
/// How far a corner may move between two looks.
const STEP: f64 = 0.05;

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
pub struct Cell {
    pub u: i32,
    pub w: i32,
}

/// Where a cell is after so many quarter turns.
pub fn turned(cell: Cell, quarters: i32) -> Cell {
    (0..quarters.rem_euclid(4)).fold(cell, |at, _| Cell { u: -at.w, w: at.u })
}

/// All cells the block of a cell passes through on the way, its first and last one among them.
pub fn path(from: Cell, quarters: i32) -> Vec<Cell> {
    let turn = f64::from(quarters) * std::f64::consts::PI / 2.0;
    let radius = (f64::from(from.u.abs()) + HALF).hypot(f64::from(from.w.abs()) + HALF);
    let looks = (turn.abs() * radius / STEP).ceil() as u32 + 1;
    let mut cells = Vec::new();
    for i in 0..=looks {
        look(from, turn * f64::from(i) / f64::from(looks), &mut cells);
    }
    cells
}

fn look(from: Cell, angle: f64, cells: &mut Vec<Cell>) {
    let (sin, cos) = angle.sin_cos();
    let u = f64::from(from.u) * cos - f64::from(from.w) * sin;
    let w = f64::from(from.u) * sin + f64::from(from.w) * cos;
    // The turned square reaches this far along both axes.
    let reach = HALF * (cos.abs() + sin.abs());
    let span = |middle: f64| (middle - reach + 0.5).floor() as i32..=(middle + reach + 0.5).floor() as i32;
    for i in span(u) {
        for j in span(w) {
            // Apart on an axis of the grid, or on one of the square's own?
            let du = f64::from(i) - u;
            let dw = f64::from(j) - w;
            let cell = 0.5 * (cos.abs() + sin.abs());
            let next = Cell { u: i, w: j };
            if du.abs() < 0.5 + reach - EPSILON
                && dw.abs() < 0.5 + reach - EPSILON
                && (du * cos + dw * sin).abs() < HALF + cell - EPSILON
                && (dw * cos - du * sin).abs() < HALF + cell - EPSILON
                && !cells.contains(&next)
            {
                cells.push(next);
            }
        }
    }
}
