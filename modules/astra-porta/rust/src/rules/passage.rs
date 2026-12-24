//! Going through a gate: detecting the crossing, carrying position and direction to the other gate, and finding
//! room there. Positions of entities are their feet, as in the game.

use super::geometry::{GateShape, Plane};

const EPSILON: f64 = 1.0e-4;
const MOST_CHECKS: usize = 4096;

pub type Vec3 = [f64; 3];

fn add(a: Vec3, b: Vec3) -> Vec3 {
    [a[0] + b[0], a[1] + b[1], a[2] + b[2]]
}

fn scale(a: Vec3, f: f64) -> Vec3 {
    [a[0] * f, a[1] * f, a[2] * f]
}

fn dot(a: Vec3, b: Vec3) -> f64 {
    a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
}

fn cross(a: Vec3, b: Vec3) -> Vec3 {
    [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]
}

fn u_of(plane: Plane, v: Vec3) -> f64 {
    if plane == Plane::Yz { v[2] } else { v[0] }
}

fn v_of(plane: Plane, v: Vec3) -> f64 {
    if plane == Plane::Xz { v[2] } else { v[1] }
}

fn w_of(plane: Plane, v: Vec3) -> f64 {
    match plane {
        Plane::Xy => v[2],
        Plane::Xz => v[1],
        Plane::Yz => v[0],
    }
}

pub fn vec(plane: Plane, u: f64, v: f64, w: f64) -> Vec3 {
    match plane {
        Plane::Xy => [u, v, w],
        Plane::Xz => [u, w, v],
        Plane::Yz => [w, v, u],
    }
}

/// Right, up and forward of a traveller going through a plane; forward is the normal times the sign.
pub struct Basis {
    pub right: Vec3,
    pub up: Vec3,
    pub forward: Vec3,
}

impl Basis {
    pub fn of(plane: Plane, sign: i32) -> Basis {
        let s = f64::from(sign);
        let forward = vec(plane, 0.0, 0.0, s);
        let up = if plane.vertical() { [0.0, 1.0, 0.0] } else { [0.0, 0.0, s.signum()] };
        Basis { right: cross(forward, up), up, forward }
    }

    /// A direction of this traveller, as seen after they came out in the other basis.
    pub fn carry(&self, direction: Vec3, to: &Basis) -> Vec3 {
        add(
            add(scale(to.right, dot(direction, self.right)), scale(to.up, dot(direction, self.up))),
            scale(to.forward, dot(direction, self.forward)),
        )
    }
}

/// The direction of travel along the normal and where the path met the plane, if it went through the opening.
pub fn crossing(gate: &GateShape, from: Vec3, to: Vec3) -> Option<(i32, Vec3)> {
    let middle = f64::from(gate.w) + 0.5;
    let (before, after) = (w_of(gate.plane, from) - middle, w_of(gate.plane, to) - middle);
    let sign = if before < 0.0 && after >= 0.0 {
        1
    } else if before > 0.0 && after <= 0.0 {
        -1
    } else {
        return None;
    };
    let point = add(from, scale(add(to, scale(from, -1.0)), before / (before - after)));
    gate.is_open(u_of(gate.plane, point).floor() as i32, v_of(gate.plane, point).floor() as i32)
        .then_some((sign, point))
}

/// Where an entity is in an opening: 0 to 1 from the left and from the bottom, as the traveller sees them.
#[derive(Clone, Copy)]
pub struct Relative {
    pub across: f64,
    pub up: f64,
}

/// The height counts from the feet in a vertical gate and from the middle of the body in a horizontal one.
pub fn relative(gate: &GateShape, basis: &Basis, feet: Vec3, height: f64) -> Relative {
    let at = if gate.plane.vertical() { feet } else { add(feet, [0.0, height / 2.0, 0.0]) };
    let fraction = |value: f64, min: i32, size: i32, direction: f64| {
        let part = ((value - f64::from(min)) / f64::from(size)).clamp(0.0, 1.0);
        if direction > 0.0 { part } else { 1.0 - part }
    };
    Relative {
        across: fraction(u_of(gate.plane, at), gate.u_min, gate.width, u_of(gate.plane, basis.right)),
        up: fraction(v_of(gate.plane, at), gate.v_min, gate.height, v_of(gate.plane, basis.up)),
    }
}

/// The feet position nearest to the relative one at which a body of that width and height is wholly within the
/// opening and `free` accepts it, on the side of the gate given by the sign.
pub fn exit(
    gate: &GateShape,
    sign: i32,
    relative: Relative,
    width: f64,
    height: f64,
    free: impl Fn(Vec3) -> bool,
) -> Option<Vec3> {
    let basis = Basis::of(gate.plane, sign);
    let plane = gate.plane;
    let half = width / 2.0;
    let v_below = if plane.vertical() { 0.0 } else { half };
    let v_above = if plane.vertical() { height } else { half };
    let ideal = |min: i32, size: i32, direction: f64, part: f64| {
        f64::from(min) + f64::from(size) * if direction > 0.0 { part } else { 1.0 - part }
    };
    let ideal_u = ideal(gate.u_min, gate.width, u_of(plane, basis.right), relative.across);
    let ideal_v = ideal(gate.v_min, gate.height, v_of(plane, basis.up), relative.up);
    let us = candidates(ideal_u, gate.u_min, gate.width, half, half);
    let vs = candidates(ideal_v, gate.v_min, gate.height, v_below, v_above);

    // Pairs by their distance from the ideal: for each u the next v that has not been tried.
    let score = |i: usize, j: usize| square(us[i] - ideal_u) + square(vs[j] - ideal_v);
    let mut next: Vec<(usize, usize)> = (0..us.len()).map(|i| (i, 0)).collect();
    let mut checks = 0;
    while checks < MOST_CHECKS {
        let best = (0..next.len()).min_by(|&a, &b| {
            score(next[a].0, next[a].1).total_cmp(&score(next[b].0, next[b].1))
        })?;
        let (i, j) = next[best];
        if j + 1 < vs.len() {
            next[best].1 = j + 1;
        } else {
            next.remove(best);
        }
        let (u, v) = (us[i], vs[j]);
        if !covers(gate, u - half, u + half, v - v_below, v + v_above) {
            continue;
        }
        checks += 1;
        let w = f64::from(gate.w);
        let behind = if plane.vertical() { half } else { height };
        let out = if sign > 0 {
            w + 1.0 + if plane.vertical() { half } else { 0.0 } + EPSILON
        } else {
            w - behind - EPSILON
        };
        let feet = vec(plane, u, v, out);
        if free(feet) {
            return Some(feet);
        }
    }
    None
}

fn candidates(ideal: f64, min: i32, size: i32, below: f64, above: f64) -> Vec<f64> {
    let mut out = vec![ideal];
    for k in min..min + size {
        let k = f64::from(k);
        out.extend([k + below + EPSILON, k + 1.0 - above - EPSILON, k + 0.5 + (below - above) / 2.0]);
    }
    out.sort_by(|a, b| square(a - ideal).total_cmp(&square(b - ideal)));
    out
}

fn square(a: f64) -> f64 {
    a * a
}

fn covers(gate: &GateShape, u_from: f64, u_to: f64, v_from: f64, v_to: f64) -> bool {
    let cells = |from: f64, to: f64| (from + EPSILON / 2.0).floor() as i32..=(to - EPSILON / 2.0).floor() as i32;
    cells(u_from, u_to).all(|u| cells(v_from, v_to).all(|v| gate.is_open(u, v)))
}
