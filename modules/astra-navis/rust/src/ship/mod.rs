//! A ship as blocks with mass and modules fitted into them, moved by Rapier. No game types: the game
//! side gives it blocks, solid ground and orders, and takes back where the ship is and what happened.
//! One unit is one block. Compiled into the Horizon mod and into the library Java loads.

pub mod modules;
#[cfg(test)]
mod tests;

use std::collections::BTreeMap;

use rapier3d_f64::prelude::*;

pub use modules::{Facing, Kind, Module};

/// The game runs twenty ticks a second.
pub const TICK: f64 = 1.0 / 20.0;
/// Physics steps in a tick, so that fast ships do not pass through walls.
const SUBSTEPS: u32 = 4;

/// What surrounds a ship. Space is this with no gravity and no drag.
#[derive(Debug, Clone, Copy)]
pub struct Environment {
    pub gravity: f64,
    /// The share of speed and of turning lost in a second.
    pub drag: f64,
}

/// What the pilot asks for, each from -1 to 1.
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
}

#[derive(Debug, Clone, Copy, PartialEq)]
pub struct State {
    /// Where the origin of the ship's block grid is.
    pub position: [f64; 3],
    /// A quaternion: x, y, z, w.
    pub rotation: [f64; 4],
    pub velocity: [f64; 3],
    pub spin: [f64; 3],
    pub mass: f64,
    pub energy: f64,
    pub shield: f64,
}

/// What a module keeps between ticks.
#[derive(Debug, Clone, Copy, Default)]
struct Memory {
    throttle: f64,
    shield: f64,
    cooldown: f64,
    charge: f64,
}

pub struct Ship {
    environment: Environment,
    world: PhysicsWorld,
    body: RigidBodyHandle,
    hull: Option<ColliderHandle>,
    // Ordered maps, so that the order parts were added in changes nothing.
    blocks: BTreeMap<[i32; 3], f64>,
    modules: BTreeMap<u32, (Module, Memory)>,
    energy: f64,
}

impl Ship {
    /// A ship with its grid's origin at `position`. It has no shape until [`Ship::rebuild`].
    pub fn new(environment: Environment, position: [f64; 3]) -> Self {
        let mut world = PhysicsWorld::default();
        world.gravity = Vector::new(0.0, -environment.gravity, 0.0);
        world.integration_parameters.dt = TICK / f64::from(SUBSTEPS);
        let body = world.insert_body(
            RigidBodyBuilder::dynamic()
                .translation(position.into())
                .linear_damping(environment.drag)
                .angular_damping(environment.drag)
                .ccd_enabled(true)
                .can_sleep(false),
        );
        Ship { environment, world, body, hull: None, blocks: BTreeMap::new(), modules: BTreeMap::new(), energy: 0.0 }
    }

    pub fn set_block(&mut self, at: [i32; 3], mass: f64) {
        self.blocks.insert(at, mass.max(0.001));
    }

    /// Takes a block away with the modules in it. Call [`Ship::rebuild`] after the last change.
    pub fn remove_block(&mut self, at: [i32; 3]) {
        self.blocks.remove(&at);
        self.modules.retain(|_, (module, _)| module.at != at);
    }

    /// Fits a module, replacing one with the same id.
    pub fn fit(&mut self, module: Module) {
        self.modules.insert(module.id, (module, Memory::default()));
    }

    pub fn set_enabled(&mut self, id: u32, enabled: bool) {
        if let Some((module, _)) = self.modules.get_mut(&id) {
            module.enabled = enabled;
        }
    }

    /// Ground or a building the ship can hit.
    pub fn add_terrain(&mut self, min: [f64; 3], max: [f64; 3]) {
        let half = [0, 1, 2].map(|i| (max[i] - min[i]) / 2.0);
        let middle = [0, 1, 2].map(|i| (max[i] + min[i]) / 2.0);
        self.world.insert_collider(ColliderBuilder::cuboid(half[0], half[1], half[2]).translation(middle.into()), None);
    }

