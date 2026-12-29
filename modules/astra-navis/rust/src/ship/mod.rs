//! Ships as blocks with mass and modules fitted into them, moved by Rapier. No game types: the game
//! side gives a world its ships, solid ground and orders, and takes back where the ships are and what
//! happened. One unit is one block. Compiled into the Horizon mod and into the library Java loads.

pub mod around;
pub mod fill;
pub mod modules;
pub mod pilot;
pub mod warnings;
mod save;
#[cfg(test)]
mod tests;

use std::cell::OnceCell;
use std::collections::BTreeMap;

use rapier3d_f64::prelude::*;

pub use modules::{Facing, Kind, Module};

/// The game runs twenty ticks a second.
pub const TICK: f64 = 1.0 / 20.0;
/// The damage of one shot, and what breaks one block.
const SHOT: f64 = 10.0;
/// The speed a ship may lose at once without harm, the damage of each block a second over it, and the most blocks one
/// blow takes.
const SAFE: f64 = 12.0;
const CRASH: f64 = 5.0;
const MOST_BROKEN: usize = 16;
/// The fewest physics steps in a tick.
const SUBSTEPS: u32 = 4;
/// The furthest the fastest ship goes in one step, so that nothing passes through a wall.
const STRIDE: f64 = 0.4;
/// The most steps in a tick, whatever the speed.
const MOST_SUBSTEPS: u32 = 64;
/// Engines no further than this from the centre of mass, in blocks, are in the middle.
const CENTRE: f64 = 0.6;
/// The speed ahead at which air carries a ship's whole weight, in blocks a second.
const TAKE_OFF: f64 = 14.0;
/// The most air carries, in weights.
const MOST_WING: f64 = 1.5;
/// How far a ship with nothing under one side leans, as a slope.
const LEAN: f64 = 0.35;
/// How often the balancing of engines is gone over.
const ROUNDS: u32 = 48;
/// How soon the helm reaches the turning it wants, in seconds.
const RESPONSE: f64 = 0.25;
/// No ship goes faster than this, in blocks a second: the world around it has to keep up.
const MAX_SPEED: f64 = 50.0;
/// How fast every ship that can lift itself climbs and sinks, and the most one with strength to spare does: a
/// little under the top speed, as the weight is in the way.
const CLIMB: f64 = 5.0;
const MAX_CLIMB: f64 = 40.0;
/// The most engines speed a ship up by, in blocks a second each second, on top of what the air takes.
const MAX_ACCELERATION: f64 = 15.0;
/// A ship that loses this much speed within a tick has hit something hard enough to break.
const IMPACT: f64 = 12.0;

/// What surrounds the ships of a world. Space is this with no gravity and no drag.
#[derive(Debug, Clone, Copy)]
pub struct Environment {
    pub gravity: f64,
    /// The share of speed and of turning lost in a second.
    pub drag: f64,
}

/// What a pilot asks for, each from -1 to 1. It holds until it is changed.
#[derive(Debug, Clone, Copy, Default)]
pub struct Input {
    pub forward: f64,
    pub strafe: f64,
    pub vertical: f64,
    /// Positive turns towards +x.
    pub turn: f64,
    pub fire: bool,
    pub travel: bool,
}

#[derive(Debug, Clone, Copy, PartialEq)]
pub enum Event {
    /// A weapon shot from `position` towards `direction`, both in the world.
    Fire { module: u32, position: [f64; 3], direction: [f64; 3] },
    /// A travel drive is charged: the game moves the ship.
    Travel { module: u32 },
    /// The ship is heavier than the drive can take.
    TooHeavy { module: u32 },
    /// The ship hit something: it lost `speed` at once. `direction` is where it hit, in the world.
    Impact { speed: f64, direction: [f64; 3] },
}

/// Where a ship is and how it moves.
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct Pose6 {
    /// Where the origin of the ship's block grid is.
    pub position: [f64; 3],
    /// A quaternion: x, y, z, w.
    pub rotation: [f64; 4],
    pub velocity: [f64; 3],
    pub spin: [f64; 3],
}

impl Pose6 {
    /// Standing still and level at `position`.
    pub fn at(position: [f64; 3]) -> Self {
        Pose6 { position, rotation: [0.0, 0.0, 0.0, 1.0], velocity: [0.0; 3], spin: [0.0; 3] }
    }
}

#[derive(Debug, Clone, Copy, PartialEq)]
pub struct State {
    pub pose: Pose6,
    pub mass: f64,
    pub energy: f64,
    pub shield: f64,
}

/// A ship as its pilot would read it. Power is by the second, strength in newtons.
#[derive(Debug, Clone, Copy, Default)]
pub struct Report {
    pub mass: f64,
    pub energy: f64,
    pub storage: f64,
    /// Produced and taken in the last tick.
    pub made: f64,
    pub used: f64,
    /// What the reactors can produce, and what hovering while driving ahead asks for.
    pub supply: f64,
    pub need: f64,
    /// The strength of all upright engines, and what of it holds weight without tipping the ship.
    pub upright: f64,
    pub lift: f64,
    pub drive: f64,
    pub upright_one_sided: bool,
    pub drive_one_sided: bool,
    pub shield: f64,
    pub shield_capacity: f64,
    /// How far the travel drive has charged, from 0 to 1.
    pub charge: f64,
}

/// What a module keeps between ticks.
#[derive(Debug, Clone, Copy, Default)]
struct Memory {
    throttle: f64,
    shield: f64,
    cooldown: f64,
    charge: f64,
    /// Whether the last tick gave it all the power it needs.
    powered: bool,
}

