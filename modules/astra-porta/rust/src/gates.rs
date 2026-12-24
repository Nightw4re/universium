//! The gates of a world and what happens between them, on the rules of [`crate::rules`]. The game is behind
//! [`World`], so that all of it can be tested without one.

use std::collections::{HashMap, HashSet};

use crate::rules::address;
use crate::rules::connection::{CloseReason, Link, Reservations};
use crate::rules::energy::{Costs, EnergyBuffer, Point};
use crate::rules::geometry::{Cell, GateShape, Limits, Pos, Status, scan};
use crate::rules::passage::{self, Basis, Vec3};
use crate::rules::security::{Access, KeyRing, Permission, RateLimit};

pub const LIMITS: Limits = Limits { span: 32, area: 1024, blocks: 256 };
/// Two seconds for every character of the address, as on NeoForge.
pub const DIAL_TICKS: u64 = address::LENGTH as u64 * 40;
pub const IDLE_TICKS: u64 = 1200;
pub const MAX_TICKS: u64 = 6000;
/// How long the chunks of a destination may take to arrive.
pub const LOAD_TICKS: u64 = 600;
/// Chunks held around a Core, enough for the widest opening.
const HOLD_RADIUS: i32 = 2;
/// What a Core stores, and takes in per tick.
pub const CAPACITY: i64 = 50_000_000;
pub const INPUT: i64 = 1_000_000;
/// The share of what the origin pays that arrives at the destination, in percent.
pub const TRANSFER: i64 = 50;
pub const SHIELD_CAPACITY: i64 = 10_000_000;
/// Per second, and per traveller turned away.
pub const SHIELD_UPKEEP: i64 = 100_000;
pub const SHIELD_IMPACT: i64 = 50_000;

/// A traveller: a player or another entity.
#[derive(Clone, Copy)]
pub struct Body {
    pub id: u128,
    pub feet: Vec3,
    pub width: f64,
    pub height: f64,
    /// Blocks a tick; a player's is known to their client alone and stays with them.
    pub velocity: Vec3,
    /// Whether it is, or carries, a player: only that lets the destination close the gate.
    pub player: bool,
}

/// How far around an opening travellers are watched.
const REACH: f64 = 4.0;

/// Who asks: a player, or none for the server's console, which may do everything.
pub type Actor = Option<u128>;

fn may(gate: &Gate, actor: Actor, permission: Permission) -> bool {
    actor.is_none_or(|player| gate.access.may(player, permission))
}

pub trait World {
    fn cell(&self, dimension: &str, pos: Pos) -> Cell;
    /// Whoever is in that box.
    fn travellers(&mut self, dimension: &str, min: Vec3, max: Vec3) -> Vec<Body>;
    /// Whether a body of that size fits there.
    fn free(&self, dimension: &str, feet: Vec3, width: f64, height: f64) -> bool;
    /// Sends a traveller of `from` on; false where the game would not move them.
    fn teleport(&mut self, id: u128, from: &str, dimension: &str, feet: Vec3, velocity: Vec3) -> bool;
    /// Keeps a chunk loaded for one connection, or lets it go.
    fn hold(&mut self, dimension: &str, chunk: [i32; 2], connection: u128, held: bool);
    /// The energy in the Core there, none where it is not loaded.
    fn energy(&self, dimension: &str, core: Pos) -> i64;
    fn set_energy(&mut self, dimension: &str, core: Pos, energy: i64);
}

/// Takes all of it from the Core of a gate or nothing.
fn pay(world: &mut impl World, gate: &Gate, amount: i64) -> bool {
    let stored = world.energy(&gate.dimension, gate.core);
    if stored < amount {
        return false;
    }
    world.set_energy(&gate.dimension, gate.core, stored - amount);
    true
}

/// What fits of it arrives.
fn give(world: &mut impl World, gate: &Gate, amount: i64) {
    let stored = world.energy(&gate.dimension, gate.core);
    world.set_energy(&gate.dimension, gate.core, stored.saturating_add(amount).min(CAPACITY));
}

/// Where a dimension lies in the virtual universe; unknown ones share a place.
/// The share of what a connection took that reaches its destination.
fn arrive(world: &mut impl World, gates: &mut [Gate], connection: &Connection, amount: i64) {
    if gates[connection.origin].dimension == gates[connection.destination].dimension {
        give(world, &gates[connection.destination], amount);
    } else {
        let gate = &mut gates[connection.destination];
        gate.pending = (gate.pending + amount).min(CAPACITY);
    }
}