    /// Takes over the blocks: shape, mass, centre of mass and inertia.
    pub fn rebuild(&mut self) {
        if let Some(hull) = self.hull.take() {
            self.world.remove_collider(hull);
        }
        let cells: Vec<IVector> = self.blocks.keys().map(|&[x, y, z]| IVector::new(x.into(), y.into(), z.into())).collect();
        let mass: MassProperties = self
            .blocks
            .iter()
            .map(|(&[x, y, z], &mass)| {
                let middle = Vector::new(f64::from(x) + 0.5, f64::from(y) + 0.5, f64::from(z) + 0.5);
                let cube = MassProperties::from_cuboid(mass, Vector::splat(0.5));
                MassProperties { local_com: middle, ..cube }
            })
            .sum();
        if !cells.is_empty() {
            let hull = ColliderBuilder::voxels(Vector::splat(1.0), &cells).density(0.0);
            self.hull = Some(self.world.insert_collider(hull, Some(self.body)));
        }
        let body = &mut self.world.bodies[self.body];
        body.set_additional_mass_properties(mass, true);
        body.recompute_mass_properties_from_colliders(&self.world.colliders);
    }

    pub fn state(&self) -> State {
        let body = &self.world.bodies[self.body];
        let r = body.rotation();
        State {
            position: body.translation().into(),
            rotation: [r.x, r.y, r.z, r.w],
            velocity: body.linvel().into(),
            spin: body.angvel().into(),
            mass: self.blocks.values().sum(),
            energy: self.energy,
            shield: self.modules.values().map(|(_, memory)| memory.shield).sum(),
        }
    }