/// What a ship is apart from where it is, so that it can move to another world as it is.
#[derive(Default)]
struct Cargo {
    // Ordered maps, so that the order parts were added in changes nothing.
    blocks: BTreeMap<[i32; 3], f64>,
    /// The blocks as they are saved, kept until one changes: a ship is saved every second.
    saved_blocks: OnceCell<Vec<u8>>,
    modules: BTreeMap<u32, (Module, Memory)>,
    energy: f64,
    input: Input,
    /// Energy produced and taken in the last tick.
    made: f64,
    /// Energy given from outside since the last tick.
    received: f64,
    used: f64,
}

struct Ship {
    cargo: Cargo,
    body: RigidBodyHandle,
    hull: Option<ColliderHandle>,
    /// Mass, centre and inertia of the blocks, in the ship's frame.
    mass: MassProperties,
    /// The most it flies, in blocks a second. The game sets it; it is not saved.
    top: f64,
}

pub struct World {
    environment: Environment,
    physics: PhysicsWorld,
    ships: BTreeMap<u32, Ship>,
    terrain: BTreeMap<u64, Ground>,
    /// All full blocks of the ground in one shape, so that a ship slides over them without catching on the
    /// edges between them.
    cubes: Option<ColliderHandle>,
}

/// How one box of the ground is held.
enum Ground {
    Cube(IVector),
    Other(ColliderHandle),
}

impl World {
    pub fn new(environment: Environment) -> Self {
        let mut world = World { environment, physics: PhysicsWorld::default(), ships: BTreeMap::new(), terrain: BTreeMap::new(), cubes: None };
        world.set_environment(environment);
        world
    }

    pub fn set_environment(&mut self, environment: Environment) {
        self.environment = environment;
        self.physics.gravity = Vector::new(0.0, -environment.gravity, 0.0);
        for ship in self.ships.values() {
            let body = &mut self.physics.bodies[ship.body];
            body.set_linear_damping(environment.drag);
            body.set_angular_damping(environment.drag);
        }
    }

    /// An empty ship with its grid's origin at `position`. It has no shape until [`World::rebuild`].
    /// Returns false when the id is taken.
    pub fn add_ship(&mut self, id: u32, position: [f64; 3]) -> bool {
        self.insert(id, Cargo::default(), Pose6::at(position))
    }

    fn insert(&mut self, id: u32, cargo: Cargo, pose: Pose6) -> bool {
        if self.ships.contains_key(&id) {
            return false;
        }
        let body = self.physics.insert_body(
            RigidBodyBuilder::dynamic()
                .linear_damping(self.environment.drag)
                .angular_damping(self.environment.drag)
                .ccd_enabled(true)
                .can_sleep(false),
        );
        let mass = MassProperties::default();
        self.ships.insert(id, Ship { cargo, body, hull: None, mass, top: MAX_SPEED });
        self.set_pose(id, pose);
        self.rebuild(id);
        true
    }

    fn take(&mut self, id: u32) -> Option<Cargo> {
        let ship = self.ships.remove(&id)?;
        self.physics.remove_body(ship.body);
        Some(ship.cargo)
    }

    pub fn remove_ship(&mut self, id: u32) {
        self.take(id);
    }

    /// Moves a ship to `other` with everything its modules keep. Returns false, and moves nothing, when there
    /// is no such ship or `other` already has one with that id.
    pub fn transfer(&mut self, id: u32, other: &mut World, pose: Pose6) -> bool {
        if other.ships.contains_key(&id) {
            return false;
        }
        let Some(cargo) = self.take(id) else { return false };
        other.insert(id, cargo, pose)
    }

    /// Takes speed off a ship for one tick, as the strength of its engines allows: at least 5 blocks a second each
    /// second and at most `most`. False when it has no power or no engine to do it with.
    pub fn brake(&mut self, id: u32, most: f64) -> bool {
        let (Some(report), Some(state)) = (self.report(id), self.state(id)) else { return false };
        let strength = report.drive + report.lift;
        if report.energy <= 0.0 || strength <= 0.0 {
            return false;
        }
        let speed = state.pose.velocity.iter().map(|v| v * v).sum::<f64>().sqrt();
        let taken = (strength / report.mass.max(1.0)).clamp(5.0, most) / 20.0;
        let scale = if speed <= taken { 0.0 } else { (speed - taken) / speed };
        self.set_pose(id, Pose6 { velocity: state.pose.velocity.map(|v| v * scale), ..state.pose });
        true
    }

    /// Puts a ship somewhere else in this world.
    pub fn set_pose(&mut self, id: u32, pose: Pose6) {
        let Some(ship) = self.ships.get(&id) else { return };
        let [x, y, z, w] = pose.rotation;
        let body = &mut self.physics.bodies[ship.body];
        let rotation = Rotation::from_xyzw(x, y, z, w).normalize();
        body.set_position(Pose::from_parts(pose.position.into(), rotation), true);
        body.set_linvel(pose.velocity.into(), true);
        body.set_angvel(pose.spin.into(), true);
    }

    pub fn set_block(&mut self, id: u32, at: [i32; 3], mass: f64) {
        if let Some(ship) = self.ships.get_mut(&id) {
            ship.cargo.blocks.insert(at, mass.max(0.001));
            ship.cargo.saved_blocks.take();
        }
    }

    /// Takes a block away with the modules in it. Call [`World::rebuild`] after the last change.
    pub fn remove_block(&mut self, id: u32, at: [i32; 3]) {
        if let Some(ship) = self.ships.get_mut(&id) {
            ship.cargo.blocks.remove(&at);
            ship.cargo.saved_blocks.take();
            ship.cargo.modules.retain(|_, (module, _)| module.at != at);
        }
    }