fn point(dimension: &str) -> Point<'static> {
    let at = match dimension {
        "minecraft:overworld" => [0.0, 0.0, 0.0],
        "minecraft:the_nether" => [1.0, 0.0, 0.0],
        "minecraft:the_end" => [0.0, 3.0, 0.0],
        _ => [4.0, 4.0, 4.0],
    };
    Point { galaxy: "home", at }
}

fn cost(from: &Gate, to: &Gate, area: usize) -> i64 {
    let costs = Costs::default();
    if from.dimension != to.dimension {
        return costs.between_dimensions(&point(&from.dimension), &point(&to.dimension), area, 0);
    }
    let d = [to.core.x - from.core.x, to.core.y - from.core.y, to.core.z - from.core.z];
    let blocks = d.iter().map(|&v| f64::from(v) * f64::from(v)).sum::<f64>().sqrt();
    costs.same_dimension(blocks, area, 0)
}

fn hold(world: &mut impl World, gate: &Gate, connection: u128, held: bool) {
    for x in -HOLD_RADIUS..=HOLD_RADIUS {
        for z in -HOLD_RADIUS..=HOLD_RADIUS {
            let chunk = [(gate.core.x >> 4) + x, (gate.core.z >> 4) + z];
            world.hold(&gate.dimension, chunk, connection, held);
        }
    }
}

pub struct Gate {
    pub address: String,
    pub dimension: String,
    pub core: Pos,
    pub access: Access,
    pub keys: KeyRing,
    pub shield_on: bool,
    /// Charged from the Core while the shield is on; not saved, so a restart empties it.
    pub shield: EnergyBuffer,
    /// Energy that came from another dimension; its Core is written in the tick of its own level. Not saved.
    pending: i64,
}

impl Gate {
    fn new(address: String, dimension: &str, core: Pos) -> Gate {
        Gate {
            address,
            dimension: dimension.to_string(),
            core,
            access: Access::default(),
            keys: KeyRing::default(),
            shield_on: false,
            shield: EnergyBuffer::new(SHIELD_CAPACITY),
            pending: 0,
        }
    }

    fn line(&self) -> String {
        let list = |items: Vec<String>| if items.is_empty() { "-".to_string() } else { items.join(",") };
        let owner = self.access.owner.map_or("-".to_string(), |o| o.to_string());
        let mut members: Vec<String> = self.access.members().map(|m| m.to_string()).collect();
        members.sort();
        let keys = list(self.keys.entries().map(|(name, secret)| format!("{name}={secret}")).collect());
        format!(
            "{} {} {} {} {} {owner} {} {} {} {keys}\n",
            self.dimension,
            self.address,
            self.core.x,
            self.core.y,
            self.core.z,
            u8::from(self.access.open),
            u8::from(self.shield_on),
            list(members),
        )
    }

    fn parse(line: &str) -> Option<Gate> {
        let parts: Vec<&str> = line.split(' ').collect();
        let [dimension, name, x, y, z, owner, open, shield, members, keys] = parts[..] else {
            return None;
        };
        let core = Pos::new(x.parse().ok()?, y.parse().ok()?, z.parse().ok()?);
        let mut gate = Gate::new(address::parse(name)?, dimension, core);
        gate.access.owner = owner.parse().ok();
        gate.access.open = open == "1";
        gate.shield_on = shield == "1";
        for member in members.split(',').filter_map(|m| m.parse().ok()) {
            gate.access.grant(member, visitor());
        }
        for (name, secret) in keys.split(',').filter_map(|k| k.split_once('=')) {
            gate.keys.restore(name, secret);
        }
        Some(gate)
    }
}

/// What a player let in by the owner may do.
pub fn visitor() -> HashSet<Permission> {
    [Permission::Operate, Permission::Dial, Permission::Close, Permission::Scout].into()
}

#[derive(Debug, PartialEq, Eq)]
pub enum Refusal {
    NotAGate(Status),
    UnknownAddress,
    OwnAddress,
    Busy,
    Denied,
    NoEnergy,
    NotConnected,
    WrongKey,
    TooOften,
}

