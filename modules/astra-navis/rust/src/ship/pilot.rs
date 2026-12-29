//! The autopilot: what to order each tick. The world is the caller's, which says what of it is solid; water and lava
//! count, as a ship sets down on them, not on the bed below.

use std::f64::consts::TAU;

use super::{Input, Pose6};

pub const HOLD: u32 = 0;
/// To a caller, then down beside them.
pub const COME: u32 = 1;
pub const LAND: u32 = 2;
/// Braking to a standstill; `World::brake` takes the speed off, this gives no orders.
pub const STOP: u32 = 3;

/// The numbers a pilot is made of, in the order of its fields.
pub const NUMBERS: usize = 11;

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Pilot {
    pub mode: u32,
    height: f64,
    heading: f64,
    speed: f64,
    target: [f64; 2],
    /// The pilot's keys have all been up, so that the next press is meant to take over.
    released: bool,
    still: u32,
    /// The height that cleared what was last seen ahead, how far it has flown, and how far it keeps that height.
    over: f64,
    flown: f64,
    until: f64,
}

/// How far down the ground is looked for.
const DEEP: u32 = 96;

/// Whether something solid is at a place of the world.
pub type Solid<'a> = dyn Fn([f64; 3]) -> bool + 'a;

/// How much air is under the ship, at most `DEEP`.
fn clearance((least, most): &Around, solid: &Solid) -> f64 {
    let mut best = DEEP;
    for fx in [0.0, 0.5, 1.0] {
        for fz in [0.0, 0.5, 1.0] {
            let x = least[0] + 0.3 + fx * (most[0] - least[0] - 0.6);
            let z = least[2] + 0.3 + fz * (most[2] - least[2] - 0.6);
            if let Some(down) = (0..best).find(|&down| solid([x, least[1] - 0.1 - f64::from(down), z])) {
                best = down;
            }
        }
    }
    best.into()
}

/// How far ahead the first solid thing lies, looking at the bottom, middle and top of the ship over its width; `far`
/// when there is none.
fn nearest(around: &Around, facing: f64, far: f64, solid: &Solid) -> f64 {
    let (least, most) = around;
    let reach = reach(around);
    let (x, z) = ((least[0] + most[0]) / 2.0, (least[2] + most[2]) / 2.0);
    let (fx, fz) = (facing.sin(), facing.cos());
    let mut out = reach + 1.0;
    while out < far {
        for side in [-0.7, 0.0, 0.7] {
            for y in [least[1] + 0.5, (least[1] + most[1]) / 2.0, most[1] - 0.5] {
                if solid([x + fx * out - fz * side * reach, y, z + fz * out + fx * side * reach]) {
                    return out;
                }
            }
        }
        out += 1.0;
    }
    far
}

/// The box around the ship as it is turned: the least and the greatest corner.
pub type Around = ([f64; 3], [f64; 3]);

fn ahead(pose: &Pose6, facing: f64) -> f64 {
    pose.velocity[0] * facing.sin() + pose.velocity[2] * facing.cos()
}

fn reach(around: &Around) -> f64 {
    (around.1[0] - around.0[0]).max(around.1[2] - around.0[2]) / 2.0
}

impl Pilot {
    fn new(mode: u32) -> Self {
        Self {
            mode,
            height: 0.0,
            heading: 0.0,
            speed: 0.0,
            target: [0.0; 2],
            released: false,
            still: 0,
            over: -f64::MAX,
            flown: 0.0,
            until: 0.0,
        }
    }

    /// Keeps the height, heading and speed the ship has.
    pub fn hold(pose: &Pose6, heading: f64) -> Self {
        Self { height: pose.position[1], heading, speed: ahead(pose, heading), ..Self::new(HOLD) }
    }

    pub fn stop() -> Self {
        Self::new(STOP)
    }

    pub fn come(target: [f64; 3], heading: f64) -> Self {
        Self { height: target[1] + 16.0, heading, target: [target[0], target[2]], ..Self::new(COME) }
    }

    pub fn numbers(&self) -> [f64; NUMBERS] {
        [
            self.mode.into(), self.height, self.heading, self.speed, self.target[0], self.target[1],
            f64::from(u8::from(self.released)), self.still.into(), self.over, self.flown, self.until,
        ]
    }

    pub fn from_numbers(v: &[f64; NUMBERS]) -> Self {
        Self {
            mode: v[0] as u32,
            height: v[1],
            heading: v[2],
            speed: v[3],
            target: [v[4], v[5]],
            released: v[6] != 0.0,
            still: v[7] as u32,
            over: v[8],
            flown: v[9],
            until: v[10],
        }
    }

    /// Whether the pilot takes over: a key pressed after all had been let go.
    pub fn taken_over(&mut self, keys: &Input) -> bool {
        let any = keys.forward != 0.0 || keys.turn != 0.0 || keys.vertical != 0.0;
        self.released |= !any;
        self.released && any
    }

    /// How far ahead there is to look. A heavy ship with weak engines needs a long way to stop, so it looks and brakes
    /// from farther. `brakes` is what it can take off its speed each second.
    fn far(pose: &Pose6, around: &Around, facing: f64, brakes: f64) -> f64 {
        let speed = ahead(pose, facing).max(0.0);
        reach(around) + 6.0 + (speed * 3.0).max(speed * speed / (2.0 * brakes) + speed)
    }