    /// Fits a module, replacing one with the same id in that ship. Another variant of the same kind, as after an
    /// upgrade, goes on where the one before was.
    pub fn fit(&mut self, id: u32, mut module: Module) {
        if let Some(ship) = self.ships.get_mut(&id) {
            let memory = match ship.cargo.modules.get(&module.id) {
                Some((old, memory)) if std::mem::discriminant(&old.kind) == std::mem::discriminant(&module.kind) => {
                    module.enabled = old.enabled;
                    *memory
                }
                _ => Memory::default(),
            };
            ship.cargo.modules.insert(module.id, (module, memory));
        }
    }

    /// Sets the most a ship flies, in blocks a second.
    pub fn set_top_speed(&mut self, id: u32, top: f64) {
        if let Some(ship) = self.ships.get_mut(&id) {
            ship.top = if top.is_finite() { top.clamp(1.0, 200.0) } else { MAX_SPEED };
        }
    }

    pub fn set_enabled(&mut self, id: u32, module: u32, enabled: bool) {
        if let Some((module, _)) = self.ships.get_mut(&id).and_then(|s| s.cargo.modules.get_mut(&module)) {
            module.enabled = enabled;
        }
    }

    pub fn set_input(&mut self, id: u32, input: Input) {
        if let Some(ship) = self.ships.get_mut(&id) {
            ship.cargo.input = input;
        }
    }

    /// Ground or a building ships can hit, under a key of the caller's; one box for each key.
    pub fn add_terrain(&mut self, key: u64, min: [f64; 3], max: [f64; 3]) {
        self.remove_terrain(key);
        let cube = (0..3).all(|i| min[i] == min[i].floor() && max[i] == min[i] + 1.0);
        let ground = if cube {
            let at = IVector::new(min[0] as i64 as _, min[1] as i64 as _, min[2] as i64 as _);
            match self.cubes {
                Some(handle) => {
                    let shape = self.physics.colliders[handle].shape_mut();
                    if let Some(voxels) = shape.as_voxels_mut() {
                        voxels.set_voxel(at, true);
                    }
                }
                None => {
                    let collider = ColliderBuilder::voxels(Vector::splat(1.0), &[at]);
                    self.cubes = Some(self.physics.insert_collider(collider, None));
                }
            }
            Ground::Cube(at)
        } else {
            let half = [0, 1, 2].map(|i| (max[i] - min[i]) / 2.0);
            let middle = [0, 1, 2].map(|i| (max[i] + min[i]) / 2.0);
            let collider = ColliderBuilder::cuboid(half[0], half[1], half[2]).translation(middle.into());
            Ground::Other(self.physics.insert_collider(collider, None))
        };
        self.terrain.insert(key, ground);
    }

    pub fn remove_terrain(&mut self, key: u64) {
        match self.terrain.remove(&key) {
            Some(Ground::Other(handle)) => {
                self.physics.remove_collider(handle);
            }
            Some(Ground::Cube(at)) => {
                let shape = self.cubes.map(|handle| self.physics.colliders[handle].shape_mut());
                if let Some(voxels) = shape.and_then(|shape| shape.as_voxels_mut()) {
                    voxels.set_voxel(at, false);
                }
            }
            None => {}
        }
    }

    /// Takes over the blocks of a ship: shape, mass, centre of mass and inertia.
    pub fn rebuild(&mut self, id: u32) {
        let Some(ship) = self.ships.get_mut(&id) else { return };
        if let Some(hull) = ship.hull.take() {
            self.physics.remove_collider(hull);
        }
        let blocks = &ship.cargo.blocks;
        let cells: Vec<IVector> = blocks.keys().map(|&[x, y, z]| IVector::new(x.into(), y.into(), z.into())).collect();
        ship.mass = blocks
            .iter()
            .map(|(&[x, y, z], &mass)| {
                let middle = Vector::new(f64::from(x) + 0.5, f64::from(y) + 0.5, f64::from(z) + 0.5);
                let cube = MassProperties::from_cuboid(mass, Vector::splat(0.5));
                MassProperties { local_com: middle, ..cube }
            })
            .sum();
        if !cells.is_empty() {
            let hull = ColliderBuilder::voxels(Vector::splat(1.0), &cells).density(0.0);
            ship.hull = Some(self.physics.insert_collider(hull, Some(ship.body)));
        }
        let body = &mut self.physics.bodies[ship.body];
        body.set_additional_mass_properties(ship.mass, true);
        body.recompute_mass_properties_from_colliders(&self.physics.colliders);
    }

    pub fn state(&self, id: u32) -> Option<State> {
        let ship = self.ships.get(&id)?;
        let body = &self.physics.bodies[ship.body];
        let r = body.rotation();
        Some(State {
            pose: Pose6 {
                position: body.translation().into(),
                rotation: [r.x, r.y, r.z, r.w],
                velocity: body.linvel().into(),
                spin: body.angvel().into(),
            },
            mass: ship.cargo.blocks.values().sum(),
            energy: ship.cargo.energy,
            shield: ship.cargo.modules.values().map(|(_, memory)| memory.shield).sum(),
        })
    }

    /// Puts energy from outside into the store of a ship and returns how much of it fitted.
    pub fn charge(&mut self, id: u32, amount: f64) -> f64 {
        let Some(ship) = self.ships.get_mut(&id) else { return 0.0 };
        let room: f64 = ship
            .cargo
            .modules
            .values()
            .filter_map(|(m, _)| match m.kind {
                Kind::Power { storage, .. } if m.enabled => Some(storage),
                _ => None,
            })
            .sum();
        let taken = amount.min(room - ship.cargo.energy).max(0.0);
        ship.cargo.energy += taken;
        ship.cargo.received += taken;
        taken
    }

    /// Takes energy for something the game does outside the ship's own modules; all of it or nothing.
    pub fn draw(&mut self, id: u32, amount: f64) -> bool {
        let Some(ship) = self.ships.get_mut(&id) else { return false };
        if amount < 0.0 || ship.cargo.energy < amount {
            return false;
        }
        ship.cargo.energy -= amount;
        true
    }