struct Connection {
    origin: usize,
    destination: usize,
    link: Link,
    open_at: u64,
    /// Whether the dialing is over and both ends were found whole.
    open: bool,
    /// Where each player near the gate was a tick ago.
    seen: HashMap<u128, Vec3>,
    /// What opening it costs.
    cost: i64,
    next_upkeep: u64,
    /// Whether a key of the destination lets travellers through its shield.
    unlocked: bool,
}

pub struct Gates {
    pub gates: Vec<Gate>,
    reservations: Reservations,
    connections: Vec<Connection>,
    unlocks: RateLimit,
}

impl Default for Gates {
    fn default() -> Self {
        Gates {
            gates: Vec::new(),
            reservations: Reservations::default(),
            connections: Vec::new(),
            unlocks: RateLimit::new(5, 200),
        }
    }
}

fn shape(world: &impl World, gate: &Gate) -> Result<GateShape, Status> {
    let result = scan(|p| world.cell(&gate.dimension, p), gate.core, LIMITS);
    match result.shape {
        Some(shape) if result.status == Status::Ok => Ok(shape),
        _ => Err(result.status),
    }
}

impl Gates {
    /// The address of the gate with its Core there, made on first use.
    pub fn register(
        &mut self,
        world: &impl World,
        dimension: &str,
        core: Pos,
        actor: Actor,
        random: impl FnMut(usize) -> usize,
    ) -> Result<String, Refusal> {
        let found = self.gates.iter().find(|g| g.dimension == dimension && g.core == core);
        if let Some(gate) = found {
            return Ok(gate.address.clone());
        }
        let mut gate = Gate::new(String::new(), dimension, core);
        gate.access.owner = actor;
        shape(world, &gate).map_err(Refusal::NotAGate)?;
        gate.address = address::generate(random, |a| self.gates.iter().any(|g| g.address == a));
        let made = gate.address.clone();
        self.gates.push(gate);
        Ok(made)
    }

    /// Starts dialing from the gate with its Core there.
    pub fn dial(
        &mut self,
        world: &mut impl World,
        dimension: &str,
        core: Pos,
        target: &str,
        actor: Actor,
        now: u64,
    ) -> Result<(), Refusal> {
        let origin = self.gates.iter().position(|g| g.dimension == dimension && g.core == core);
        let origin = origin.ok_or(Refusal::NotAGate(Status::NoCore))?;
        let target = address::parse(target).ok_or(Refusal::UnknownAddress)?;
        let destination = self.gates.iter().position(|g| g.address == target).ok_or(Refusal::UnknownAddress)?;
        if origin == destination {
            return Err(Refusal::OwnAddress);
        }
        // The destination may not be loaded yet; it is looked at when the dialing is over.
        let opening = shape(world, &self.gates[origin]).map_err(Refusal::NotAGate)?;
        if !may(&self.gates[origin], actor, Permission::Dial) {
            return Err(Refusal::Denied);
        }
        let cost = cost(&self.gates[origin], &self.gates[destination], opening.area());
        if world.energy(&self.gates[origin].dimension, self.gates[origin].core) < cost {
            return Err(Refusal::NoEnergy);
        }
        let (from, to) = (origin as u128, destination as u128);
        if !self.reservations.dial(from) {
            return Err(Refusal::Busy);
        }
        if !self.reservations.connect(from, to) {
            self.reservations.release(from);
            return Err(Refusal::Busy);
        }
        hold(world, &self.gates[origin], from, true);
        hold(world, &self.gates[destination], from, true);
        self.connections.push(Connection {
            origin,
            destination,
            link: Link::new(now + DIAL_TICKS),
            open_at: now + DIAL_TICKS,
            open: false,
            seen: HashMap::new(),
            cost,
            next_upkeep: 0,
            unlocked: false,
        });
        Ok(())
    }

    /// The gates of one dimension as text, a line each.
    pub fn save(&self, dimension: &str) -> String {
        self.gates.iter().filter(|g| g.dimension == dimension).map(Gate::line).collect()
    }

