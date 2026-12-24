//! The gates of a world and what happens between them, on the rules of [`crate::rules`]. The game is behind
//! [`World`], so that all of it can be tested without one.

use std::collections::HashMap;

use crate::rules::address;
use crate::rules::connection::{CloseReason, Link, Reservations};
use crate::rules::geometry::{Cell, GateShape, Limits, Pos, Status, scan};
use crate::rules::passage::{self, Basis, Vec3};

pub const LIMITS: Limits = Limits { span: 32, area: 1024, blocks: 256 };
/// Two seconds for every character of the address, as on NeoForge.
pub const DIAL_TICKS: u64 = address::LENGTH as u64 * 40;
pub const IDLE_TICKS: u64 = 1200;
pub const MAX_TICKS: u64 = 6000;
/// How long the chunks of a destination may take to arrive.
pub const LOAD_TICKS: u64 = 600;
/// Chunks held around a Core, enough for the widest opening.
const HOLD_RADIUS: i32 = 2;

/// A traveller: their feet, width and height.
#[derive(Clone, Copy)]
pub struct Body {
    pub id: u128,
    pub feet: Vec3,
    pub width: f64,
    pub height: f64,
}

pub trait World {
    fn cell(&self, dimension: &str, pos: Pos) -> Cell;
    fn players(&self, dimension: &str) -> Vec<Body>;
    /// Whether a body of that size fits there.
    fn free(&self, dimension: &str, feet: Vec3, width: f64, height: f64) -> bool;
    fn teleport(&mut self, player: u128, dimension: &str, feet: Vec3);
    /// Keeps a chunk loaded for one connection, or lets it go.
    fn hold(&mut self, dimension: &str, chunk: [i32; 2], connection: u128, held: bool);
}