    /// Whether a module that holds air has the power to do it.
    pub fn powered(&self, id: u32, module: u32) -> bool {
        self.ships
            .get(&id)
            .and_then(|s| s.cargo.modules.get(&module))
            .is_some_and(|(m, memory)| m.enabled && memory.powered)
    }

    /// The box around a ship as it is turned now, in the world: its least and its greatest corner.
    pub fn bounds(&self, id: u32) -> Option<([f64; 3], [f64; 3])> {
        let ship = self.ships.get(&id)?;
        // From the blocks: the box of the voxel shape is rounded out to its chunks.
        let (mut low, mut high) = (*ship.cargo.blocks.keys().next()?, *ship.cargo.blocks.keys().next()?);
        for at in ship.cargo.blocks.keys() {
            for i in 0..3 {
                low[i] = low[i].min(at[i]);
                high[i] = high[i].max(at[i]);
            }
        }
        let pose = self.physics.bodies[ship.body].position();
        let (mut min, mut max) = (Vector::splat(f64::MAX), Vector::splat(f64::MIN));
        for corner in 0..8 {
            let [x, y, z] = [0, 1, 2].map(|i| f64::from(if corner >> i & 1 == 0 { low[i] } else { high[i] + 1 }));
            let at = *pose * Vector::new(x, y, z);
            min = min.min(at);
            max = max.max(at);
        }
        Some((min.into(), max.into()))
    }

    /// A ship as bytes: its blocks, its modules with what they keep, its energy and its pose.
    pub fn save(&self, id: u32) -> Option<Vec<u8>> {
        let pose = self.state(id)?.pose;
        let cargo = &self.ships.get(&id)?.cargo;
        let mut out = save::Writer::start();
        pose.position.iter().chain(&pose.rotation).chain(&pose.velocity).chain(&pose.spin).for_each(|&v| out.f64(v));
        out.f64(cargo.energy);
        out.0.extend_from_slice(cargo.saved_blocks.get_or_init(|| {
            let mut part = save::Writer(Vec::with_capacity(4 + cargo.blocks.len() * 20));
            part.u32(cargo.blocks.len() as u32);
            for (at, &mass) in &cargo.blocks {
                at.iter().for_each(|&v| part.i32(v));
                part.f64(mass);
            }
            part.0
        }));
        out.u32(cargo.modules.len() as u32);
        for (module, memory) in cargo.modules.values() {
            out.module(module);
            [memory.throttle, memory.shield, memory.cooldown, memory.charge].iter().for_each(|&v| out.f64(v));
        }
        Some(out.0)
    }

    /// Brings a saved ship back. False, and nothing changes, for bytes that are not a whole ship or
    /// when the id is taken.
    pub fn load(&mut self, id: u32, bytes: &[u8]) -> bool {
        let read = || {
            let mut from = save::Reader::start(bytes)?;
            let pose = Pose6 { position: from.array()?, rotation: from.array()?, velocity: from.array()?, spin: from.array()? };
            let mut cargo = Cargo { energy: from.f64()?, ..Cargo::default() };
            for _ in 0..from.u32()? {
                let at = [from.i32()?, from.i32()?, from.i32()?];
                cargo.blocks.insert(at, from.f64()?.max(0.001));
            }
            for _ in 0..from.u32()? {
                let module = from.module()?;
                let [throttle, shield, cooldown, charge] = from.array()?;
                let memory = Memory { throttle, shield, cooldown, charge, powered: false };
                cargo.modules.insert(module.id, (module, memory));
            }
            from.done().then_some((cargo, pose))
        };
        match read() {
            Some((cargo, pose)) => self.insert(id, cargo, pose),
            None => false,
        }
    }

    /// The number of modules of all ships: a tick raises at most that many events.
    pub fn module_count(&self) -> usize {
        self.ships.values().map(|s| s.cargo.modules.len()).sum()
    }

    /// What a pilot wants to know about a ship besides where it is.
    pub fn report(&self, id: u32) -> Option<Report> {
        let ship = self.ships.get(&id)?;
        let cargo = &ship.cargo;
        let lines = lines(cargo, &ship.mass);
        let mut report = Report {
            mass: cargo.blocks.values().sum(),
            energy: cargo.energy,
            made: cargo.made / TICK,
            used: cargo.used / TICK,
            lift: lines.upright.strength,
            drive: lines.lengthwise.strength,
            upright_one_sided: lines.upright.missing.is_some(),
            drive_one_sided: lines.lengthwise.one_sided,
            ..Report::default()
        };
        // What standing still in the air and driving ahead at once ask for.
        let weight = report.mass * self.environment.gravity;
        let lifting = if report.lift > 0.0 { (weight / report.lift).min(1.0) } else { 0.0 };
        for (module, memory) in cargo.modules.values().filter(|(m, _)| m.enabled) {
            match module.kind {
                Kind::Power { output, storage } => {
                    report.supply += output;
                    report.storage += storage;
                }
                Kind::Helm { power, .. } | Kind::Gyroscope { power, .. } => report.need += power,
                Kind::Engine { thrust, power, .. } if module.facing.normal()[1] != 0.0 => {
                    report.upright += thrust;
                    report.need += power * lifting * lines.upright.factor(module.id);
                }
                Kind::Engine { power, .. } if module.facing.normal()[2] != 0.0 => {
                    report.need += power * lines.lengthwise.factor(module.id);
                }
                Kind::Shield { capacity, .. } => {
                    report.shield += memory.shield;
                    report.shield_capacity += capacity;
                }
                Kind::Oxygen { power, .. } | Kind::Containment { power, .. } => report.need += power,
                Kind::Drive { charge, .. } if charge > 0.0 => {
                    report.charge = report.charge.max(memory.charge / charge);
                }
                _ => {}
            }
        }
        Some(report)
    }