    /// The orders for this tick; `None` when it is done.
    pub fn steer(&mut self, pose: &Pose6, around: &Around, facing: f64, brakes: f64, solid: &Solid) -> Option<Input> {
        let mut orders = Input::default();
        let [vx, vy, vz] = pose.velocity;
        if self.mode == STOP {
            // Standing for a while: engines that are still running down would push it on again.
            let [sx, sy, sz] = pose.spin;
            let slow = vx.hypot(vz).hypot(vy) < 1.0 && sx.hypot(sz).hypot(sy) < 0.05;
            self.still = if slow { self.still + 1 } else { 0 };
            return (self.still <= 40).then_some(orders);
        }
        let ahead = ahead(pose, facing);
        let reach = reach(around);
        let below = clearance(around, solid);
        if self.mode == LAND {
            self.still = if below < 1.5 && vy.abs() < 0.2 { self.still + 1 } else { 0 };
            orders.forward = (-ahead * 0.5).clamp(-1.0, 1.0);
            orders.vertical = -(below / 10.0).clamp(0.15, 0.8);
            return (self.still <= 20).then_some(orders);
        }
        let mut course = self.heading;
        let mut wanted = self.speed;
        if self.mode == COME {
            let dx = self.target[0] - (around.0[0] + around.1[0]) / 2.0;
            let dz = self.target[1] - (around.0[2] + around.1[2]) / 2.0;
            // Down beside who called, not on them.
            let left = dx.hypot(dz) - reach - 4.0;
            if left < 2.0 {
                self.mode = LAND;
            }
            course = dx.atan2(dz);
            wanted = (left / 4.0).clamp(0.0, 12.0);
        }
        let off = course - facing;
        let off = off - (off / TAU).round_ties_even() * TAU;
        if self.mode == COME && off.abs() > 0.5 {
            // Turning first: going on would take it away from where it is called.
            wanted = 0.0;
        }
        self.flown += vx.hypot(vz) / 20.0;
        if self.flown > self.until {
            self.over = -f64::MAX;
        }
        let y = pose.position[1];
        let mut climb = ((self.height.max(self.over) - y) * 0.3).clamp(-1.0, 1.0);
        let mut push = ((wanted - ahead) * 0.5).clamp(-1.0, 1.0);
        if self.mode == COME && below < 4.0 {
            climb = 1.0;
        }
        // Over a rise higher than the height held, it stays up until the ground drops away again.
        if below < 4.0 + (-vy).max(0.0) * 2.0 {
            climb = climb.max(0.0);
        }
        let speed = ahead.max(0.0);
        let stopping = speed * speed / (2.0 * brakes);
        let far = Self::far(pose, around, facing, brakes);
        let near = nearest(around, facing, far, solid);
        if near < far && (wanted > 0.0 || ahead > 0.5) {
            climb = 1.0;
            // Once above it, it is no longer seen but still ahead.
            self.over = self.over.max(y + 1.5);
            self.until = self.until.max(self.flown + near + reach + 4.0);
            if near < reach + 3.0 + (speed * 1.5).max(stopping + speed * 0.5) {
                push = (-ahead).clamp(-1.0, 1.0);
            }
        }
        orders.forward = push;
        orders.vertical = climb;
        orders.turn = (off * 1.5).clamp(-1.0, 1.0);
        Some(orders)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const BOX: Around = ([-2.0, 100.0, -2.0], [2.0, 103.0, 2.0]);

    fn flying(vz: f64) -> Pose6 {
        Pose6 { velocity: [0.0, 0.0, vz], ..Pose6::at([0.0, 101.0, 0.0]) }
    }

    /// A floor with its top at this height, and a wall from this far along z.
    fn world(floor: f64, wall: f64) -> impl Fn([f64; 3]) -> bool {
        move |at| at[1] < floor || at[2] > wall
    }

    #[test]
    fn holds_what_it_had_and_survives_the_trip_to_numbers() {
        let pose = flying(8.0);
        let mut pilot = Pilot::hold(&pose, 0.0);
        let orders = pilot.steer(&pose, &BOX, 0.0, 5.0, &world(50.0, f64::MAX)).unwrap();
        assert_eq!((orders.forward, orders.vertical, orders.turn), (0.0, 0.0, 0.0));
        assert_eq!(Pilot::from_numbers(&pilot.numbers()), pilot);
    }

    #[test]
    fn climbs_and_brakes_before_a_wall() {
        let pose = flying(8.0);
        let mut pilot = Pilot::hold(&pose, 0.0);
        let orders = pilot.steer(&pose, &BOX, 0.0, 5.0, &world(50.0, 4.0)).unwrap();
        assert_eq!((orders.forward, orders.vertical), (-1.0, 1.0));
    }

    #[test]
    fn measures_the_air_below() {
        assert_eq!(clearance(&BOX, &world(90.0, f64::MAX)), 10.0);
        assert_eq!(clearance(&BOX, &world(-500.0, f64::MAX)), 96.0);
    }

    #[test]
    fn takes_over_only_after_the_keys_were_let_go() {
        let mut pilot = Pilot::stop();
        let press = Input { forward: 1.0, ..Input::default() };
        assert!(!pilot.taken_over(&press));
        assert!(!pilot.taken_over(&Input::default()));
        assert!(pilot.taken_over(&press));
    }

    #[test]
    fn a_landing_ends_once_it_rests() {
        let pose = flying(0.0);
        let mut pilot = Pilot::come([0.0, 80.0, 0.0], 0.0);
        let mut ticks = 0;
        while pilot.steer(&pose, &BOX, 0.0, 5.0, &world(99.0, f64::MAX)).is_some() {
            ticks += 1;
            assert!(ticks < 100);
        }
        // The first tick still counts as coming.
        assert_eq!((pilot.mode, ticks), (LAND, 21));
    }
}