fn hold(world: &mut impl World, gate: &Gate, connection: u128, held: bool) {
    for x in -HOLD_RADIUS..=HOLD_RADIUS {
        for z in -HOLD_RADIUS..=HOLD_RADIUS {
            let chunk = [(gate.core.x >> 4) + x, (gate.core.z >> 4) + z];
            world.hold(&gate.dimension, chunk, connection, held);
        }
    }
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Gate {
    pub address: String,
    pub dimension: String,
    pub core: Pos,
}

#[derive(Debug, PartialEq, Eq)]
pub enum Refusal {
    NotAGate(Status),
    UnknownAddress,
    OwnAddress,
    Busy,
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
}

#[derive(Default)]
pub struct Gates {
    pub gates: Vec<Gate>,
    reservations: Reservations,
    connections: Vec<Connection>,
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
        random: impl FnMut(usize) -> usize,
    ) -> Result<String, Refusal> {
        let found = self.gates.iter().find(|g| g.dimension == dimension && g.core == core);
        if let Some(gate) = found {
            return Ok(gate.address.clone());
        }
        let mut gate = Gate { address: String::new(), dimension: dimension.to_string(), core };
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
        shape(world, &self.gates[origin]).map_err(Refusal::NotAGate)?;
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
        });
        Ok(())
    }

    /// The gates of one dimension as text, one line each: dimension, address and Core position.
    pub fn save(&self, dimension: &str) -> String {
        let of_it = self.gates.iter().filter(|g| g.dimension == dimension);
        of_it.map(|g| format!("{} {} {} {} {}\n", g.dimension, g.address, g.core.x, g.core.y, g.core.z)).collect()
    }

    /// Takes in what [`Gates::save`] wrote; a line that is not a gate of this dimension, or one already known, is passed over.
    pub fn load(&mut self, dimension: &str, text: &str) {
        for line in text.lines() {
            let parts: Vec<&str> = line.split(' ').collect();
            let [of, name, x, y, z] = parts[..] else {
                continue;
            };
            let (Some(address), Ok(x), Ok(y), Ok(z)) = (address::parse(name), x.parse(), y.parse(), z.parse()) else {
                continue;
            };
            if of != dimension {
                continue;
            }
            let core = Pos::new(x, y, z);
            let known = |g: &Gate| g.address == address || (g.dimension == dimension && g.core == core);
            if !self.gates.iter().any(known) {
                self.gates.push(Gate { address, dimension: dimension.to_string(), core });
            }
        }
    }

    pub fn open(&self) -> usize {
        self.connections.len()
    }

    /// Carries players through the open gates and closes those whose time is over or whose construction broke.
    pub fn tick(&mut self, world: &mut impl World, now: u64) -> Vec<CloseReason> {
        let mut closed = Vec::new();
        let mut index = 0;
        while index < self.connections.len() {
            match self.step(index, world, now) {
                None => index += 1,
                Some(reason) => {
                    let connection = self.connections.remove(index);
                    let id = connection.origin as u128;
                    self.reservations.release(id);
                    hold(world, &self.gates[connection.origin], id, false);
                    hold(world, &self.gates[connection.destination], id, false);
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
                    connection.open = true;
                    connection.link = Link::new(now);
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
        let (origin, destination) = (&self.gates[connection.origin], &self.gates[connection.destination]);
        let (Ok(from), Ok(to)) = (shape(world, origin), shape(world, destination)) else {
            return Some(CloseReason::Damaged);
        };
        for body in world.players(&origin.dimension) {
            let middle = [body.feet[0], body.feet[1] + body.height / 2.0, body.feet[2]];
            let Some(before) = connection.seen.insert(body.id, middle) else {
                continue;
            };
            let Some((sign, _)) = passage::crossing(&from, before, middle) else {
                continue;
            };
            let relative = passage::relative(&from, &Basis::of(from.plane, sign), body.feet, body.height);
            let free = |feet| world.free(&destination.dimension, feet, body.width, body.height);
            // Out of the other gate on the side that faces the same way, or the other one when that is walled up.
            let feet = [sign, -sign]
                .into_iter()
                .find_map(|side| passage::exit(&to, side, relative, body.width, body.height, free));
            if let Some(feet) = feet {
                world.teleport(body.id, &destination.dimension, feet);
                connection.seen.remove(&body.id);
                connection.link.transit(now, true);
            }
        }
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
        held: std::collections::HashSet<[i32; 2]>,
        far_unloaded: bool,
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
            let player = Body { id: 7, feet: [2.5, 1.0, -1.0], width: 0.6, height: 1.8 };
            Fake { cells, player, moved: None, held: Default::default(), far_unloaded: false }
        }
    }

    impl World for Fake {
        fn cell(&self, _: &str, pos: Pos) -> Cell {
            if self.far_unloaded && pos.x >= 16 {
                return Cell::Unloaded;
            }
            self.cells.get(&pos).copied().unwrap_or(Cell::Empty)
        }

        fn players(&self, _: &str) -> Vec<Body> {
            vec![self.player]
        }

        fn free(&self, _: &str, _: Vec3, _: f64, _: f64) -> bool {
            true
        }

        fn teleport(&mut self, _: u128, _: &str, feet: Vec3) {
            self.moved = Some(feet);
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

    fn two(world: &Fake) -> (Gates, String) {
        let mut gates = Gates::default();
        let mut n = 0;
        let mut random = |most: usize| {
            n += 1;
            n % most
        };
        gates.register(world, "minecraft:overworld", A, &mut random).unwrap();
        let to = gates.register(world, "minecraft:overworld", B, &mut random).unwrap();
        (gates, to)
    }

    #[test]
    fn a_player_walks_from_one_gate_to_the_other() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        gates.dial(&mut world, "minecraft:overworld", A, &to, 0).unwrap();
        gates.tick(&mut world, DIAL_TICKS);
        world.player.feet = [2.5, 1.0, 0.6];
        gates.tick(&mut world, DIAL_TICKS + 1);
        let feet = world.moved.expect("teleported");
        assert!((feet[0] - 22.5).abs() < 0.01 && feet[2] > 1.0, "{feet:?}");
        assert_eq!(gates.tick(&mut world, DIAL_TICKS + 1 + IDLE_TICKS), [CloseReason::Idle]);
        assert_eq!(gates.open(), 0);
    }

    #[test]
    fn an_unloaded_destination_is_held_and_waited_for() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        world.far_unloaded = true;
        gates.dial(&mut world, "minecraft:overworld", A, &to, 0).unwrap();
        assert!(world.held.contains(&[1, 0]) && world.held.contains(&[0, 0]));
        assert_eq!(gates.tick(&mut world, DIAL_TICKS), []);
        world.far_unloaded = false;
        assert_eq!(gates.tick(&mut world, DIAL_TICKS + 100), []);
        assert_eq!(gates.tick(&mut world, DIAL_TICKS + 100 + IDLE_TICKS), [CloseReason::Idle]);
        assert!(world.held.is_empty());
        world.far_unloaded = true;
        gates.dial(&mut world, "minecraft:overworld", A, &to, 0).unwrap();
        assert_eq!(gates.tick(&mut world, DIAL_TICKS + LOAD_TICKS), [CloseReason::Unavailable]);
        assert!(world.held.is_empty());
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
        assert_eq!(again.gates, gates.gates);
        assert_eq!(gates.save("minecraft:the_nether"), "");
    }

    #[test]
    fn nothing_passes_while_dialing_and_damage_closes() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        assert_eq!(gates.dial(&mut world, "minecraft:overworld", A, "0000000", 0), Err(Refusal::UnknownAddress));
        gates.dial(&mut world, "minecraft:overworld", A, &to, 0).unwrap();
        assert_eq!(gates.dial(&mut world, "minecraft:overworld", B, &gates.gates[0].address.clone(), 0), Err(Refusal::Busy));
        world.player.feet = [2.5, 1.0, 0.6];
        gates.tick(&mut world, 1);
        assert_eq!(world.moved, None);
        world.cells.remove(&Pos::new(1, 4, 0));
        assert_eq!(gates.tick(&mut world, DIAL_TICKS), [CloseReason::Damaged]);
    }
}