    /// A shot that meets the hull: true when it gets through the shields and the block is to break.
    pub fn strike(&mut self, id: u32) -> bool {
        self.damage(id, SHOT) > 0.0
    }

    /// The blocks a blast breaks, nearest first: `at` is its middle in the ship's grid. Shields take it first. A charge
    /// of the ship's own (`all`) takes everything within what is left of its reach; another blast the nearest few.
    pub fn blast(&mut self, id: u32, at: [f64; 3], radius: f64, all: bool) -> Vec<[i32; 3]> {
        let Some(ship) = self.ships.get(&id) else { return Vec::new() };
        let square = |cell: &[i32; 3]| (0..3).map(|i| (f64::from(cell[i]) + 0.5 - at[i]).powi(2)).sum::<f64>();
        // Only the slice of the ship the blast reaches along x is looked through.
        let (low, high) = ((at[0] - radius).floor() as i32 - 1, (at[0] + radius).ceil() as i32);
        let slice = ship.cargo.blocks.range([low, i32::MIN, i32::MIN]..=[high, i32::MAX, i32::MAX]);
        let mut near: Vec<(f64, [i32; 3])> =
            slice.map(|(cell, _)| (square(cell), *cell)).filter(|(far, _)| *far <= radius * radius).collect();
        if near.is_empty() {
            return Vec::new();
        }
        near.sort_by(|a, b| a.0.total_cmp(&b.0));
        let left = self.damage(id, radius * SHOT);
        if left <= 0.0 {
            return Vec::new();
        }
        let reach = left / SHOT;
        let count = if all {
            near.iter().take_while(|(far, _)| *far <= reach * reach).count()
        } else {
            near.len().min(MOST_BROKEN.min(reach.ceil() as usize))
        };
        near.into_iter().take(count).map(|(_, cell)| cell).collect()
    }

    /// The blocks that break when a ship runs into something at this speed: the furthest towards `side`, which is in
    /// the ship's grid. Shields take it first, and a slow touch breaks nothing.
    pub fn crash(&mut self, id: u32, speed: f64, side: [f64; 3]) -> Vec<[i32; 3]> {
        let left = self.damage(id, (speed - SAFE) * CRASH);
        let Some(ship) = self.ships.get(&id) else { return Vec::new() };
        if left <= 0.0 {
            return Vec::new();
        }
        let towards = |cell: &[i32; 3]| (0..3).map(|i| f64::from(cell[i]) * side[i]).sum::<f64>();
        let most = MOST_BROKEN.min((left / SHOT).ceil() as usize);
        // One pass keeping the few furthest: a ship may have a great many blocks. Of equals the first stays.
        let mut kept: Vec<(f64, [i32; 3])> = Vec::with_capacity(most + 1);
        for cell in ship.cargo.blocks.keys() {
            let far = towards(cell);
            if kept.len() < most || kept.last().is_some_and(|&(least, _)| far > least) {
                let place = kept.partition_point(|&(other, _)| other >= far);
                kept.insert(place, (far, *cell));
                kept.truncate(most);
            }
        }
        kept.into_iter().map(|(_, cell)| cell).collect()
    }

    /// Takes off the speed of a ship what is over `top` blocks a second.
    pub fn limit_speed(&mut self, id: u32, top: f64) {
        let Some(state) = self.state(id) else { return };
        let speed = state.pose.velocity.iter().map(|v| v * v).sum::<f64>().sqrt();
        if speed > top {
            let velocity = state.pose.velocity.map(|v| v * (top / speed));
            self.set_pose(id, Pose6 { velocity, ..state.pose });
        }
    }

    /// Lets a ship's shields take damage and returns what reaches its hull.
    pub fn damage(&mut self, id: u32, amount: f64) -> f64 {
        let mut left = amount.max(0.0);
        if let Some(ship) = self.ships.get_mut(&id) {
            for (module, memory) in ship.cargo.modules.values_mut() {
                if module.enabled {
                    let taken = left.min(memory.shield);
                    memory.shield -= taken;
                    left -= taken;
                }
            }
        }
        left
    }

    /// Advances one game tick and returns what happened, with the ship it happened to.
    pub fn tick(&mut self) -> Vec<(u32, Event)> {
        let mut events = Vec::new();
        let mut fastest: f64 = 0.0;
        let mut moving = Vec::new();
        for (&id, ship) in &mut self.ships {
            if ship.cargo.blocks.is_empty() {
                continue;
            }
            let body = &mut self.physics.bodies[ship.body];
            steer(&mut ship.cargo, &ship.mass, ship.top, body, self.environment, |event| events.push((id, event)));
            fastest = fastest.max(body.linvel().length());
            moving.push((id, ship.body, body.linvel()));
        }
        let steps = ((fastest * TICK / STRIDE).ceil() as u32).clamp(SUBSTEPS, MOST_SUBSTEPS);
        self.physics.integration_parameters.dt = TICK / f64::from(steps);
        for _ in 0..steps {
            self.physics.step();
        }
        for (id, handle, before) in moving {
            let body = &mut self.physics.bodies[handle];
            let lost = before - body.linvel();
            if lost.length() >= IMPACT {
                events.push((id, Event::Impact { speed: lost.length(), direction: lost.normalize().into() }));
            }
            let top = self.ships.get(&id).map_or(MAX_SPEED, |ship| ship.top);
            if body.linvel().length() > top {
                body.set_linvel(body.linvel().normalize() * top, true);
            }
        }
        // A ship without blocks has no shape to move: it stays where it is.
        for ship in self.ships.values() {
            if ship.cargo.blocks.is_empty() {
                let body = &mut self.physics.bodies[ship.body];
                body.set_linvel(Vector::ZERO, false);
                body.set_angvel(Vector::ZERO, false);
            }
        }
        events
    }
}