    /// Takes in what [`Gates::save`] wrote; a line that is not a gate of this dimension, or one already known, is
    /// passed over.
    pub fn load(&mut self, dimension: &str, text: &str) {
        for gate in text.lines().filter_map(Gate::parse) {
            let known = |g: &Gate| g.address == gate.address || (g.dimension == dimension && g.core == gate.core);
            if gate.dimension == dimension && !self.gates.iter().any(known) {
                self.gates.push(gate);
            }
        }
    }

    fn at(&self, dimension: &str, core: Pos) -> Option<usize> {
        self.gates.iter().position(|g| g.dimension == dimension && g.core == core)
    }

    /// The gate there, when the player may do that with it.
    pub fn permitted(
        &mut self,
        dimension: &str,
        core: Pos,
        actor: Actor,
        permission: Permission,
    ) -> Result<&mut Gate, Refusal> {
        let index = self.at(dimension, core).ok_or(Refusal::NotAGate(Status::NoCore))?;
        let gate = &mut self.gates[index];
        if may(gate, actor, permission) { Ok(gate) } else { Err(Refusal::Denied) }
    }

    /// Lets the travellers of the open connection from there through the shield of its destination.
    pub fn unlock(&mut self, dimension: &str, core: Pos, secret: &str, player: u128, now: u64) -> Result<(), Refusal> {
        self.permitted(dimension, core, Some(player), Permission::Operate)?;
        let origin = self.at(dimension, core);
        let index = self.connections.iter().position(|c| Some(c.origin) == origin).ok_or(Refusal::NotConnected)?;
        if !self.unlocks.allow(player, now) {
            return Err(Refusal::TooOften);
        }
        if !self.gates[self.connections[index].destination].keys.matches(secret) {
            return Err(Refusal::WrongKey);
        }
        self.connections[index].unlocked = true;
        Ok(())
    }

    /// Closes by hand. The destination may only once a player has come through.
    pub fn close(&mut self, world: &mut impl World, dimension: &str, core: Pos, actor: Actor) -> Result<(), Refusal> {
        self.permitted(dimension, core, actor, Permission::Close)?;
        let gate = self.at(dimension, core);
        let end = |c: &Connection| Some(c.origin) == gate || Some(c.destination) == gate;
        let index = self.connections.iter().position(end).ok_or(Refusal::NotConnected)?;
        let connection = &self.connections[index];
        if actor.is_some() && Some(connection.destination) == gate && !connection.link.has_successful_player_transit() {
            return Err(Refusal::Denied);
        }
        self.drop_connection(index, world);
        Ok(())
    }

    fn drop_connection(&mut self, index: usize, world: &mut impl World) {
        let connection = self.connections.remove(index);
        let id = connection.origin as u128;
        self.reservations.release(id);
        hold(world, &self.gates[connection.origin], id, false);
        hold(world, &self.gates[connection.destination], id, false);
    }

    /// Once a second: every shield that is on fills from its Core and pays for itself.
    fn shields(&mut self, world: &mut impl World, dimension: &str) {
        for gate in self.gates.iter_mut().filter(|g| g.shield_on && g.dimension == dimension) {
            if world.cell(&gate.dimension, gate.core) != Cell::Core {
                continue;
            }
            let room = (gate.shield.capacity() - gate.shield.amount()).min(INPUT);
            let charge = room.min(world.energy(&gate.dimension, gate.core));
            if charge > 0 && pay(world, gate, charge) {
                gate.shield.add(charge);
            }
            gate.shield.take(SHIELD_UPKEEP.min(gate.shield.amount()));
        }
    }

    #[cfg(test)]
    fn open(&self) -> usize {
        self.connections.len()
    }

    /// Carries travellers through the open gates that start in that dimension, and closes those whose time is over or
    /// whose construction broke.
    pub fn tick(&mut self, world: &mut impl World, dimension: &str, now: u64) -> Vec<CloseReason> {
        for gate in self.gates.iter_mut().filter(|g| g.pending > 0 && g.dimension == dimension) {
            if world.cell(&gate.dimension, gate.core) == Cell::Core {
                let amount = std::mem::take(&mut gate.pending);
                give(world, gate, amount);
            }
        }
        if now % 20 == 0 {
            self.shields(world, dimension);
        }
        let mut closed = Vec::new();
        let mut index = 0;
        while index < self.connections.len() {
            if self.gates[self.connections[index].origin].dimension != dimension {
                index += 1;
                continue;
            }
            match self.step(index, world, now) {
                None => index += 1,
                Some(reason) => {
                    self.drop_connection(index, world);
                    closed.push(reason);
                }
            }
        }
        closed
    }

