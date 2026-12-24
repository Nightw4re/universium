//! The parts of a ship. A kind is code, a variant of it is only numbers: a stronger engine needs no
//! new code. Forces are in mass units times blocks per second squared, power in energy per second.

/// A side of a block, in the ship's own frame: +z is forward, +y is up.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Facing {
    Down,
    Up,
    North,
    South,
    West,
    East,
}

impl Facing {
    pub fn normal(self) -> [f64; 3] {
        match self {
            Facing::Down => [0.0, -1.0, 0.0],
            Facing::Up => [0.0, 1.0, 0.0],
            Facing::North => [0.0, 0.0, -1.0],
            Facing::South => [0.0, 0.0, 1.0],
            Facing::West => [-1.0, 0.0, 0.0],
            Facing::East => [1.0, 0.0, 0.0],
        }
    }

    pub fn from_index(index: u32) -> Option<Self> {
        use Facing::*;
        [Down, Up, North, South, West, East].get(index as usize).copied()
    }
}

#[derive(Debug, Clone, Copy, PartialEq)]
pub enum Kind {
    /// Produces power and keeps what is not used.
    Power { output: f64, storage: f64 },
    /// The control panel: without a working one the ship takes no orders. It turns the ship and
    /// holds it level.
    Helm { turn: f64, level: f64, power: f64 },
    /// Holds the ship's weight. `force` is the most it can push upwards.
    Lift { force: f64, power: f64 },
    /// Pushes the ship towards `facing`. `ramp` is the share of full thrust gained in a second.
    Engine { thrust: f64, ramp: f64, power: f64 },
    /// Takes damage before the hull does.
    Shield { capacity: f64, recharge: f64, power: f64 },
    /// Shoots towards `facing` and pushes the ship back.
    Weapon { cooldown: f64, energy: f64, recoil: f64 },
    /// Charges while asked to, then sends the whole ship away.
    Drive { charge: f64, cooldown: f64, power: f64, max_mass: f64 },
    /// Fills a sealed room of up to `volume` blocks with air.
    Oxygen { volume: f64, power: f64 },
    /// Holds air in a ball of `radius` blocks, with no walls, under water too.
    Containment { radius: f64, power: f64 },
    /// Lends the helm `torque` to turn and level a ship with.
    Gyroscope { torque: f64, power: f64 },
    /// Senses drift nobody ordered and brakes it with up to `force`.
    Stabiliser { force: f64, power: f64 },
}

impl Kind {
    /// The kind with the given number, from its numbers in the order of the fields.
    pub fn from_parts(kind: u32, p: &[f64]) -> Option<Self> {
        if p.iter().any(|v| !v.is_finite() || *v < 0.0) {
            return None;
        }
        Some(match (kind, p) {
            (0, &[output, storage]) => Kind::Power { output, storage },
            (1, &[turn, level, power]) => Kind::Helm { turn, level, power },
            (2, &[force, power]) => Kind::Lift { force, power },
            (3, &[thrust, ramp, power]) => Kind::Engine { thrust, ramp, power },
            (4, &[capacity, recharge, power]) => Kind::Shield { capacity, recharge, power },
            (5, &[cooldown, energy, recoil]) => Kind::Weapon { cooldown, energy, recoil },
            (6, &[charge, cooldown, power, max_mass]) => Kind::Drive { charge, cooldown, power, max_mass },
            (7, &[volume, power]) => Kind::Oxygen { volume, power },
            (8, &[radius, power]) => Kind::Containment { radius, power },
            (9, &[torque, power]) => Kind::Gyroscope { torque, power },
            (10, &[force, power]) => Kind::Stabiliser { force, power },
            _ => return None,
        })
    }

    /// The number of the kind and its numbers, as `from_parts` takes them.
    pub fn parts(self) -> (u32, Vec<f64>) {
        match self {
            Kind::Power { output, storage } => (0, vec![output, storage]),
            Kind::Helm { turn, level, power } => (1, vec![turn, level, power]),
            Kind::Lift { force, power } => (2, vec![force, power]),
            Kind::Engine { thrust, ramp, power } => (3, vec![thrust, ramp, power]),
            Kind::Shield { capacity, recharge, power } => (4, vec![capacity, recharge, power]),
            Kind::Weapon { cooldown, energy, recoil } => (5, vec![cooldown, energy, recoil]),
            Kind::Drive { charge, cooldown, power, max_mass } => (6, vec![charge, cooldown, power, max_mass]),
            Kind::Oxygen { volume, power } => (7, vec![volume, power]),
            Kind::Containment { radius, power } => (8, vec![radius, power]),
            Kind::Gyroscope { torque, power } => (9, vec![torque, power]),
            Kind::Stabiliser { force, power } => (10, vec![force, power]),
        }
    }
}

/// One part fitted into a ship, at the place of its block.
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct Module {
    pub id: u32,
    pub kind: Kind,
    pub at: [i32; 3],
    pub facing: Facing,
    pub enabled: bool,
}

impl Module {
    pub fn new(id: u32, kind: Kind, at: [i32; 3], facing: Facing) -> Self {
        Module { id, kind, at, facing, enabled: true }
    }
}