/// Takes up to `wanted` from the stored energy and returns the share it got.
fn draw(energy: &mut f64, wanted: f64) -> f64 {
    if wanted <= 0.0 {
        return 1.0;
    }
    let got = wanted.min(*energy);
    *energy -= got;
    got / wanted
}

/// Where a block is from the centre of mass, in the ship's frame.
fn arm(blocks: &MassProperties, at: [i32; 3]) -> Vector {
    Vector::new(f64::from(at[0]) + 0.5, f64::from(at[1]) + 0.5, f64::from(at[2]) + 0.5) - blocks.local_com
}

/// The engines of a ship along each of its axes.
struct Lines {
    sideways: Balance,
    upright: Balance,
    lengthwise: Balance,
}

fn lines(cargo: &Cargo, blocks: &MassProperties) -> Lines {
    let engines = |axis: usize| -> Vec<(u32, f64, Vector)> {
        cargo
            .modules
            .values()
            .filter_map(|(m, _)| match m.kind {
                Kind::Engine { thrust, .. } if m.enabled && m.facing.normal()[axis] != 0.0 => {
                    Some((m.id, thrust, arm(blocks, m.at)))
                }
                _ => None,
            })
            .collect()
    };
    // Sideways engines are balanced front to back, those ahead and astern left to right.
    let sideways = balance(&engines(0), &[2]);
    let standing = engines(1);
    let mut upright = balance(&standing, &[0, 2]);
    // Where they cannot hold the ship without tipping it over, they hold nothing.
    let all: f64 = standing.iter().map(|(_, thrust, _)| thrust).sum();
    if upright.one_sided || upright.strength < all * 0.05 {
        let weighted = standing.iter().fold(Vector::ZERO, |sum, (_, thrust, at)| sum + *at * *thrust);
        upright.missing = Vector::new(-weighted.x, 0.0, -weighted.z).try_normalize();
        upright.strength = 0.0;
        upright.factors.clear();
    } else {
        upright.missing = None;
    }
    Lines { sideways, upright, lengthwise: balance(&engines(2), &[0]) }
}