    fn step(&mut self, index: usize, world: &mut impl World, now: u64) -> Option<CloseReason> {
        let connection = &mut self.connections[index];
        if now < connection.open_at {
            return None;
        }
        if !connection.open {
            let ends = [connection.origin, connection.destination];
            match ends.map(|end| shape(world, &self.gates[end]).err()) {
                [None, None] => {
                    if !pay(world, &self.gates[connection.origin], connection.cost) {
                        return Some(CloseReason::NoEnergy);
                    }
                    arrive(world, &mut self.gates, connection, connection.cost / 100 * TRANSFER);
                    connection.open = true;
                    connection.link = Link::new(now);
                    connection.next_upkeep = now + 20;
                }
                errors if errors.iter().flatten().all(|e| *e == Status::Unavailable) => {
                    return (now >= connection.open_at + LOAD_TICKS).then_some(CloseReason::Unavailable);
                }
                _ => return Some(CloseReason::Damaged),
            }
        }
        if let Some(reason) = connection.link.expired(now, IDLE_TICKS, MAX_TICKS) {
            return Some(reason);
        }
        if now >= connection.next_upkeep {
            let upkeep = Costs::default().upkeep_per_second(connection.cost);
            if !pay(world, &self.gates[connection.origin], upkeep) {
                return Some(CloseReason::NoEnergy);
            }
            arrive(world, &mut self.gates, connection, upkeep / 100 * TRANSFER);
            connection.next_upkeep = now + 20;
        }
        let origin = &self.gates[connection.origin];
        let destination = &self.gates[connection.destination];
        let mut turned_away = 0;
        let (Ok(from), Ok(to)) = (shape(world, origin), shape(world, destination)) else {
            return Some(CloseReason::Damaged);
        };
        let corner = |u: i32, v: i32, w: i32| passage::vec(from.plane, f64::from(u), f64::from(v), f64::from(w));
        let low = corner(from.u_min, from.v_min, from.w);
        let high = corner(from.u_min + from.width, from.v_min + from.height, from.w + 1);
        let bodies = world.travellers(&origin.dimension, low.map(|c| c - REACH), high.map(|c| c + REACH));
        // Only who was seen a tick ago has a path; one who left and came back starts anew.
        let mut before_all = std::mem::take(&mut connection.seen);
        for body in bodies {
            let middle = [body.feet[0], body.feet[1] + body.height / 2.0, body.feet[2]];
            connection.seen.insert(body.id, middle);
            let Some(before) = before_all.remove(&body.id) else {
                continue;
            };
            let Some((sign, _)) = passage::crossing(&from, before, middle) else {
                continue;
            };
            if destination.shield_on && destination.shield.amount() > 0 && !connection.unlocked {
                turned_away += 1;
                continue;
            }
            let enter = Basis::of(from.plane, sign);
            let relative = passage::relative(&from, &enter, body.feet, body.height);
            let free = |feet| world.free(&destination.dimension, feet, body.width, body.height);
            // Out of the other gate on the side that faces the same way, or the other one when that is walled up.
            let exit = [sign, -sign].into_iter().find_map(|side| {
                passage::exit(&to, side, relative, body.width, body.height, free).map(|feet| (feet, side))
            });
            let Some((feet, side)) = exit else {
                continue;
            };
            let velocity = enter.carry(body.velocity, &Basis::of(to.plane, side));
            if world.teleport(body.id, &origin.dimension, &destination.dimension, feet, velocity) {
                connection.seen.remove(&body.id);
                connection.link.transit(now, body.player);
            }
        }
        let shield = &mut self.gates[connection.destination].shield;
        shield.take((SHIELD_IMPACT * turned_away).min(shield.amount()));
        None
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    /// Gates of 3 by 3 at x 0 and x 20, and one player.
    struct Fake {
        cells: HashMap<Pos, Cell>,
        player: Body,
        moved: Option<Vec3>,
        velocity: Vec3,
        gone: bool,
        held: std::collections::HashSet<[i32; 2]>,
        far_unloaded: bool,
        energy: HashMap<Pos, i64>,
    }

    impl Fake {
        fn new() -> Fake {
            let mut cells = HashMap::new();
            for x in [0, 20] {
                for (row, line) in [" NNN ", "N...N", "N...N", "N...F", " FCF "].iter().enumerate() {
                    for (column, mark) in line.chars().enumerate() {
                        let cell = match mark {
                            'N' => Cell::Node,
                            'F' => Cell::Frame,
                            'C' => Cell::Core,
                            _ => Cell::Empty,
                        };
                        cells.insert(Pos::new(x + column as i32, 4 - row as i32, 0), cell);
                    }
                }
            }
            let player = Body { id: 7, feet: [2.5, 1.0, -1.0], width: 0.6, height: 1.8, velocity: [0.0; 3], player: true };
            Fake { cells, player, moved: None, velocity: [0.0; 3], gone: false, held: Default::default(), far_unloaded: false, energy: [(A, CAPACITY), (B, 0)].into() }
        }
    }

    impl World for Fake {
        fn cell(&self, _: &str, pos: Pos) -> Cell {
            if self.far_unloaded && pos.x >= 16 {
                return Cell::Unloaded;
            }
            self.cells.get(&pos).copied().unwrap_or(Cell::Empty)
        }

        fn travellers(&mut self, _: &str, _: Vec3, _: Vec3) -> Vec<Body> {
            if self.gone { Vec::new() } else { vec![self.player] }
        }

        fn free(&self, _: &str, _: Vec3, _: f64, _: f64) -> bool {
            true
        }

        fn teleport(&mut self, _: u128, _: &str, _: &str, feet: Vec3, velocity: Vec3) -> bool {
            self.moved = Some(feet);
            self.velocity = velocity;
            true
        }

        fn energy(&self, _: &str, core: Pos) -> i64 {
            self.energy.get(&core).copied().unwrap_or(0)
        }

        fn set_energy(&mut self, _: &str, core: Pos, energy: i64) {
            self.energy.insert(core, energy);
        }

        fn hold(&mut self, _: &str, chunk: [i32; 2], _: u128, held: bool) {
            if held {
                self.held.insert(chunk);
            } else {
                self.held.remove(&chunk);
            }
        }
    }

    const A: Pos = Pos::new(2, 0, 0);
    const B: Pos = Pos::new(22, 0, 0);
    /// Owner of both test gates, and someone else.
    const OWNER: u128 = 7;
    const OTHER: u128 = 8;
    const HERE: &str = "minecraft:overworld";

    fn two(world: &Fake) -> (Gates, String) {
        let mut gates = Gates::default();
        let mut n = 0;
        let mut random = |most: usize| {
            n += 1;
            n % most
        };
        gates.register(world, HERE, A, Some(OWNER), &mut random).unwrap();
        let to = gates.register(world, HERE, B, Some(OWNER), &mut random).unwrap();
        (gates, to)
    }

    #[test]
    fn a_player_walks_from_one_gate_to_the_other() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        gates.dial(&mut world, "minecraft:overworld", A, &to, Some(OWNER), 0).unwrap();
        gates.tick(&mut world, HERE, DIAL_TICKS);
        world.player.feet = [2.5, 1.0, 0.6];
        gates.tick(&mut world, HERE, DIAL_TICKS + 1);
        let feet = world.moved.expect("teleported");
        assert!((feet[0] - 22.5).abs() < 0.01 && feet[2] > 1.0, "{feet:?}");
        assert_eq!(gates.tick(&mut world, HERE, DIAL_TICKS + 1 + IDLE_TICKS), [CloseReason::Idle]);
        assert_eq!(gates.open(), 0);
    }