    /// Lets the shields take damage and returns what reaches the hull.
    pub fn damage(&mut self, amount: f64) -> f64 {
        let mut left = amount.max(0.0);
        for (module, memory) in self.modules.values_mut() {
            if module.enabled {
                let taken = left.min(memory.shield);
                memory.shield -= taken;
                left -= taken;
            }
        }
        left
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

    /// Advances one game tick.
    pub fn tick(&mut self, input: Input) -> Vec<Event> {
        let mut events = Vec::new();
        if self.blocks.is_empty() {
            return events;
        }
        let axis = |v: f64| if v.is_finite() { v.clamp(-1.0, 1.0) } else { 0.0 };

        // Power first: this tick's production joins the store, which holds no more than it can.
        let (mut made, mut room) = (0.0, 0.0);
        for (module, _) in self.modules.values().filter(|(m, _)| m.enabled) {
            if let Kind::Power { output, storage } = module.kind {
                made += output * TICK;
                room += storage;
            }
        }
        let mut energy = self.energy.min(room) + made;

        let helm = self.modules.values().find_map(|(m, _)| match m.kind {
            Kind::Helm { turn, level, power } if m.enabled => Some((turn, level, power)),
            _ => None,
        });
        // The helm is fed before anything else.
        let helm = helm.map(|(turn, level, power)| {
            let share = Self::draw(&mut energy, power * TICK);
            (turn * share, level * share, share)
        });
        let piloted = helm.is_some_and(|(_, _, share)| share > 0.0);

        let body = &mut self.world.bodies[self.body];
        body.reset_forces(true);
        body.reset_torques(true);
        let pose = *body.position();
        let mass = body.mass();
        let speed_up = body.linvel().y;
        let spin = body.angvel();

        // Who is fed first: lift, shields, engines, the drive, weapons; by id within a kind.
        let order = |kind: &Kind| match kind {
            Kind::Lift { .. } => 0,
            Kind::Shield { .. } => 1,
            Kind::Engine { .. } => 2,
            Kind::Drive { .. } => 3,
            _ => 4,
        };
        let mut ids: Vec<(u8, u32)> = self.modules.values().map(|(m, _)| (order(&m.kind), m.id)).collect();
        ids.sort_unstable();

        // What holding the weight and climbing as asked takes; each lift adds what it can.
        let climb = if piloted { axis(input.vertical) * 5.0 } else { 0.0 };
        let mut lift_wanted = if self.environment.gravity > 0.0 {
            (mass * (self.environment.gravity + (climb - speed_up) * 2.0)).max(0.0)
        } else {
            0.0
        };

        for (_, id) in ids {
            let Some((module, memory)) = self.modules.get_mut(&id) else { continue };
            let [x, y, z] = module.at.map(f64::from);
            let at = pose * Vector::new(x + 0.5, y + 0.5, z + 0.5);
            let normal = Vector::from(module.facing.normal());
            let toward = pose.rotation * normal;
            let on = module.enabled;
            memory.cooldown = (memory.cooldown - TICK).max(0.0);
            match module.kind {
                Kind::Lift { force, power } if on => {
                    let asked = lift_wanted.min(force);
                    let share = Self::draw(&mut energy, if force > 0.0 { power * TICK * asked / force } else { 0.0 });
                    lift_wanted -= asked * share;
                    // At the centre of mass, so that lift alone never tips a ship.
                    body.add_force(Vector::new(0.0, asked * share, 0.0), true);
                }
                Kind::Shield { capacity, recharge, power } => {
                    if !on {
                        memory.shield = 0.0;
                    } else if memory.shield < capacity {
                        let share = Self::draw(&mut energy, power * TICK);
                        memory.shield = (memory.shield + recharge * TICK * share).min(capacity);
                    }
                }
                Kind::Engine { thrust, ramp, power } => {
                    // Thrusters along an axis answer the order along that axis; space engines also up and down.
                    let order = Vector::new(axis(input.strafe), axis(input.vertical), axis(input.forward));
                    let wanted = if on && piloted { normal.dot(order).clamp(0.0, 1.0) } else { 0.0 };
                    memory.throttle += (wanted - memory.throttle).clamp(-ramp * TICK, ramp * TICK);
                    let share = Self::draw(&mut energy, power * TICK * memory.throttle);
                    body.add_force_at_point(toward * (thrust * memory.throttle * share), at, true);
                }
                Kind::Drive { charge, cooldown, power, max_mass } => {
                    if !(on && piloted && input.travel) || memory.cooldown > 0.0 {
                        memory.charge = 0.0;
                    } else if mass > max_mass {
                        memory.charge = 0.0;
                        events.push(Event::TooHeavy { module: id });
                    } else {
                        memory.charge += TICK * Self::draw(&mut energy, power * TICK);
                        if memory.charge >= charge - 1e-9 {
                            memory.charge = 0.0;
                            memory.cooldown = cooldown;
                            events.push(Event::Travel { module: id });
                        }
                    }
                }
                Kind::Weapon { cooldown, energy: cost, recoil } => {
                    // A shot is all or nothing.
                    if on && piloted && input.fire && memory.cooldown <= 1e-9 && energy >= cost {
                        energy -= cost;
                        memory.cooldown = cooldown;
                        body.apply_impulse_at_point(toward * -recoil, at, true);
                        events.push(Event::Fire { module: id, position: (at + toward).into(), direction: toward.into() });
                    }
                }
                _ => {}
            }
        }
        self.energy = energy.min(room);

        if let Some((turn, level, share)) = helm {
            if share > 0.0 {
                let up = pose.rotation * Vector::Y;
                // Turning towards +x from +z is a positive rotation about +y. The torque stops at the
                // wanted rate of one radian a second.
                let yaw = (axis(input.turn) - spin.y).clamp(-1.0, 1.0) * turn;
                let flat = Vector::new(spin.x, 0.0, spin.z);
                let righting = (up.cross(Vector::Y) - flat).clamp_length_max(1.0) * level;
                body.add_torque(Vector::new(0.0, yaw, 0.0) + righting, true);
            }
        }

        for _ in 0..SUBSTEPS {
            self.world.step();
        }
        events
    }
}