/// Runs the modules of one ship for a tick: power, forces and events.
fn steer(
    cargo: &mut Cargo,
    blocks: &MassProperties,
    top: f64,
    body: &mut RigidBody,
    environment: Environment,
    mut happened: impl FnMut(Event),
) {
    let axis = |v: f64| if v.is_finite() { v.clamp(-1.0, 1.0) } else { 0.0 };
    let input = cargo.input;

    // Power first: this tick's production joins the store, which holds no more than it can.
    let (mut made, mut room) = (0.0, 0.0);
    for (module, _) in cargo.modules.values().filter(|(m, _)| m.enabled) {
        if let Kind::Power { output, storage } = module.kind {
            made += output * TICK;
            room += storage;
        }
    }
    let mut energy = cargo.energy.min(room) + made;
    let stored = energy;

    // The helm is fed before anything else.
    let helm = cargo.modules.values().find_map(|(m, _)| match m.kind {
        Kind::Helm { turn, level, power } if m.enabled => Some((turn, level, power)),
        _ => None,
    });
    let helm = helm.map(|(turn, level, power)| {
        let share = draw(&mut energy, power * TICK);
        (turn * share, level * share, share)
    });
    let piloted = helm.is_some_and(|(_, _, share)| share > 0.0);
    // Gyroscopes make the helm stronger, as far as they are powered.
    let mut gyroscopes = 0.0;
    if piloted {
        for (module, _) in cargo.modules.values().filter(|(m, _)| m.enabled) {
            if let Kind::Gyroscope { torque, power } = module.kind {
                gyroscopes += torque * draw(&mut energy, power * TICK);
            }
        }
    }
    let helm = helm.map(|(turn, level, share)| (turn + gyroscopes, level + gyroscopes, share, gyroscopes));

    body.reset_forces(true);
    body.reset_torques(true);
    let pose = *body.position();
    let mass = body.mass();
    let speed_up = body.linvel().y;
    let spin = body.angvel();

    // Where each engine is from the centre of mass, in the ship's frame.
    let arm = |at: [i32; 3]| arm(blocks, at);
    let Lines { sideways, upright, lengthwise } = lines(cargo, blocks);

    // Who is fed first: air, upright engines, shields, the other engines, the drive, weapons; by id within a kind.
    let order = |module: &Module| match module.kind {
        Kind::Oxygen { .. } | Kind::Containment { .. } => 0,
        Kind::Engine { .. } if module.facing.normal()[1] != 0.0 => 1,
        Kind::Shield { .. } => 2,
        Kind::Engine { .. } => 3,
        Kind::Drive { .. } => 4,
        _ => 5,
    };
    let mut ids: Vec<(u8, u32)> = cargo.modules.values().map(|(m, _)| (order(m), m.id)).collect();
    ids.sort_unstable();

    // What holding the weight and climbing as asked takes.
    // A full order goes as fast as the strength to spare allows, a part of one at that share of the plain rate.
    let order = if piloted { axis(input.vertical) } else { 0.0 };
    let rated = ((upright.strength / mass - environment.gravity) * 2.0).clamp(CLIMB, MAX_CLIMB.max(top * 0.8));
    let climb = order * if order.abs() >= 1.0 { rated } else { CLIMB };
    let correction = ((climb - speed_up) * 2.0).clamp(-MAX_ACCELERATION, MAX_ACCELERATION);
    let weightless = environment.gravity <= 0.0;
    let mut hold = if weightless {
        // Only ever the way that is asked: what nobody steers keeps the speed it has.
        let force = mass * correction;
        if force * climb > 0.0 { force } else { 0.0 }
    } else {
        // With what the air takes at that rate. Only a pilot has the engines push down, to sink or to stop rising.
        let force = mass * (environment.gravity + correction + environment.drag * climb);
        if piloted { force } else { force.max(0.0) }
    };
    // In air, speed ahead carries a ship, as much as its whole weight at `TAKE_OFF`.
    if !weightless && environment.drag > 0.0 {
        let ahead = body.linvel().dot(pose.rotation * Vector::Z).abs();
        let wings = mass * environment.gravity * (ahead / TAKE_OFF).powi(2).min(MOST_WING);
        let carried = hold.min(wings).max(0.0);
        hold -= carried;
        body.add_force(Vector::new(0.0, carried, 0.0), true);
    }
    // The share of their strength the upright engines give.
    let lifting = if upright.strength > 0.0 {
        (hold / upright.strength).clamp(-1.0, 1.0)
    } else {
        0.0
    };
    // Force along the ship from the level engines, and the turning of those nothing balances.
    let mut push = Vector::ZERO;
    let mut unbalanced = 0.0;

    for (_, id) in ids {
        let Some((module, memory)) = cargo.modules.get_mut(&id) else { continue };
        let [x, y, z] = module.at.map(f64::from);
        let at = pose * Vector::new(x + 0.5, y + 0.5, z + 0.5);
        let normal = Vector::from(module.facing.normal());
        let toward = pose.rotation * normal;
        let on = module.enabled;
        memory.cooldown = (memory.cooldown - TICK).max(0.0);
        match module.kind {
            Kind::Shield { capacity, recharge, power } => {
                if !on {
                    memory.shield = 0.0;
                } else if memory.shield < capacity {
                    let share = draw(&mut energy, power * TICK);
                    memory.shield = (memory.shield + recharge * TICK * share).min(capacity);
                } else {
                    // A card taken out leaves a smaller shield, which holds no more than it now can.
                    memory.shield = capacity;
                }
            }
            Kind::Engine { thrust, ramp, power } => {
                if normal.y != 0.0 {
                    // Straight up and down through the centre of mass: the balance leaves no turning.
                    let level = lifting * upright.factor(id);
                    let share = draw(&mut energy, power * TICK * level.abs());
                    body.add_force(Vector::new(0.0, thrust * level * share, 0.0), true);
                    continue;
                }
                let along = if normal.x != 0.0 { Vector::X } else { Vector::Z };
                let asked = Vector::new(axis(input.strafe), 0.0, axis(input.forward)).dot(along);
                let wanted = if on && piloted { asked } else { 0.0 };
                memory.throttle += (wanted - memory.throttle).clamp(-ramp * TICK, ramp * TICK);
                let balanced = if normal.x != 0.0 { &sideways } else { &lengthwise };
                let level = memory.throttle * balanced.factor(id);
                let force = thrust * level * draw(&mut energy, power * TICK * level.abs());
                if balanced.one_sided {
                    unbalanced += arm(module.at).cross(along * force).y;
                } else {
                    push += along * force;
                }
            }
            Kind::Stabiliser { force, power } if on && piloted && force > 0.0 => {
                // Along each side of the ship nobody is ordering to move. Under gravity the lift sees to height.
                let speed = pose.rotation.inverse() * body.linvel();
                let free = |order: f64| if axis(order) == 0.0 { 1.0 } else { 0.0 };
                let height = if environment.gravity > 0.0 { 0.0 } else { free(input.vertical) };
                let drift = speed * Vector::new(free(input.strafe), height, free(input.forward));
                let brake = (drift * (-mass * 2.0)).clamp_length_max(force);
                let share = draw(&mut energy, power * TICK * brake.length() / force);
                body.add_force(pose.rotation * (brake * share), true);
            }
            Kind::Drive { charge, cooldown, power, max_mass } => {
                if !(on && piloted && input.travel) || memory.cooldown > 0.0 {
                    memory.charge = 0.0;
                } else if mass > max_mass {
                    memory.charge = 0.0;
                    happened(Event::TooHeavy { module: id });
                } else {
                    memory.charge += TICK * draw(&mut energy, power * TICK);
                    if memory.charge >= charge - 1e-9 {
                        memory.charge = 0.0;
                        memory.cooldown = cooldown;
                        happened(Event::Travel { module: id });
                    }
                }
            }
            Kind::Weapon { cooldown, energy: cost, recoil } => {
                // A shot is all or nothing.
                if on && piloted && input.fire && memory.cooldown <= 1e-9 && energy >= cost {
                    energy -= cost;
                    memory.cooldown = cooldown;
                    body.apply_impulse_at_point(toward * -recoil, at, true);
                    happened(Event::Fire { module: id, position: (at + toward).into(), direction: toward.into() });
                }
            }
            Kind::Oxygen { power, .. } | Kind::Containment { power, .. } => {
                memory.powered = on && draw(&mut energy, power * TICK) >= 1.0 - 1e-9;
            }
            _ => {}
        }
    }
    // What the engines that can turn the ship take when all of their turning is used.
    let drives: f64 = cargo
        .modules
        .values()
        .filter_map(|(m, _)| match m.kind {
            Kind::Engine { power, .. } if m.enabled && m.facing.normal()[1] == 0.0 => Some(power),
            _ => None,
        })
        .sum();
    // At the centre of mass, so that balanced engines never tip a ship.
    let along = body.linvel().dot((pose.rotation * push).normalize_or_zero()).max(0.0);
    let most = mass * (MAX_ACCELERATION + environment.drag * along);
    body.add_force(pose.rotation * push.clamp_length_max(most), true);

    if let Some((turn, level, share, gyroscopes)) = helm {
        if share > 0.0 {
            let up = pose.rotation * Vector::Y;
            let mut upward = Vector::Y;
            // With nothing under one side, a ship in the air goes down leaning that way. On the ground it
            // settles level again, so that it can be set down and repaired.
            if !weightless && speed_up.abs() > 0.5 {
                if let Some(missing) = upright.missing {
                    let yaw = Rotation::from_rotation_y(f64::atan2((pose.rotation * Vector::Z).x, (pose.rotation * Vector::Z).z));
                    upward = (Vector::Y + yaw * missing * LEAN).normalize();
                }
            }
            // Turning towards +x from +z is a positive rotation about +y, at most one radian a second.
            // Levelling turns back the way the ship leans, no faster than that either.
            let lean = up.cross(upward).clamp_length_max(1.0);
            let order = axis(input.turn);
            // Engines that nothing balances spin the ship, no faster than it turns when ordered.
            let spun = if unbalanced == 0.0 { 0.0 } else { unbalanced.signum() };
            let wanted = Vector::new(lean.x, (order + spun).clamp(-1.0, 1.0), lean.z);
            // The torque that reaches the wanted turning in the response time, for this ship's inertia,
            // as far as the helm and the engines are strong enough.
            let inertia = blocks.reconstruct_inertia_matrix();
            let change = pose.rotation.inverse() * ((wanted - spin) / RESPONSE);
            let torque = pose.rotation * (inertia * change);
            // Turning as ordered takes engines on both sides. The helm can also stop a turn, but does not
            // fight engines that nothing balances.
            // Gyroscopes help them, and are no use without.
            // Those ahead and astern need both sides to turn it, a sideways one does it from either end.
            let engines = sideways.leverage + lengthwise.turning;
            let engines = if engines > 0.0 { engines + gyroscopes } else { 0.0 };
            let most = if order != 0.0 {
                engines + unbalanced.abs()
            } else if unbalanced != 0.0 {
                unbalanced.abs()
            } else {
                engines + turn
            };
            let mut yaw = torque.y.clamp(-most, most);
            if order != 0.0 && engines > 0.0 {
                yaw *= draw(&mut energy, drives * TICK * (yaw.abs() / engines).min(1.0));
            }
            let flat = Vector::new(torque.x, 0.0, torque.z).clamp_length_max(level);
            body.add_torque(flat + Vector::new(0.0, yaw, 0.0), true);
        }
    }
    cargo.made = made + std::mem::take(&mut cargo.received);
    cargo.used = stored - energy;
    cargo.energy = energy.min(room);
}