    #[test]
    fn an_unloaded_destination_is_held_and_waited_for() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        world.far_unloaded = true;
        gates.dial(&mut world, "minecraft:overworld", A, &to, Some(OWNER), 0).unwrap();
        assert!(world.held.contains(&[1, 0]) && world.held.contains(&[0, 0]));
        assert_eq!(gates.tick(&mut world, HERE, DIAL_TICKS), []);
        world.far_unloaded = false;
        assert_eq!(gates.tick(&mut world, HERE, DIAL_TICKS + 100), []);
        assert_eq!(gates.tick(&mut world, HERE, DIAL_TICKS + 100 + IDLE_TICKS), [CloseReason::Idle]);
        assert!(world.held.is_empty());
        world.far_unloaded = true;
        gates.dial(&mut world, "minecraft:overworld", A, &to, Some(OWNER), 0).unwrap();
        assert_eq!(gates.tick(&mut world, HERE, DIAL_TICKS + LOAD_TICKS), [CloseReason::Unavailable]);
        assert!(world.held.is_empty());
    }

    fn walk(gates: &mut Gates, world: &mut Fake, at: u64) {
        world.moved = None;
        world.player.feet = [2.5, 1.0, -1.0];
        gates.tick(world, HERE, at);
        world.player.feet = [2.5, 1.0, 0.6];
        gates.tick(world, HERE, at + 1);
    }

    #[test]
    fn opening_and_upkeep_cost_energy_and_a_share_arrives() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        world.energy.insert(A, 0);
        assert_eq!(gates.dial(&mut world, HERE, A, &to, Some(OWNER), 0), Err(Refusal::NoEnergy));
        world.energy.insert(A, CAPACITY);
        gates.dial(&mut world, HERE, A, &to, Some(OWNER), 0).unwrap();
        assert_eq!(world.energy[&A], CAPACITY, "charged only when it opens");
        gates.tick(&mut world, HERE, DIAL_TICKS);
        let paid = CAPACITY - world.energy[&A];
        assert!(paid > 2_000_000 && world.energy[&B] == paid / 100 * TRANSFER, "{paid}");
        gates.tick(&mut world, HERE, DIAL_TICKS + 20);
        assert!(CAPACITY - world.energy[&A] > paid);
        world.energy.insert(A, 0);
        assert_eq!(gates.tick(&mut world, HERE, DIAL_TICKS + 40), [CloseReason::NoEnergy]);
    }

    #[test]
    fn strangers_are_kept_out_until_let_in() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        assert_eq!(gates.dial(&mut world, HERE, A, &to, Some(OTHER), 0), Err(Refusal::Denied));
        assert!(gates.permitted(HERE, A, Some(OTHER), Permission::Configure).is_err());
        gates.permitted(HERE, A, Some(OWNER), Permission::Configure).unwrap().access.grant(OTHER, visitor());
        assert!(gates.permitted(HERE, A, Some(OTHER), Permission::Configure).is_err());
        gates.dial(&mut world, HERE, A, &to, Some(OTHER), 0).unwrap();
        assert_eq!(gates.close(&mut world, HERE, B, Some(OWNER)), Err(Refusal::Denied), "nobody has come through");
        gates.tick(&mut world, HERE, DIAL_TICKS);
        walk(&mut gates, &mut world, DIAL_TICKS + 1);
        assert_eq!(gates.close(&mut world, HERE, B, Some(OWNER)), Ok(()));
        assert!(gates.open() == 0 && world.held.is_empty());
    }

    #[test]
    fn a_shield_turns_travellers_away_until_a_key_is_given() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        let gate = gates.permitted(HERE, B, Some(OWNER), Permission::Shield).unwrap();
        gate.shield_on = true;
        let secret = gate.keys.create("friend", |most| most - 1).unwrap();
        world.energy.insert(B, CAPACITY);
        gates.tick(&mut world, HERE, 20);
        assert_eq!(gates.gates[1].shield.amount(), INPUT - SHIELD_UPKEEP);
        gates.dial(&mut world, HERE, A, &to, Some(OWNER), 20).unwrap();
        let open = 20 + DIAL_TICKS;
        gates.tick(&mut world, HERE, open);
        let charged = gates.gates[1].shield.amount();
        walk(&mut gates, &mut world, open + 1);
        assert_eq!(world.moved, None);
        assert_eq!(gates.gates[1].shield.amount(), charged - SHIELD_IMPACT);
        assert_eq!(gates.unlock(HERE, A, "wrong", OWNER, open), Err(Refusal::WrongKey));
        gates.unlock(HERE, A, &secret, OWNER, open).unwrap();
        walk(&mut gates, &mut world, open + 3);
        assert!(world.moved.is_some());
        for _ in 0..3 {
            let _ = gates.unlock(HERE, A, "wrong", OWNER, open);
        }
        assert_eq!(gates.unlock(HERE, A, &secret, OWNER, open), Err(Refusal::TooOften));
        let mut again = Gates::default();
        again.load(HERE, &gates.save(HERE));
        assert!(again.gates[1].shield_on && again.gates[1].keys.matches(&secret));
    }

    #[test]
    fn saved_gates_come_back() {
        let world = Fake::new();
        let (gates, _) = two(&world);
        let mut again = Gates::default();
        again.load("minecraft:the_nether", &gates.save("minecraft:overworld"));
        assert!(again.gates.is_empty());
        again.load("minecraft:overworld", &(gates.save("minecraft:overworld") + "nonsense\n"));
        again.load("minecraft:overworld", &gates.save("minecraft:overworld"));
        assert_eq!(again.save(HERE), gates.save(HERE));
        assert_eq!(gates.save("minecraft:the_nether"), "");
    }

    #[test]
    fn nothing_passes_while_dialing_and_damage_closes() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        assert_eq!(gates.dial(&mut world, "minecraft:overworld", A, "0000000", Some(OWNER), 0), Err(Refusal::UnknownAddress));
        gates.dial(&mut world, "minecraft:overworld", A, &to, Some(OWNER), 0).unwrap();
        world.energy.insert(B, CAPACITY);
        assert_eq!(gates.dial(&mut world, "minecraft:overworld", B, &gates.gates[0].address.clone(), Some(OWNER), 0), Err(Refusal::Busy));
        world.player.feet = [2.5, 1.0, 0.6];
        gates.tick(&mut world, HERE, 1);
        assert_eq!(world.moved, None);
        world.cells.remove(&Pos::new(1, 4, 0));
        assert_eq!(gates.tick(&mut world, HERE, DIAL_TICKS), [CloseReason::Damaged]);
    }

    #[test]
    fn an_entity_travels_with_its_motion_but_is_no_player() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        world.player.player = false;
        world.player.velocity = [0.0, 0.0, 0.5];
        gates.dial(&mut world, HERE, A, &to, Some(OWNER), 0).unwrap();
        gates.tick(&mut world, HERE, DIAL_TICKS);
        world.player.feet = [2.5, 1.0, 0.6];
        gates.tick(&mut world, HERE, DIAL_TICKS + 1);
        assert!(world.moved.is_some());
        assert!((world.velocity[2] - 0.5).abs() < 1e-9, "{:?}", world.velocity);
        assert_eq!(gates.close(&mut world, HERE, B, Some(OWNER)), Err(Refusal::Denied));
        assert_eq!(gates.close(&mut world, HERE, B, None), Ok(()));
    }

    #[test]
    fn who_left_and_came_back_has_not_crossed() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        gates.dial(&mut world, HERE, A, &to, Some(OWNER), 0).unwrap();
        gates.tick(&mut world, HERE, DIAL_TICKS);
        world.gone = true;
        gates.tick(&mut world, HERE, DIAL_TICKS + 1);
        world.gone = false;
        world.player.feet = [2.5, 1.0, 0.6];
        gates.tick(&mut world, HERE, DIAL_TICKS + 2);
        assert_eq!(world.moved, None);
    }

    #[test]
    fn the_console_may_and_another_dimension_is_left_alone() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        assert_eq!(gates.dial(&mut world, HERE, A, &to, Some(OTHER), 0), Err(Refusal::Denied));
        gates.dial(&mut world, HERE, A, &to, None, 0).unwrap();
        assert_eq!(gates.tick(&mut world, "minecraft:the_nether", DIAL_TICKS + MAX_TICKS), []);
        assert_eq!(gates.open(), 1);
    }

    #[test]
    fn energy_for_another_dimension_waits_for_its_tick() {
        const FAR: &str = "minecraft:the_nether";
        let mut world = Fake::new();
        let mut gates = Gates::default();
        let mut n = 0;
        let mut random = |most: usize| {
            n += 1;
            n % most
        };
        gates.register(&world, HERE, A, None, &mut random).unwrap();
        let to = gates.register(&world, FAR, B, None, &mut random).unwrap();
        gates.dial(&mut world, HERE, A, &to, None, 0).unwrap();
        gates.tick(&mut world, HERE, DIAL_TICKS);
        assert_eq!(world.energy[&B], 0);
        gates.tick(&mut world, FAR, DIAL_TICKS);
        assert!(world.energy[&B] > 0);
    }
}