/// Which share of its strength each engine of one line may give without turning the ship.
#[derive(Default)]
struct Balance {
    factors: Vec<(u32, f64)>,
    /// The strength of them all at those shares.
    strength: f64,
    /// The torque they can turn the ship with when asked, which takes engines on both sides.
    turning: f64,
    /// The torque of them all, whichever way each turns the ship.
    leverage: f64,
    /// All on one side with nothing in the middle: they only turn the ship.
    one_sided: bool,
    /// The side that has none, in the ship's frame.
    missing: Option<Vector>,
}

impl Balance {
    fn factor(&self, id: u32) -> f64 {
        self.factors.iter().find(|(engine, _)| *engine == id).map_or(0.0, |(_, factor)| *factor)
    }
}

/// Holds engines back until what is left does not turn the ship about any of the `sides` axes, keeping as
/// much as it can. An engine is its number, its thrust and where it is from the centre of mass.
fn balance(engines: &[(u32, f64, Vector)], sides: &[usize]) -> Balance {
    let mut found = Balance::default();
    // How hard each engine turns the ship about each axis at full thrust; those in the middle do not.
    let moments: Vec<Vec<f64>> = sides
        .iter()
        .map(|&side| {
            let offset = |at: &Vector| at.to_array()[side];
            engines.iter().map(|(_, thrust, at)| if offset(at).abs() <= CENTRE { 0.0 } else { thrust * offset(at) }).collect()
        })
        .collect();
    for (row, &side) in moments.iter().zip(sides) {
        let low: f64 = row.iter().filter(|m| **m < 0.0).map(|m| -m).sum();
        let high: f64 = row.iter().filter(|m| **m > 0.0).sum();
        found.turning += 2.0 * low.min(high);
        found.leverage += low + high;
        if low.min(high) == 0.0 && low.max(high) > 0.0 && row.iter().all(|m| *m != 0.0) {
            found.one_sided = true;
            let mut missing = [0.0; 3];
            missing[side] = if low > high { 1.0 } else { -1.0 };
            found.missing = Some(Vector::from(missing));
        }
    }
    // In turn onto the shares that do not turn the ship, and back within none to full.
    let mut factors = vec![1.0; engines.len()];
    if !found.one_sided {
        // The rows made square to each other, so that taking them out one after another is exact.
        let mut square: Vec<Vec<f64>> = Vec::new();
        for row in &moments {
            let mut row = row.clone();
            for other in &square {
                take_out(&mut row, other);
            }
            if row.iter().map(|m| m * m).sum::<f64>() > 1e-6 {
                square.push(row);
            }
        }
        for _ in 0..ROUNDS {
            for row in &square {
                take_out(&mut factors, row);
            }
            factors.iter_mut().for_each(|factor| *factor = factor.clamp(0.0, 1.0));
        }
    }
    found.strength = engines.iter().zip(&factors).map(|((_, thrust, _), factor)| thrust * factor).sum();
    found.factors = engines.iter().zip(&factors).map(|((id, _, _), factor)| (*id, *factor)).collect();
    found
}

/// Removes from `from` what of it lies along `along`.
fn take_out(from: &mut [f64], along: &[f64]) {
    let length: f64 = along.iter().map(|v| v * v).sum();
    let share = from.iter().zip(along).map(|(a, b)| a * b).sum::<f64>() / length;
    from.iter_mut().zip(along).for_each(|(a, b)| *a -= share * b);
}
