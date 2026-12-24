//! The gates of a world and what happens between them, on the rules of [`crate::rules`]. The game is behind
//! [`World`], so that all of it can be tested without one.

use std::collections::{HashMap, HashSet};

use crate::rules::address;
use crate::rules::connection::{CloseReason, Link, Reservations};
use crate::rules::energy::{EnergyBuffer, Point};
use crate::colors::{self, COLORS};
use crate::camo::Wardrobe;
use crate::words::{self, Msg, raw, yes};
use crate::rules::geometry::{Limits, Cell, GateShape, Plane, Pos, Status, scan};
use crate::rules::passage::{self, Basis, Vec3};
use crate::rules::security::{Access, KeyRing, Permission, RateLimit};
use crate::reserved::{Built, Definition};
use crate::surface::Sheet;
use crate::settings::Settings;
use crate::upgrades::Upgrade;

pub const IDLE_TICKS: u64 = 1200;
pub const MAX_TICKS: u64 = 6000;
/// How long the chunks of a destination may take to arrive.
pub const LOAD_TICKS: u64 = 600;
/// Chunks held around a Core, enough for the widest opening.
const HOLD_RADIUS: i32 = 2;
/// What a Core stores, and takes in per tick.
pub const CAPACITY: i64 = 50_000_000;
pub const INPUT: i64 = 1_000_000;
/// What one input upgrade adds per tick.
const INPUT_UPGRADE: i64 = 10_000_000;
/// The share of what the origin pays that arrives at the destination, in percent.
pub const TRANSFER: i64 = 50;
pub const SHIELD_CAPACITY: i64 = 10_000_000;
/// What one shield capacitor adds.
const SHIELD_CAPACITOR: i64 = 50_000_000;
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
    /// Fills an opening with the portal surface, or takes it away when there are no rectangles.
    fn surface(&mut self, dimension: &str, gate: &str, color: usize, emissive: bool, plane: Plane,
        rectangles: &[(Pos, i32, i32)]) -> bool;
    /// Lays coloured glass over the lit blocks of a gate; taking its surface away takes this too.
    fn coat(&mut self, dimension: &str, gate: &str, tint: usize, glow: bool, blocks: &[Pos]) -> bool;
    /// Shows a block over the one there, or nothing any more.
    fn wear(&mut self, dimension: &str, pos: Pos, block: Option<&str>) -> bool;
    /// What threatens a traveller around that Core.
    fn dangers(&self, dimension: &str, core: Pos) -> Vec<&'static str>;
    /// A sound everyone near that place hears.
    fn play(&mut self, dimension: &str, at: Vec3, sound: &str, volume: f32, pitch: f32);
    /// Particles around that place; with a count of zero one that flies the way `spread` points.
    fn particles(&mut self, dimension: &str, name: &str, at: Vec3, spread: Vec3, speed: f64, count: u32);
    /// Puts a traveller back where they were and throws them that way.
    fn repel(&mut self, id: u128, dimension: &str, feet: Vec3, velocity: Vec3);
    fn tell(&mut self, id: u128, line: Msg);
    /// Keeps a chunk loaded for one connection, or lets it go.
    fn hold(&mut self, dimension: &str, chunk: [i32; 2], connection: u128, held: bool);
    /// Takes up to `most` of what cables have put into the Core block there, and says how much it took.
    fn drain(&mut self, dimension: &str, core: Pos, most: i64) -> i64;
    /// Leaves the item of a Core that is gone, naming its gate, where it stood.
    fn pop_core(&mut self, dimension: &str, core: Pos, address: &str);
    /// Puts those blocks into the level; false, with nothing placed, where not all of it is loaded.
    fn build(&mut self, dimension: &str, blocks: &[(Pos, Built)]) -> bool;
    /// Tells the comparators at an Interface whether there is a connection now.
    fn refresh(&mut self, dimension: &str, pos: Pos, connected: bool);
    /// Gives a gate's block its active look or takes it; false where the block could not be reached.
    fn activate(&mut self, dimension: &str, pos: Pos, light: Option<u8>) -> bool;
}

/// The share of what a connection took that reaches its destination; what does not fit is lost.
fn arrive(gates: &mut [Gate], changed: &mut HashSet<String>, connection: &Connection, amount: i64) {
    let destination = &mut gates[connection.destination];
    destination.energy.add(amount);
    changed.insert(destination.dimension.clone());
}

/// Takes all of it from a gate or nothing.
fn pay(gate: &mut Gate, changed: &mut HashSet<String>, amount: i64) -> bool {
    let paid = gate.energy.take(amount);
    if paid {
        changed.insert(gate.dimension.clone());
    }
    paid
}

/// Where dimensions lie in the virtual universe: galaxy and place, as the data packs say.
pub type Places = HashMap<String, (String, [f64; 3])>;

/// A dimension that no data pack places gets a point of its own near home, the same every time and the same as on
/// the Java loaders.
fn point<'a>(places: &'a Places, dimension: &str) -> Point<'a> {
    if let Some((galaxy, at)) = places.get(dimension) {
        return Point { galaxy, at: *at };
    }
    let hash = dimension.encode_utf16().fold(0_i32, |hash, c| hash.wrapping_mul(31).wrapping_add(i32::from(c)));
    let at = [10 + hash.rem_euclid(90), 0, (hash / 90).rem_euclid(90)];
    Point { galaxy: "home", at: at.map(f64::from) }
}

fn cost(places: &Places, from: &Gate, to: &Gate, area: usize) -> i64 {
    let costs = from.settings.costs;
    let efficiency = from.efficiency();
    if from.dimension != to.dimension {
        return costs.between_dimensions(&point(places, &from.dimension), &point(places, &to.dimension), area, efficiency);
    }
    let d = [to.core.x - from.core.x, to.core.y - from.core.y, to.core.z - from.core.z];
    let blocks = d.iter().map(|&v| f64::from(v) * f64::from(v)).sum::<f64>().sqrt();
    costs.same_dimension(blocks, area, efficiency)
}

fn hold(world: &mut impl World, gate: &Gate, connection: u128, held: bool) {
    hold_around(world, &gate.dimension, gate.core, gate.reach, connection, held);
}

fn hold_around(world: &mut impl World, dimension: &str, core: Pos, reach: i32, ticket: u128, held: bool) {
    for x in -reach..=reach {
        for z in -reach..=reach {
            let chunk = [(core.x >> 4) + x, (core.z >> 4) + z];
            world.hold(dimension, chunk, ticket, held);
        }
    }
}

/// The ticket of a woken place, apart from those of connections.
fn woken(core: Pos) -> u128 {
    let [x, y, z] = [core.x, core.y, core.z].map(|c| u128::from(c as u32));
    1 << 100 | x << 64 | y << 32 | z
}

pub struct Gate {
    pub address: String,
    pub dimension: String,
    pub core: Pos,
    /// The server's configuration.
    settings: Settings,
    /// Whether its Core was mined and travels as an item; then it stands nowhere.
    pub carried: bool,
    /// The reserved destination it is or was.
    pub definition: Option<String>,
    /// Whether its blocks are still to be built.
    pub unbuilt: bool,
    pub look: Look,
    /// How many chunks around the Core a connection keeps loaded: enough to build a large destination.
    reach: i32,
    /// The Interfaces in its frame, looked at once a second.
    pub inlets: Vec<Pos>,
    /// Loaded from a save, so its blocks may still look active.
    pub stale: bool,
    /// The keys of other gates that its access cards gave it, by their addresses.
    pub cards: std::collections::BTreeMap<String, String>,
    pub access: Access,
    pub keys: KeyRing,
    pub shield_on: bool,
    pub energy: EnergyBuffer,
    pub upgrades: Vec<Upgrade>,
    /// Charged from the gate's energy while the shield is on.
    pub shield: EnergyBuffer,
    /// The side travellers may enter from, 1 or -1, or 0 for both.
    pub entry_side: i32,
    /// The side travellers come out on.
    pub exit_side: i32,
    /// Of its portal surface, a place in `COLORS`.
    pub color: usize,
    /// Percent of the gate's input that may go into the shield each second.
    pub shield_share: i64,
    /// The light its blocks give off while connected.
    pub light: u8,
    /// What happened lately, kept where there is a security module.
    pub log: Vec<String>,
    /// Addresses last dialed, the newest first; kept only while there is a memory module.
    pub recent: Vec<String>,
}

impl Gate {
    fn new(address: String, dimension: &str, core: Pos) -> Gate {
        Gate {
            address,
            dimension: dimension.to_string(),
            core,
            settings: Settings::default(),
            carried: false,
            definition: None,
            unbuilt: false,
            look: Look::default(),
            reach: HOLD_RADIUS,
            inlets: Vec::new(),
            stale: false,
            cards: Default::default(),
            access: Access::default(),
            keys: KeyRing::default(),
            shield_on: false,
            energy: EnergyBuffer::new(Settings::default().capacity),
            upgrades: Vec::new(),
            shield: EnergyBuffer::new(0),
            entry_side: 0,
            exit_side: 1,
            color: 0,
            shield_share: 100,
            light: 10,
            log: Vec::new(),
            recent: Vec::new(),
        }
    }

    fn count(&self, upgrade: Upgrade) -> i64 {
        self.upgrades.iter().filter(|u| **u == upgrade).count() as i64
    }

    fn capacity_of(&self, upgrades: &[Upgrade]) -> i64 {
        upgrades.iter().fold(self.settings.capacity, |sum, u| sum.saturating_add(u.capacity()))
    }

    /// Without a module there is no shield to hold anything.
    fn shield_capacity_of(&self, upgrades: &[Upgrade]) -> i64 {
        if !upgrades.contains(&Upgrade::ShieldModule) {
            return 0;
        }
        let more = upgrades.iter().filter(|u| **u == Upgrade::ShieldCapacitor).count() as i64;
        self.settings.shield_capacity.saturating_add(more * SHIELD_CAPACITOR)
    }

    fn resize(&mut self) {
        // A capacity below what is stored keeps the energy.
        let energy = self.capacity_of(&self.upgrades).max(self.energy.amount());
        let shield = self.shield_capacity_of(&self.upgrades).max(self.shield.amount());
        self.energy.resize(energy);
        self.shield.resize(shield);
    }

    /// What it takes in from cables each tick.
    pub fn input(&self) -> i64 {
        self.settings.input.saturating_add(self.count(Upgrade::Input) * INPUT_UPGRADE)
    }

    /// Percent off the cost of opening.
    pub fn efficiency(&self) -> i32 {
        (self.count(Upgrade::Efficiency) * 10).min(50) as i32
    }

    pub fn has_shield(&self) -> bool {
        self.upgrades.contains(&Upgrade::ShieldModule)
    }

    /// Keeps a destination for quick dialing, where there is a memory module to keep it.
    fn remember(&mut self, address: String) {
        if !self.upgrades.contains(&Upgrade::Memory) {
            return;
        }
        self.recent.retain(|known| *known != address);
        self.recent.insert(0, address);
        self.recent.truncate(self.settings.recent_destinations);
    }

    /// False when the Core has no room for it.
    pub fn insert(&mut self, upgrade: Upgrade) -> bool {
        let once = matches!(upgrade, Upgrade::ShieldModule | Upgrade::Scanner | Upgrade::Security | Upgrade::Wireless | Upgrade::Automation | Upgrade::Memory);
        if self.upgrades.len() >= self.settings.slots || once && self.upgrades.contains(&upgrade) {
            return false;
        }
        self.upgrades.push(upgrade);
        self.resize();
        true
    }

    /// False when it is not there, or what is stored would not fit without it.
    pub fn remove(&mut self, upgrade: Upgrade) -> bool {
        let Some(index) = self.upgrades.iter().position(|u| *u == upgrade) else { return false };
        let mut without = self.upgrades.clone();
        without.remove(index);
        // A charged shield module may leave; the shield keeps its energy for when one returns.
        if self.capacity_of(&without) < self.energy.amount()
            || upgrade != Upgrade::ShieldModule && self.shield_capacity_of(&without) < self.shield.amount()
        {
            return false;
        }
        self.upgrades = without;
        if upgrade == Upgrade::Memory {
            self.recent.clear();
        }
        self.resize();
        true
    }

    fn line(&self) -> String {
        let list = |items: Vec<String>| if items.is_empty() { "-".to_string() } else { items.join(",") };
        let owner = self.access.owner.map_or("-".to_string(), |o| o.to_string());
        let mut members: Vec<String> = self.access.members().map(|m| m.to_string()).collect();
        members.sort();
        let keys = list(self.keys.entries().map(|(name, secret)| format!("{name}={secret}")).collect());
        let upgrades = list(self.upgrades.iter().map(|u| u.id().to_string()).collect());
        // The leading 2 is the form of the line; lines of the first form have no number.
        format!(
            "2 {} {} {} {} {} {owner} {} {} {} {keys} {} {} {upgrades} {} {}{} {} {}:{}:{}:{}:{}:{}:{}:{}:{}:{}:{}:{}\n",
            self.dimension,
            self.address,
            self.core.x,
            self.core.y,
            self.core.z,
            u8::from(self.access.open),
            u8::from(self.shield_on),
            list(members),
            self.energy.amount(),
            self.shield.amount(),
            u8::from(self.carried),
            if self.unbuilt { "?" } else { "" },
            self.definition.as_deref().unwrap_or("-"),
            list(self.cards.iter().map(|(address, secret)| format!("{address}={secret}")).collect()),
            self.entry_side,
            self.exit_side,
            COLORS[self.color].0,
            self.shield_share,
            self.light,
            u8::from(self.look.emissive),
            self.look.tint,
            u8::from(self.look.glow),
            u8::from(self.look.particles),
            self.look.opacity,
            self.look.speed,
            self.look.ripples,
        )
    }

    /// How far a tablet reaches this gate: range upgrades add to the configured distance.
    fn tablet_reach(&self) -> f64 {
        let more = 32 * self.upgrades.iter().filter(|u| **u == Upgrade::Range).count() as i32;
        f64::from((self.settings.tablet_range + more).min(512))
    }

    /// A wireless module brings the owner's and members' tablets here from anywhere.
    fn carries(&self, player: u128) -> bool {
        self.upgrades.contains(&Upgrade::Wireless)
            && (self.access.owner == Some(player) || self.access.members().any(|member| member == player))
    }

    fn distance(&self, from: Vec3) -> f64 {
        let core = [self.core.x, self.core.y, self.core.z];
        core.into_iter().zip(from).map(|(c, f)| (f - (f64::from(c) + 0.5)).powi(2)).sum::<f64>().sqrt()
    }

    pub fn note(&mut self, event: String) {
        if !self.upgrades.contains(&Upgrade::Security) {
            return;
        }
        self.log.push(event);
        if self.log.len() > 16 {
            self.log.remove(0);
        }
    }

    fn parse(line: &str, settings: Settings) -> Option<Gate> {
        let mut parts: Vec<&str> = line.split(' ').collect();
        let second = parts.first() == Some(&"2");
        if second {
            parts.remove(0);
        }
        // The second form got its last field, whether the Core is carried, after it was first written.
        if !(if second { (13..=17).contains(&parts.len()) } else { parts.len() == 10 }) {
            return None;
        }
        let [dimension, name, x, y, z, owner, open, shield, members, keys] = parts[..10] else {
            return None;
        };
        let core = Pos::new(x.parse().ok()?, y.parse().ok()?, z.parse().ok()?);
        let mut gate = Gate::new(address::parse(name)?, dimension, core);
        gate.settings = settings;
        gate.resize();
        gate.access.owner = owner.parse().ok();
        gate.access.open = open == "1";
        gate.shield_on = shield == "1";
        for member in members.split(',').filter_map(|m| m.parse().ok()) {
            gate.access.grant(member, visitor());
        }
        for (name, secret) in keys.split(',').filter_map(|k| k.split_once('=')) {
            gate.keys.restore(name, secret);
        }
        if second {
            gate.carried = parts.get(13) == Some(&"1");
            let reserved = parts.get(14).copied().unwrap_or("-");
            // Kept by name even where no data pack has it any more.
                gate.definition = Some(reserved.trim_start_matches('?').to_string()).filter(|id| !id.is_empty() && id != "-");
            gate.unbuilt = gate.definition.is_some() && reserved.starts_with('?');
            for (address, secret) in parts.get(15).copied().unwrap_or("-").split(',').filter_map(|c| c.split_once('=')) {
                gate.cards.insert(address.to_string(), secret.to_string());
            }
            if let Some((entry, exit)) = parts.get(16).and_then(|sides| sides.split_once(':')) {
                let (exit, color) = exit.split_once(':').unwrap_or((exit, ""));
                let (color, share) = color.split_once(':').unwrap_or((color, "100"));
                let (share, light) = share.split_once(':').unwrap_or((share, "10"));
                let (light, look) = light.split_once(':').unwrap_or((light, ""));
                let mut look = look.split(':');
                gate.look = Look {
                    emissive: look.next() != Some("0"),
                    tint: look.next().and_then(|tint| tint.parse().ok()).filter(|&tint| tint < COLORS.len()).unwrap_or(0),
                    glow: look.next() == Some("1"),
                    particles: look.next() == Some("1"),
                    opacity: look.next().and_then(|v| v.parse().ok()).unwrap_or(OPACITY).clamp(10, 100),
                    speed: look.next().and_then(|v| v.parse().ok()).unwrap_or(1).min(3),
                    ripples: look.next().and_then(|v| v.parse().ok()).unwrap_or(0).min(3),
                };
                gate.light = light.parse().ok().filter(|light| LIGHTS.contains(light)).unwrap_or(10);
                gate.shield_share = share.parse().unwrap_or(100).clamp(0, 100);
                gate.entry_side = entry.parse().map_or(0, i32::signum);
                gate.exit_side = if exit == "-1" { -1 } else { 1 };
                gate.color = colors::index(color);
            }
            gate.upgrades = parts[12].split(',').filter_map(Upgrade::by_id).collect();
            let energy: i64 = parts[10].parse().ok()?;
            let charge: i64 = parts[11].parse().ok()?;
            gate.energy.resize(gate.capacity_of(&gate.upgrades).max(energy));
            gate.energy.set(energy);
            gate.shield.resize(gate.shield_capacity_of(&gate.upgrades).max(charge));
            gate.shield.set(charge);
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
    NoShieldModule,
}

/// How long a tablet keeps a far gate loaded.
const AWAKE_TICKS: u64 = 20 * 60;

const PARTICLE_TICKS: u64 = 10;
const SPARK: &str = "minecraft:electric_spark";
/// How long one traveller's hit on a shield counts as the same.
const IMPACT_PAUSE: u64 = 10;

fn middle(pos: Pos) -> Vec3 {
    [pos.x, pos.y, pos.z].map(|c| f64::from(c) + 0.5)
}

/// Sparks and a chime where a shield was hit, with a ring running outwards in the plane of the gate.
fn impact(world: &mut impl World, dimension: &str, plane: Plane, at: Vec3) {
    world.particles(dimension, SPARK, at, [0.3; 3], 0.4, 30);
    for i in 0..24 {
        let angle = std::f64::consts::PI * f64::from(i) / 12.0;
        world.particles(dimension, SPARK, at, passage::vec(plane, angle.cos(), angle.sin(), 0.0), 0.8, 0);
    }
    world.play(dimension, at, "minecraft:block.amethyst_block.chime", 1.0, 0.5);
}

/// The light levels a gate's blocks can have, as on the Java loaders.
pub const LIGHTS: [u8; 4] = [0, 5, 10, 15];

impl Refusal {
    /// What a player is told.
    pub fn words(&self) -> Msg {
        let word = match self {
            Refusal::NotAGate(Status::Obstructed) => words::OBSTRUCTED,
            Refusal::NotAGate(_) => words::INCOMPLETE,
            Refusal::UnknownAddress => words::UNKNOWN_ADDRESS,
            Refusal::OwnAddress => words::OWN_ADDRESS,
            Refusal::Busy => words::BUSY,
            Refusal::Denied => words::DENIED_ACT,
            Refusal::NoEnergy => words::NO_ENERGY,
            Refusal::NotConnected => words::NOT_CONNECTED,
            Refusal::WrongKey => words::WRONG_KEY,
            Refusal::TooOften => words::TOO_OFTEN,
            Refusal::NoShieldModule => words::NO_SHIELD,
        };
        word.msg()
    }
}

/// Nodes, blocks, and the plane and rectangles of the opening.
type Shown = (Vec<Pos>, Vec<Pos>, (Plane, Vec<(Pos, i32, i32)>));

/// How a connected gate looks besides its light level. A tint of zero is none, otherwise the dye colour of that
/// number.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Look {
    pub emissive: bool,
    pub tint: usize,
    pub glow: bool,
    pub particles: bool,
    /// Percent of the surface that shows.
    pub opacity: u8,
    /// How fast its waves run, 0 to 3.
    pub speed: u8,
    /// How high they are, 0 to 3.
    pub ripples: u8,
}

impl Default for Look {
    fn default() -> Self {
        Look { emissive: true, tint: 0, glow: false, particles: false, opacity: OPACITY, speed: 1, ripples: 0 }
    }
}

const OPACITY: u8 = 70;

impl Look {
    /// Whether the client has to draw the surface: the server's display entities cannot show these.
    pub fn drawn(&self) -> bool {
        // Speed only moves ripples, so alone it changes nothing.
        self.opacity != OPACITY || self.ripples != 0
    }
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
    /// Who hit the shield, and when.
    impacts: HashMap<u128, u64>,
    /// Nodes and blocks of the origin and the destination, read once they are first shown.
    shape: [Option<Shown>; 2],
}

pub struct Gates {
    pub gates: Vec<Gate>,
    pub settings: Settings,
    reservations: Reservations,
    connections: Vec<Connection>,
    unlocks: RateLimit,
    /// The Interfaces a redstone signal reaches, so that only its start counts.
    powered: HashSet<(String, Pos)>,
    /// The Interfaces that told their comparators of a connection.
    lit: HashSet<(String, Pos)>,
    /// The blocks that have their active look.
    shining: HashMap<(String, Pos), u8>,
    pub wardrobe: Wardrobe,
    /// The reserved destinations there can be.
    pub catalogue: Vec<Definition>,
    pub places: Places,
    /// Gates a tablet woke, and until when.
    awake: HashMap<(String, Pos), u64>,
    /// Dimension and address of the gates that show a surface, and in which colour.
    /// The colour and look each open gate is shown with.
    surfaced: HashMap<(String, String), (usize, Look)>,
    /// The surfaces among them that the clients draw.
    drawn: HashMap<(String, String), Vec<Sheet>>,
    /// Dimensions whose gates hold something new to save.
    pub(crate) changed: HashSet<String>,
    /// Dimensions that must be saved at once: an item now stands for a gate, or a gate for an item.
    urgent: HashSet<String>,
    /// Saved lines that could not be read, with their dimension; they are written back as they were.
    unread: Vec<(String, String)>,
}

impl Default for Gates {
    fn default() -> Self {
        Gates {
            gates: Vec::new(),
            settings: Settings::default(),
            reservations: Reservations::default(),
            connections: Vec::new(),
            unlocks: RateLimit::new(5, 200),
            powered: HashSet::new(),
            lit: HashSet::new(),
            shining: HashMap::new(),
            wardrobe: Wardrobe::default(),
            #[cfg(test)]
            catalogue: crate::reserved::builtin(),
            #[cfg(not(test))]
            catalogue: Vec::new(),
            #[cfg(test)]
            places: [("minecraft:overworld", [0.0, 0.0, 0.0]), ("minecraft:the_nether", [8.0, 0.0, 0.0])]
                .map(|(dimension, at)| (dimension.to_string(), ("home".to_string(), at)))
                .into(),
            #[cfg(not(test))]
            places: Places::new(),
            awake: HashMap::new(),
            surfaced: HashMap::new(),
            drawn: HashMap::new(),
            changed: HashSet::new(),
            urgent: HashSet::new(),
            unread: Vec::new(),
        }
    }
}

fn shape(world: &impl World, gate: &Gate) -> Result<GateShape, Status> {
    let result = scan(|p| world.cell(&gate.dimension, p), gate.core, gate.settings.limits);
    match result.shape {
        Some(shape) if result.status == Status::Ok => Ok(shape),
        _ => Err(result.status),
    }
}

impl Gates {
    /// Whether a machine at that place may control the gate: the gate has an automation module and one of its
    /// Interfaces touches the place.
    pub fn automated(&self, world: &impl World, dimension: &str, core: Pos, machine: Pos) -> bool {
        let Some(index) = self.at(dimension, core) else { return false };
        let gate = &self.gates[index];
        let touches = |p: &Pos| (p.x - machine.x).abs() + (p.y - machine.y).abs() + (p.z - machine.z).abs() == 1;
        gate.upgrades.contains(&Upgrade::Automation)
            && shape(world, gate).is_ok_and(|shape| shape.interfaces.iter().any(touches))
    }

    /// What another mod asks through the Interface at that place: `status`, `dial <address>` or `close`. Anyone may
    /// ask what the gate is doing; dialing and closing need the automation module. None for a place that is no
    /// Interface of a gate, an unknown request or a refusal.
    pub fn control(
        &mut self,
        world: &mut impl World,
        dimension: &str,
        interface: Pos,
        request: &str,
        now: u64,
    ) -> Option<String> {
        let index = (0..self.gates.len()).find(|&i| {
            let gate = &self.gates[i];
            gate.dimension == dimension && shape(world, gate).is_ok_and(|shape| shape.interfaces.contains(&interface))
        })?;
        let core = self.gates[index].core;
        let (verb, word) = request.split_once(' ').unwrap_or((request, ""));
        match verb {
            "status" => {
                let gate = &self.gates[index];
                let connection = self.connections.iter().find(|c| c.origin == index || c.destination == index);
                let (state, other) = match connection {
                    None => ("idle", None),
                    Some(c) if c.destination == index => ("dialed", None),
                    Some(c) if !c.open => ("dialing", Some(c.destination)),
                    Some(c) => ("open", Some(c.destination)),
                };
                Some(format!(
                    "address={}\nstate={state}\ndestination={}\nenergy={}\ncapacity={}",
                    gate.address,
                    other.map_or("", |other| self.gates[other].address.as_str()),
                    gate.energy.amount(),
                    gate.energy.capacity(),
                ))
            }
            "dial" | "close" if !self.gates[index].upgrades.contains(&Upgrade::Automation) => None,
            "dial" => self.dial(world, dimension, core, word, None, now).ok().map(|()| String::new()),
            "close" => {
                self.destination(dimension, core)?;
                self.close(world, dimension, core, None).ok().map(|()| String::new())
            }
            _ => None,
        }
    }

    /// What the players of that dimension have to draw themselves.
    pub fn sheets(&self, dimension: &str) -> Vec<Sheet> {
        self.drawn.iter().filter(|(at, _)| at.0 == dimension).flat_map(|(_, sheets)| sheets.iter().copied()).collect()
    }

    pub fn limits(&self) -> Limits {
        self.settings.limits
    }

    /// Takes the server's configuration; what is stored stays even where it no longer fits.
    pub fn configure(&mut self, settings: Settings) {
        self.settings = settings;
        for gate in &mut self.gates {
            gate.settings = settings;
            gate.resize();
        }
    }

    /// A gate with no owner yet, under the configuration.
    fn made(&self, address: String, dimension: &str, core: Pos) -> Gate {
        let mut gate = Gate::new(address, dimension, core);
        gate.settings = self.settings;
        gate.resize();
        gate
    }

    /// The address of the gate with its Core there, made on first use. A Core nobody set down, from a ruin or a
    /// command, has no owner.
    pub fn register(
        &mut self,
        world: &impl World,
        dimension: &str,
        core: Pos,
        random: impl FnMut(usize) -> usize,
    ) -> Result<String, Refusal> {
        if let Some(gate) = self.at(dimension, core).map(|i| &self.gates[i]) {
            return Ok(gate.address.clone());
        }
        let mut gate = self.made(String::new(), dimension, core);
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
        let origin = self.at(dimension, core);
        let origin = origin.ok_or(Refusal::NotAGate(Status::NoCore))?;
        let target = address::parse(target).ok_or(Refusal::UnknownAddress)?;
        let destination =
            self.gates.iter().position(|g| g.address == target && !g.carried).ok_or(Refusal::UnknownAddress)?;
        if origin == destination {
            return Err(Refusal::OwnAddress);
        }
        // The destination may not be loaded yet; it is looked at when the dialing is over.
        let opening = shape(world, &self.gates[origin]).map_err(Refusal::NotAGate)?;
        if !may(&self.gates[origin], actor, Permission::Dial) {
            return Err(Refusal::Denied);
        }
        let cost = cost(&self.places, &self.gates[origin], &self.gates[destination], opening.area());
        if self.gates[origin].energy.amount() < cost {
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
            link: Link::new(now + self.settings.dial_ticks()),
            open_at: now + self.settings.dial_ticks(),
            open: false,
            seen: HashMap::new(),
            cost,
            next_upkeep: 0,
            unlocked: false,
            impacts: HashMap::new(),
            shape: [None, None],
        });
        Ok(())
    }

    /// The gates of one dimension as text, a line each.
    pub fn save(&self, dimension: &str) -> String {
        let known = self.gates.iter().filter(|g| g.dimension == dimension).map(Gate::line);
        let unread = self.unread.iter().filter(|(d, _)| d == dimension).map(|(_, line)| format!("{line}\n"));
        let logs = self.gates.iter().filter(|g| g.dimension == dimension).flat_map(|g| {
            g.log.iter().map(|event| format!("log {} {event}\n", g.address))
        });
        let recents = self.gates.iter().filter(|g| g.dimension == dimension && !g.recent.is_empty())
            .map(|g| format!("recent {} {}\n", g.address, g.recent.join(",")));
        known.chain(unread).chain(logs).chain(recents).chain([self.wardrobe.save(dimension)]).collect()
    }

    /// Takes in what [`Gates::save`] wrote, passing over gates already known. Says how many lines it could not
    /// read; those are kept.
    pub fn load(&mut self, dimension: &str, text: &str) -> usize {
        let mut unread = 0;
        let first = self.gates.len();
        for line in text.lines().filter(|line| !line.is_empty()) {
            if self.wardrobe.load(dimension, line) {
                continue;
            }
            // Written after the gates they belong to.
            if let Some((address, event)) = line.strip_prefix("log ").and_then(|l| l.split_once(' ')) {
                // Only to gates this call added, so that a second load does not double their logs.
                if let Some(gate) = self.gates[first..].iter_mut().find(|g| g.address == address) {
                    gate.log.push(event.to_string());
                    gate.log.truncate(16);
                }
                continue;
            }
            if let Some((address, list)) = line.strip_prefix("recent ").and_then(|l| l.split_once(' ')) {
                if let Some(gate) = self.gates[first..].iter_mut().find(|g| g.address == address) {
                    gate.recent = list.split(',').map(str::to_string).take(8).collect();
                }
                continue;
            }
            let Some(mut gate) = Gate::parse(line, self.settings) else {
                let kept = (dimension.to_string(), line.to_string());
                if !self.unread.contains(&kept) {
                    self.unread.push(kept);
                    unread += 1;
                }
                continue;
            };
            gate.stale = true;
            let stands = |g: &Gate| !g.carried && !g.unbuilt;
            let here = |g: &Gate| stands(g) && stands(&gate) && g.dimension == dimension && g.core == gate.core;
            let known = |g: &Gate| g.address == gate.address || here(g);
            if gate.dimension == dimension && !self.gates.iter().any(known) {
                self.gates.push(gate);
            }
        }
        for gate in &mut self.gates {
            let definition = self.catalogue.iter().find(|d| Some(d.id.as_str()) == gate.definition.as_deref());
            gate.reach = definition.map_or(HOLD_RADIUS, |d| d.reach().max(HOLD_RADIUS));
        }
        unread
    }

    fn at(&self, dimension: &str, core: Pos) -> Option<usize> {
        self.gates.iter().position(|g| !g.carried && !g.unbuilt && g.dimension == dimension && g.core == core)
    }

    /// The Core of that gate is gone, however it went: its gate travels with the item from now on, and its
    /// connection ends with this tick or the next.
    fn take_along(&mut self, world: &mut impl World, index: usize) {
        let gate = &mut self.gates[index];
        gate.carried = true;
        self.urgent.insert(gate.dimension.clone());
        world.pop_core(&gate.dimension, gate.core, &gate.address);
    }

    /// A Core was set down there, carrying the address of a mined one or nothing. It gets that gate, or a new one of
    /// whoever placed it.
    pub fn place(
        &mut self,
        world: &mut impl World,
        dimension: &str,
        core: Pos,
        address: Option<&str>,
        placer: Actor,
        random: impl FnMut(usize) -> usize,
    ) {
        // Whatever stood on record at the place was removed before the tick could see it.
        if let Some(index) = self.at(dimension, core) {
            self.take_along(world, index);
        }
        self.urgent.insert(dimension.to_string());
        // A copy of the item of a gate that stands somewhere gives a new gate.
        let carried = |g: &Gate| g.carried && Some(g.address.as_str()) == address;
        let Some(index) = self.gates.iter().position(carried) else {
            let made = address::generate(random, |a| self.gates.iter().any(|g| g.address == a));
            let mut gate = self.made(made, dimension, core);
            gate.access.owner = placer;
            self.gates.push(gate);
            return;
        };
        let ends = |c: &Connection| c.origin == index || c.destination == index;
        while let Some(connection) = self.connections.iter().position(ends) {
            self.drop_connection(connection, world);
        }
        let gate = &mut self.gates[index];
        self.urgent.insert(gate.dimension.clone());
        gate.dimension = dimension.to_string();
        gate.core = core;
        gate.carried = false;
        gate.access.owner = gate.access.owner.or(placer);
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
        let right = {
            let origin = &self.gates[self.connections[index].origin];
            let destination = &self.gates[self.connections[index].destination];
            let card = || origin.cards.get(&destination.address).map_or("", String::as_str);
            destination.keys.matches(if secret.is_empty() { card() } else { secret })
        };
        let from = self.gates[self.connections[index].origin].address.clone();
        let destination = &mut self.gates[self.connections[index].destination];
        destination.note(format!("{} key from {from}", if right { "accepted" } else { "wrong" }));
        self.changed.insert(destination.dimension.clone());
        if !right {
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
        if connection.open {
            for end in [connection.origin, connection.destination] {
                let gate = &self.gates[end];
                world.play(&gate.dimension, middle(gate.core), "minecraft:block.beacon.deactivate", 1.0, 1.0);
            }
        }
    }

    /// Once a second: every shield that is on fills from its gate and pays for itself.
    fn shields(&mut self, world: &mut impl World, dimension: &str) {
        for gate in self.gates.iter_mut().filter(|g| g.shield_on && g.has_shield() && !g.carried && !g.unbuilt && g.dimension == dimension) {
            if world.cell(&gate.dimension, gate.core) != Cell::Core {
                continue;
            }
            let room = (gate.shield.capacity() - gate.shield.amount()).min(gate.input() / 100 * gate.shield_share);
            let charge = room.min(gate.energy.amount()).max(0);
            if charge > 0 && gate.energy.take(charge) {
                gate.shield.add(charge);
            }
            gate.shield.take(gate.settings.shield_upkeep.min(gate.shield.amount()));
            self.changed.insert(dimension.to_string());
        }
    }

    /// Whether the gates of that dimension have something new to save since this was last asked.
    pub fn take_changed(&mut self, dimension: &str) -> bool {
        self.changed.remove(dimension)
    }

    /// The address of a reserved destination, given on first asking.
    pub fn reserve(&mut self, id: &str, random: impl FnMut(usize) -> usize) -> Option<String> {
        let id = id.strip_prefix("astraporta:").unwrap_or(id);
        let definition = self.catalogue.iter().find(|d| d.id == id)?.clone();
        if let Some(gate) = self.gates.iter().find(|g| g.definition.as_deref() == Some(id)) {
            return Some(gate.address.clone());
        }
        let taken = |a: &str| self.gates.iter().any(|g| g.address == a);
        let wanted = address::parse(&definition.address).filter(|a| !taken(a));
        let made = wanted.unwrap_or_else(|| address::generate(random, taken));
        let mut gate = self.made(made.clone(), &definition.dimension, definition.core());
        gate.definition = Some(definition.id.clone());
        gate.reach = definition.reach().max(HOLD_RADIUS);
        gate.unbuilt = true;
        gate.access.open = true;
        for &upgrade in &definition.upgrades {
            gate.insert(upgrade);
        }
        gate.energy.add(definition.energy);
        self.urgent.insert(definition.dimension.to_string());
        self.gates.push(gate);
        Some(made)
    }

    /// Gives every destination of that dimension its gate and address. Called from the level's tick, when what the
    /// level saved has been read.
    pub fn reserve_all(&mut self, dimension: &str, mut random: impl FnMut(usize) -> usize) {
        let missing: Vec<String> = self
            .catalogue
            .iter()
            .filter(|d| d.dimension.to_string() == dimension)
            .filter(|d| !self.gates.iter().any(|g| g.definition.as_deref() == Some(d.id.as_str())))
            .map(|d| d.id.clone())
            .collect();
        for id in missing {
            self.reserve(&id, &mut random);
        }
    }

    /// Builds the reserved destinations of that dimension whose chunks are loaded: the game lets only a level's own
    /// tick put blocks into it. One that is being dialed is tried at once, the others once a second.
    fn build(&mut self, world: &mut impl World, dimension: &str, now: u64) {
        for (index, gate) in self.gates.iter_mut().enumerate() {
            let due = now % 20 == 0 || self.connections.iter().any(|c| c.destination == index);
            if !due || !gate.unbuilt || gate.carried || gate.dimension != dimension {
                continue;
            }
            let id = gate.definition.as_deref();
            let Some(definition) = self.catalogue.iter().find(|d| Some(d.id.as_str()) == id) else { continue };
            if world.build(dimension, &definition.blocks()) {
                gate.unbuilt = false;
                self.urgent.insert(dimension.to_string());
            }
        }
    }

    fn find_inlets(&mut self, world: &impl World, dimension: &str) {
        for gate in &mut self.gates {
            if gate.carried || gate.unbuilt || gate.dimension != dimension {
                continue;
            }
            if world.cell(dimension, gate.core) != Cell::Unloaded {
                gate.inlets = shape(world, gate).map(|shape| shape.interfaces).unwrap_or_default();
            }
        }
    }

    fn inlet_of(&self, dimension: &str, pos: Pos) -> Option<usize> {
        self.gates.iter().position(|g| !g.carried && g.dimension == dimension && g.inlets.contains(&pos))
    }

    /// A redstone signal at an Interface; its start closes the connection this gate opened.
    pub fn signal(&mut self, world: &mut impl World, dimension: &str, pos: Pos, powered: bool) -> bool {
        let at = (dimension.to_string(), pos);
        if !powered {
            self.powered.remove(&at);
            return false;
        }
        if !self.powered.insert(at) {
            return false;
        }
        if self.inlet_of(dimension, pos).is_none() {
            self.find_inlets(world, dimension);
        }
        let Some(gate) = self.inlet_of(dimension, pos) else { return false };
        let Some(index) = self.connections.iter().position(|c| c.origin == gate) else { return false };
        self.drop_connection(index, world);
        true
    }

    /// Tells the comparators of the Interfaces whose answer is no longer what they were last told.
    fn light(&mut self, world: &mut impl World, dimension: &str) {
        let now: HashSet<(String, Pos)> = self
            .connections
            .iter()
            .flat_map(|c| [c.origin, c.destination])
            .map(|gate| &self.gates[gate])
            .filter(|gate| gate.dimension == dimension)
            .flat_map(|gate| gate.inlets.iter().map(|&pos| (dimension.to_string(), pos)))
            .collect();
        let changed: Vec<(String, Pos)> = now
            .symmetric_difference(&self.lit)
            .filter(|(d, _)| d == dimension)
            .cloned()
            .collect();
        for at in changed {
            let connected = !self.lit.remove(&at);
            world.refresh(dimension, at.1, connected);
            if connected {
                self.lit.insert(at);
            }
        }
    }

    /// The look of the gates: the origin's nodes light one by one as it dials, both ends whole once they are open.
    fn shine(&mut self, world: &mut impl World, dimension: &str, now: u64) {
        let here = |pos: Pos| (dimension.to_string(), pos);
        let mut wanted = HashMap::new();
        let mut covered = HashMap::new();
        for index in 0..self.connections.len() {
            let connection = &self.connections[index];
            let (open, open_at) = (connection.open, connection.open_at);
            let ends = [connection.origin, connection.destination];
            for (end, gate) in ends.into_iter().enumerate() {
                let gate = &self.gates[gate];
                if gate.dimension != dimension || (!open && end == 1) {
                    continue;
                }
                if self.connections[index].shape[end].is_none() {
                    let Ok(shape) = shape(world, gate) else { continue };
                    let mut blocks = shape.blocks.clone();
                    blocks.push(shape.core);
                    let rectangles = (shape.plane, shape.rectangles());
                    self.connections[index].shape[end] = Some((shape.nodes.clone(), blocks, rectangles));
                }
                let Some((nodes, blocks, rectangles)) = &self.connections[index].shape[end] else { continue };
                if open {
                    let cover = ((gate.color, gate.look), rectangles.clone(), blocks.clone());
                    covered.insert((dimension.to_string(), gate.address.clone()), cover);
                    if gate.look.particles && now % PARTICLE_TICKS == 0 {
                        // A few blocks at a time, so that a large frame stays cheap.
                        for i in 0..blocks.len().min(8) {
                            let block = blocks[(now / PARTICLE_TICKS) as usize * 5 % blocks.len()..].iter().chain(blocks).nth(i);
                            let Some(&block) = block else { break };
                            let [x, y, z] = middle(block);
                            world.particles(dimension, "minecraft:portal", [x, y + 0.6, z], [0.3, 0.1, 0.3], 0.1, 2);
                        }
                    }
                    wanted.extend(blocks.iter().map(|&pos| (here(pos), gate.light)));
                } else {
                    let left = open_at.saturating_sub(now);
                    let typed = self.settings.dial_ticks().saturating_sub(left) / self.settings.ticks_per_character;
                    wanted.extend(nodes.iter().take(typed as usize).map(|&pos| (here(pos), gate.light)));
                }
            }
        }
        // What a save left lit is put out with the rest, once its level can be read.
        for gate in &mut self.gates {
            if gate.stale && !gate.carried && !gate.unbuilt && gate.dimension == dimension {
                match shape(world, gate) {
                    Ok(shape) => {
                        self.shining.extend(shape.blocks.iter().chain([&shape.core]).map(|&pos| (here(pos), u8::MAX)));
                        gate.stale = false;
                    }
                    Err(Status::Unavailable) => {}
                    // A broken frame has no shape to put out; its Core at least goes dark.
                    Err(_) => {
                        self.shining.insert(here(gate.core), u8::MAX);
                        gate.stale = false;
                    }
                }
            }
        }
        let off: Vec<_> = self.shining.keys().filter(|at| at.0 == dimension && !wanted.contains_key(*at)).cloned().collect();
        for at in off {
            if world.activate(dimension, at.1, None) {
                self.shining.remove(&at);
            }
        }
        for (at, light) in wanted {
            if self.shining.get(&at) != Some(&light) && world.activate(dimension, at.1, Some(light)) {
                self.shining.insert(at, light);
            }
        }
        // Gone, or shown in a colour the gate no longer has.
        let gone: Vec<_> = self
            .surfaced
            .iter()
            .filter(|(at, shown)| at.0 == dimension && covered.get(*at).is_none_or(|c| c.0 != **shown))
            .map(|(at, _)| at.clone())
            .collect();
        for at in gone {
            world.surface(dimension, &at.1, 0, true, Plane::Xy, &[]);
            self.surfaced.remove(&at);
            self.drawn.remove(&at);
        }
        for (at, ((color, look), (plane, rectangles), blocks)) in covered {
            if self.surfaced.contains_key(&at) {
                continue;
            }
            if look.drawn() {
                let sheets = rectangles.iter().map(|&(corner, width, height)| Sheet {
                    plane, color, opacity: look.opacity, speed: look.speed, ripples: look.ripples,
                    emissive: look.emissive, at: corner, width, height,
                });
                self.drawn.insert(at.clone(), sheets.collect());
            } else if !world.surface(dimension, &at.1, color, look.emissive, plane, &rectangles) {
                continue;
            }
            if look.tint > 0 || look.glow {
                world.coat(dimension, &at.1, look.tint, look.glow, &blocks);
            }
            self.surfaced.insert(at, (color, look));
        }
    }

    pub(crate) fn shines(&self, dimension: &str, pos: Pos) -> bool {
        self.shining.contains_key(&(dimension.to_string(), pos))
    }

    /// The gate takes the key an access card holds, to offer it to that destination.
    pub fn take_card(&mut self, dimension: &str, core: Pos, who: Actor, address: &str, secret: &str) -> Result<(), Refusal> {
        let gate = self.permitted(dimension, core, who, Permission::Configure)?;
        let plain = |s: &str| !s.is_empty() && s.chars().all(|c| c.is_ascii_alphanumeric() || c == '-' || c == '_');
        if !plain(address) || !plain(secret) || (gate.cards.len() >= 64 && !gate.cards.contains_key(address)) {
            return Err(Refusal::Denied);
        }
        gate.cards.insert(address.to_string(), secret.to_string());
        self.changed.insert(dimension.to_string());
        Ok(())
    }

    /// What the window says about the connection.
    pub fn status(&self, dimension: &str, core: Pos, now: u64) -> Msg {
        let Some(gate) = self.at(dimension, core) else { return words::STATE_NO_GATE.msg() };
        let other = |c: usize| raw(&self.gates[c].address);
        match self.connections.iter().find(|c| c.origin == gate || c.destination == gate) {
            None => words::STATE_IDLE.msg(),
            Some(c) if c.destination == gate => words::STATE_DIALED.msg(),
            Some(c) if !c.open => words::STATE_DIALING.with([other(c.destination)]),
            Some(c) => {
                let seconds = c.link.ticks_left(now, self.settings.idle_ticks, self.settings.max_ticks) / 20;
                words::STATE_OPEN.with([other(c.destination), raw(seconds)])
            }
        }
    }

    /// Where the connection this gate opened goes.
    pub fn destination(&self, dimension: &str, core: Pos) -> Option<String> {
        let gate = self.at(dimension, core)?;
        let connection = self.connections.iter().find(|c| c.origin == gate)?;
        Some(self.gates[connection.destination].address.clone())
    }

    pub fn allows(&self, dimension: &str, core: Pos, player: u128, permission: Permission) -> bool {
        self.at(dimension, core).is_some_and(|index| may(&self.gates[index], Some(player), permission))
    }

    /// Whether the gate of that address stands within that range, whoever may use it.
    pub fn stands_near(&self, dimension: &str, from: Vec3, range: i32, address: &str) -> bool {
        self.gates.iter().any(|g| {
            let core = [g.core.x, g.core.y, g.core.z];
            let distance: f64 = core.into_iter().zip(from).map(|(c, f)| (f - (f64::from(c) + 0.5)).powi(2)).sum();
            !g.carried && !g.unbuilt && g.dimension == dimension && g.address == address
                && distance <= f64::from(range).powi(2)
        })
    }

    /// The gates within that range that the player may operate, the nearest first.
    pub fn near(&self, dimension: &str, from: Vec3, range: i32, player: u128) -> Vec<(String, Pos)> {
        let distance = |core: Pos| {
            [core.x, core.y, core.z].into_iter().zip(from).map(|(c, f)| (f - (f64::from(c) + 0.5)).powi(2)).sum::<f64>()
        };
        let mut near: Vec<&Gate> = self
            .gates
            .iter()
            .filter(|g| !g.carried && !g.unbuilt && g.dimension == dimension)
            .filter(|g| may(g, Some(player), Permission::Operate) && distance(g.core) <= f64::from(range).powi(2))
            .collect();
        near.sort_by(|a, b| distance(a.core).total_cmp(&distance(b.core)));
        near.into_iter().map(|g| (g.address.clone(), g.core)).collect()
    }

    /// Whether a tablet of a player standing there reaches that gate.
    pub fn tablet_reaches(&self, dimension: &str, core: Pos, standing: &str, feet: Vec3, player: u128) -> bool {
        self.at(dimension, core).is_some_and(|index| {
            let gate = &self.gates[index];
            gate.carries(player) || dimension == standing && gate.distance(feet) <= gate.tablet_reach()
        })
    }

    /// The gates a tablet can turn to: those around, nearest first, then those a wireless module carries to it.
    pub fn tablet_near(&self, standing: &str, feet: Vec3, player: u128) -> Vec<(String, String, Pos)> {
        let near = |g: &Gate| g.dimension == standing && g.distance(feet) <= g.tablet_reach();
        let mut found: Vec<&Gate> = self
            .gates
            .iter()
            .filter(|g| !g.carried && !g.unbuilt && may(g, Some(player), Permission::Operate))
            .filter(|g| near(g) || g.carries(player))
            .collect();
        found.sort_by(|a, b| near(b).cmp(&near(a)).then(a.distance(feet).total_cmp(&b.distance(feet))));
        found.into_iter().map(|g| (g.address.clone(), g.dimension.clone(), g.core)).collect()
    }

    /// Keeps the chunks of a gate far away loaded for a while, so that it can be seen and dialed from a tablet.
    pub fn wake(&mut self, world: &mut impl World, dimension: &str, core: Pos, now: u64) {
        if self.awake.insert((dimension.to_string(), core), now + AWAKE_TICKS).is_none() {
            hold_around(world, dimension, core, HOLD_RADIUS, woken(core), true);
        }
    }

    fn rest(&mut self, world: &mut impl World, dimension: &str, now: u64) {
        self.awake.retain(|(held, core), &mut until| {
            let done = until <= now && held == dimension;
            if done {
                hold_around(world, held, *core, HOLD_RADIUS, woken(*core), false);
            }
            !done
        });
    }

    pub fn toggle_shield(&mut self, dimension: &str, core: Pos, actor: Actor) -> Result<Msg, Refusal> {
        let gate = self.permitted(dimension, core, actor, Permission::Shield)?;
        if !gate.shield_on && !gate.has_shield() {
            return Err(Refusal::NoShieldModule);
        }
        gate.shield_on = !gate.shield_on;
        Ok(words::SHIELD_SET.with([yes(gate.shield_on)]))
    }

    pub fn toggle_open(&mut self, dimension: &str, core: Pos, actor: Actor) -> Result<Msg, Refusal> {
        let gate = self.permitted(dimension, core, actor, Permission::Configure)?;
        gate.access.open = !gate.access.open;
        Ok(words::OPEN_SET.with([yes(gate.access.open)]))
    }

    /// Both sides, then only the front, then only the back.
    pub fn turn_entry(&mut self, dimension: &str, core: Pos, actor: Actor) -> Result<Msg, Refusal> {
        let gate = self.permitted(dimension, core, actor, Permission::Configure)?;
        // The value is the direction of travel, so entering from the front is -1.
        gate.entry_side = match gate.entry_side {
            0 => -1,
            -1 => 1,
            _ => 0,
        };
        Ok(words::ENTRY_CHANGED.msg())
    }

    pub fn turn_exit(&mut self, dimension: &str, core: Pos, actor: Actor) -> Result<Msg, Refusal> {
        let gate = self.permitted(dimension, core, actor, Permission::Configure)?;
        gate.exit_side = -gate.exit_side;
        Ok(words::EXIT_CHANGED.msg())
    }

    /// What the destination scanner sees beyond an open connection; none without the upgrade or the right to use it.
    pub fn scout(&self, world: &impl World, dimension: &str, core: Pos, actor: Actor) -> Option<Vec<&'static str>> {
        let index = self.at(dimension, core)?;
        let gate = &self.gates[index];
        if !gate.upgrades.contains(&Upgrade::Scanner) || !may(gate, actor, Permission::Scout) {
            return None;
        }
        let connection = self.connections.iter().find(|c| c.origin == index && c.open)?;
        let destination = &self.gates[connection.destination];
        Some(world.dangers(&destination.dimension, destination.core))
    }

    /// Twenty percent more of the input for the shield, and after all of it none.
    pub fn turn_share(&mut self, dimension: &str, core: Pos, actor: Actor) -> Result<Msg, Refusal> {
        let gate = self.permitted(dimension, core, actor, Permission::Shield)?;
        gate.shield_share = (gate.shield_share + 20) % 120;
        let share = gate.shield_share;
        self.changed.insert(dimension.to_string());
        Ok(words::SHARE_SET.with([raw(share)]))
    }

    pub fn note(&mut self, dimension: &str, core: Pos, event: String) {
        if let Some(index) = self.at(dimension, core) {
            self.gates[index].note(event);
            self.changed.insert(dimension.to_string());
        }
    }

    /// The next value of one setting of the look: emissive, tint, glow or particles.
    pub fn turn_look(&mut self, dimension: &str, core: Pos, actor: Actor, setting: &str) -> Result<Msg, Refusal> {
        let gate = self.permitted(dimension, core, actor, Permission::Configure)?;
        let look = &mut gate.look;
        let message = match setting {
            "emissive" => {
                look.emissive = !look.emissive;
                words::EMISSIVE.with([yes(look.emissive)])
            }
            "glow" => {
                look.glow = !look.glow;
                words::GLOW.with([yes(look.glow)])
            }
            "particles" => {
                look.particles = !look.particles;
                words::PARTICLES.with([yes(look.particles)])
            }
            "opacity" => {
                look.opacity = if look.opacity >= 100 { 10 } else { look.opacity + 15 };
                words::OPACITY.with([raw(look.opacity)])
            }
            "speed" => {
                look.speed = (look.speed + 1) % 4;
                words::SPEED.with([raw(look.speed)])
            }
            "ripples" => {
                look.ripples = (look.ripples + 1) % 4;
                words::RIPPLES.with([raw(look.ripples)])
            }
            _ => {
                look.tint = (look.tint + 1) % COLORS.len();
                words::TINT.with([words::tint(look.tint)])
            }
        };
        self.changed.insert(dimension.to_string());
        Ok(message)
    }

    /// The next of the light levels.
    pub fn turn_light(&mut self, dimension: &str, core: Pos, actor: Actor) -> Result<Msg, Refusal> {
        let gate = self.permitted(dimension, core, actor, Permission::Configure)?;
        let next = LIGHTS.iter().position(|&light| light == gate.light).map_or(0, |at| (at + 1) % LIGHTS.len());
        gate.light = LIGHTS[next];
        let light = gate.light;
        self.changed.insert(dimension.to_string());
        Ok(words::LIGHT_SET.with([raw(light)]))
    }

    pub fn turn_color(&mut self, dimension: &str, core: Pos, actor: Actor) -> Result<Msg, Refusal> {
        let gate = self.permitted(dimension, core, actor, Permission::Configure)?;
        gate.color = (gate.color + 1) % COLORS.len();
        self.changed.insert(dimension.to_string());
        Ok(words::COLOR_SET.with([crate::colors::word(self.gates[self.at(dimension, core).expect("found above")].color)]))
    }

    /// Lets that player use the gate, or no longer.
    pub fn set_member(&mut self, dimension: &str, core: Pos, actor: Actor, guest: u128, on: bool) -> Result<(), Refusal> {
        let gate = self.permitted(dimension, core, actor, Permission::Configure)?;
        gate.access.grant(guest, if on { visitor() } else { Default::default() });
        Ok(())
    }

    /// Whether that dimension has to be saved at once, since this was last asked.
    pub fn take_urgent(&mut self, dimension: &str) -> bool {
        self.urgent.remove(dimension)
    }

    /// Looks after the Core blocks of the loaded gates there: one that is gone leaves its item, and what cables
    /// brought into one moves into its gate.
    fn intake(&mut self, world: &mut impl World, dimension: &str) {
        for index in 0..self.gates.len() {
            let gate = &self.gates[index];
            if gate.carried || gate.unbuilt || gate.dimension != dimension {
                continue;
            }
            match world.cell(&gate.dimension, gate.core) {
                Cell::Unloaded => {}
                Cell::Core => {
                    let gate = &mut self.gates[index];
                    let mut left = gate.input();
                    for at in std::iter::once(gate.core).chain(gate.inlets.clone()) {
                        let room = gate.energy.capacity().saturating_sub(gate.energy.amount()).min(left);
                        if room <= 0 {
                            break;
                        }
                        let taken = world.drain(&gate.dimension, at, room);
                        if taken > 0 {
                            gate.energy.add(taken);
                            left -= taken;
                            self.changed.insert(dimension.to_string());
                        }
                    }
                }
                _ => self.take_along(world, index),
            }
        }
    }

    #[cfg(test)]
    fn open(&self) -> usize {
        self.connections.len()
    }

    /// Carries travellers through the open gates that start in that dimension, and closes those whose time is over or
    /// whose construction broke.
    pub fn tick(&mut self, world: &mut impl World, dimension: &str, now: u64) -> Vec<CloseReason> {
        if now % 20 == 0 {
            self.find_inlets(world, dimension);
        }
        self.intake(world, dimension);
        self.build(world, dimension, now);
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
        self.light(world, dimension);
        self.rest(world, dimension, now);
        self.shine(world, dimension, now);
        self.wear(world, dimension, now);
        closed
    }

    fn step(&mut self, index: usize, world: &mut impl World, now: u64) -> Option<CloseReason> {
        let connection = &mut self.connections[index];
        if self.gates[connection.origin].carried || self.gates[connection.destination].carried {
            return Some(CloseReason::Damaged);
        }
        if now <= connection.open_at {
            // A chime for every character typed.
            let done = self.settings.dial_ticks().saturating_sub(connection.open_at - now);
            let typed = done / self.settings.ticks_per_character;
            if typed > 0 && done % self.settings.ticks_per_character == 0 {
                let gate = &self.gates[connection.origin];
                let pitch = 1.0 + typed as f32 * 0.1;
                world.play(&gate.dimension, middle(gate.core), "minecraft:block.note_block.chime", 1.0, pitch);
            }
        }
        if now < connection.open_at {
            return None;
        }
        if !connection.open {
            // Its own level builds it.
            if self.gates[connection.destination].unbuilt {
                return (now >= connection.open_at + LOAD_TICKS).then_some(CloseReason::Unavailable);
            }
            let ends = [connection.origin, connection.destination];
            match ends.map(|end| shape(world, &self.gates[end]).err()) {
                [None, None] => {
                    let from = self.gates[connection.origin].address.clone();
                    self.gates[connection.destination].note(format!("connection from {from}"));
                    if !pay(&mut self.gates[connection.origin], &mut self.changed, connection.cost) {
                        return Some(CloseReason::NoEnergy);
                    }
                    arrive(&mut self.gates, &mut self.changed, connection, connection.cost / 100 * self.settings.transfer);
                    connection.open = true;
                    let to = self.gates[connection.destination].address.clone();
                    self.gates[connection.origin].remember(to);
                    self.changed.insert(self.gates[connection.origin].dimension.clone());
                    connection.link = Link::new(now);
                    connection.next_upkeep = now + 20;
                    for end in ends {
                        let gate = &self.gates[end];
                        world.play(&gate.dimension, middle(gate.core), "minecraft:block.portal.trigger", 1.0, 1.6);
                    }
                }
                errors if errors.iter().flatten().all(|e| *e == Status::Unavailable) => {
                    return (now >= connection.open_at + LOAD_TICKS).then_some(CloseReason::Unavailable);
                }
                _ => return Some(CloseReason::Damaged),
            }
        }
        if let Some(reason) = connection.link.expired(now, self.settings.idle_ticks, self.settings.max_ticks) {
            return Some(reason);
        }
        if now >= connection.next_upkeep {
            let upkeep = self.settings.costs.upkeep_per_second(connection.cost);
            if !pay(&mut self.gates[connection.origin], &mut self.changed, upkeep) {
                return Some(CloseReason::NoEnergy);
            }
            arrive(&mut self.gates, &mut self.changed, connection, upkeep / 100 * self.settings.transfer);
            connection.next_upkeep = now + 20;
        }
        let origin = &self.gates[connection.origin];
        let destination = &self.gates[connection.destination];
        let mut turned_away = 0;
        let (Ok(from), Ok(to)) = (shape(world, origin), shape(world, destination)) else {
            return Some(CloseReason::Damaged);
        };
        let raised = destination.shield_on && destination.shield.amount() > 0 && !connection.unlocked;
        if raised && now % 4 == 0 {
            let opening: Vec<Pos> = from.opening().collect();
            for i in 0..opening.len().min(6) {
                let at = middle(opening[(now as usize / 4 * 5 + i * 7) % opening.len()]);
                world.particles(&origin.dimension, SPARK, at, [0.3; 3], 0.02, 1);
            }
        }
        let corner = |u: i32, v: i32, w: i32| passage::vec(from.plane, f64::from(u), f64::from(v), f64::from(w));
        let low = corner(from.u_min, from.v_min, from.w);
        let high = corner(from.u_min + from.width, from.v_min + from.height, from.w + 1);
        let bodies = world.travellers(&origin.dimension, low.map(|c| c - REACH), high.map(|c| c + REACH));
        // Only who was seen a tick ago has a path; one who left and came back starts anew.
        let mut before_all = std::mem::take(&mut connection.seen);
        for body in bodies {
            let centre = [body.feet[0], body.feet[1] + body.height / 2.0, body.feet[2]];
            connection.seen.insert(body.id, centre);
            let Some(before) = before_all.remove(&body.id) else {
                continue;
            };
            let Some((sign, hit)) = passage::crossing(&from, before, centre) else {
                continue;
            };
            if origin.entry_side != 0 && origin.entry_side != sign {
                continue;
            }
            // A player's own motion is known to their client alone, so it is taken from the path.
            let motion = if body.player { [0, 1, 2].map(|i| centre[i] - before[i]) } else { body.velocity };
            let back = [before[0], before[1] - body.height / 2.0, before[2]];
            let normal = passage::vec(from.plane, 0.0, 0.0, f64::from(sign));
            let throw = |strength: f64| {
                let into: f64 = (0..3).map(|i| motion[i] * normal[i]).sum::<f64>().max(0.0);
                [0, 1, 2].map(|i| (motion[i] - 2.0 * into * normal[i]) * strength - normal[i] * strength / 2.0)
            };
            if destination.shield_on && destination.shield.amount() > 0 && !connection.unlocked {
                // Large and fast things cost the shield more.
                let speed = motion.iter().map(|v| v * v).sum::<f64>().sqrt();
                let weight = (1.0 + body.width * body.width * body.height) * (1.0 + speed);
                if connection.impacts.get(&body.id).is_none_or(|&last| now >= last + IMPACT_PAUSE) {
                    connection.impacts.insert(body.id, now);
                    turned_away += (self.settings.shield_impact as f64 * weight).round() as i64;
                    impact(world, &origin.dimension, from.plane, hit);
                }
                world.repel(body.id, &origin.dimension, back, throw(self.settings.repel_strength));
                connection.seen.insert(body.id, before);
                continue;
            }
            let enter = Basis::of(from.plane, sign);
            let relative = passage::relative(&from, &enter, body.feet, body.height);
            let free = |feet| world.free(&destination.dimension, feet, body.width, body.height);
            let side = destination.exit_side;
            let Some(feet) = passage::exit(&to, side, relative, body.width, body.height, free) else {
                world.repel(body.id, &origin.dimension, back, throw(0.3));
                world.tell(body.id, words::NO_ROOM_BEYOND.msg());
                connection.seen.insert(body.id, before);
                continue;
            };
            let velocity = enter.carry(body.velocity, &Basis::of(to.plane, side));
            if world.teleport(body.id, &origin.dimension, &destination.dimension, feet, velocity) {
                connection.seen.remove(&body.id);
                connection.link.transit(now, body.player);
                world.play(&origin.dimension, hit, "minecraft:block.portal.travel", 0.2, 2.0);
            }
        }
        let shield = &mut self.gates[connection.destination].shield;
        shield.take(turned_away.min(shield.amount()));
        None
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::upgrades::SLOTS;
    /// What dialing takes with the default settings.
    const DIAL_TICKS: u64 = 280;

    /// Gates of 3 by 3 at x 0 and x 20, and one player.
    struct Fake {
        cells: HashMap<Pos, Cell>,
        player: Body,
        moved: Option<Vec3>,
        velocity: Vec3,
        gone: bool,
        held: std::collections::HashSet<[i32; 2]>,
        far_unloaded: bool,
        refreshed: u32,
        brightness: HashMap<Pos, u8>,
        worn: HashMap<Pos, String>,
        surfaces: HashMap<String, Vec<(Pos, i32, i32)>>,
        coats: HashMap<String, (usize, bool, usize)>,
        color: usize,
        walled: bool,
        repelled: Option<(Vec3, Vec3)>,
        told: Vec<String>,
        heard: Vec<String>,
        sparks: u32,
        active: HashSet<Pos>,
        energy: HashMap<Pos, i64>,
        popped: Vec<String>,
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
            Fake { cells, player, moved: None, velocity: [0.0; 3], gone: false, held: Default::default(), far_unloaded: false, refreshed: 0, brightness: HashMap::new(), worn: HashMap::new(), surfaces: HashMap::new(), coats: HashMap::new(), color: 0, walled: false, repelled: None, told: Vec::new(), heard: Vec::new(), sparks: 0, active: Default::default(), energy: HashMap::new(), popped: Vec::new() }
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
            !self.walled
        }

        fn coat(&mut self, _: &str, gate: &str, tint: usize, glow: bool, blocks: &[Pos]) -> bool {
            self.coats.insert(gate.to_string(), (tint, glow, blocks.len()));
            true
        }

        fn surface(&mut self, _: &str, gate: &str, color: usize, _: bool, _: Plane, rectangles: &[(Pos, i32, i32)])
            -> bool {
            if rectangles.is_empty() {
                self.coats.remove(gate);
            }
            self.color = color;
            match rectangles {
                [] => self.surfaces.remove(gate),
                _ => self.surfaces.insert(gate.to_string(), rectangles.to_vec()),
            };
            true
        }

        fn wear(&mut self, _: &str, pos: Pos, block: Option<&str>) -> bool {
            match block {
                Some(block) => self.worn.insert(pos, block.to_string()),
                None => self.worn.remove(&pos),
            };
            true
        }

        fn dangers(&self, _: &str, _: Pos) -> Vec<&'static str> {
            vec!["lava"]
        }

        fn play(&mut self, _: &str, _: Vec3, sound: &str, _: f32, _: f32) {
            self.heard.push(sound.trim_start_matches("minecraft:block.").to_string());
        }

        fn particles(&mut self, _: &str, _: &str, _: Vec3, _: Vec3, _: f64, count: u32) {
            self.sparks += count.max(1);
        }

        fn repel(&mut self, _: u128, _: &str, feet: Vec3, velocity: Vec3) {
            self.repelled = Some((feet, velocity));
        }

        fn tell(&mut self, _: u128, line: Msg) {
            let line = line.english();
            self.told.push(line.to_string());
        }

        fn teleport(&mut self, _: u128, _: &str, _: &str, feet: Vec3, velocity: Vec3) -> bool {
            self.moved = Some(feet);
            self.velocity = velocity;
            true
        }

        fn drain(&mut self, _: &str, core: Pos, most: i64) -> i64 {
            let buffer = self.energy.entry(core).or_default();
            let taken = most.min(*buffer);
            *buffer -= taken;
            taken
        }

        fn build(&mut self, _: &str, blocks: &[(Pos, Built)]) -> bool {
            if self.far_unloaded {
                return false;
            }
            for &(pos, built) in blocks {
                let cell = match built {
                    Built::Core => Cell::Core,
                    Built::Node => Cell::Node,
                    Built::Interface => Cell::Interface,
                    Built::Frame => Cell::Frame,
                    Built::Air => Cell::Empty,
                    Built::Bricks => Cell::Foreign,
                };
                self.cells.insert(pos, cell);
            }
            true
        }

        fn activate(&mut self, _: &str, pos: Pos, light: Option<u8>) -> bool {
            if let Some(light) = light {
                self.brightness.insert(pos, light); self.active.insert(pos) } else { self.active.remove(&pos) };
            true
        }
        fn refresh(&mut self, _: &str, _: Pos, _: bool) {
            self.refreshed += 1;
        }

        fn pop_core(&mut self, _: &str, _: Pos, address: &str) {
            self.popped.push(address.to_string());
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
        gates.register(world, HERE, A, &mut random).unwrap();
        let to = gates.register(world, HERE, B, &mut random).unwrap();
        gates.gates[0].energy.set(CAPACITY);
        for gate in &mut gates.gates {
            gate.access.owner = Some(OWNER);
        }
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
        gates.gates[0].energy.set(0);
        assert_eq!(gates.dial(&mut world, HERE, A, &to, Some(OWNER), 0), Err(Refusal::NoEnergy));
        gates.gates[0].energy.set(CAPACITY);
        gates.dial(&mut world, HERE, A, &to, Some(OWNER), 0).unwrap();
        assert_eq!(gates.gates[0].energy.amount(), CAPACITY, "charged only when it opens");
        gates.tick(&mut world, HERE, DIAL_TICKS);
        let paid = CAPACITY - gates.gates[0].energy.amount();
        assert!(paid > 2_000_000 && gates.gates[1].energy.amount() == paid / 100 * TRANSFER, "{paid}");
        gates.tick(&mut world, HERE, DIAL_TICKS + 20);
        assert!(CAPACITY - gates.gates[0].energy.amount() > paid);
        gates.gates[0].energy.set(0);
        assert_eq!(gates.tick(&mut world, HERE, DIAL_TICKS + 40), [CloseReason::NoEnergy]);
    }

    #[test]
    fn what_cables_bring_is_taken_over_as_fast_as_the_gate_may() {
        let mut world = Fake::new();
        let (mut gates, _) = two(&world);
        gates.gates[0].energy.set(0);
        world.energy.insert(A, 3 * INPUT);
        gates.tick(&mut world, HERE, 1);
        assert_eq!((gates.gates[0].energy.amount(), world.energy[&A]), (INPUT, 2 * INPUT));
        assert!(gates.gates[0].insert(Upgrade::Input));
        gates.tick(&mut world, HERE, 2);
        assert_eq!((gates.gates[0].energy.amount(), world.energy[&A]), (3 * INPUT, 0));
        assert!(gates.take_changed(HERE) && !gates.take_changed(HERE));
    }

    #[test]
    fn upgrades_change_the_gate_and_stay_while_what_they_hold_is_there() {
        let world = Fake::new();
        let (mut gates, _) = two(&world);
        let gate = &mut gates.gates[0];
        assert!(gate.insert(Upgrade::CapacitorBasic) && gate.insert(Upgrade::ShieldModule));
        assert!(!gate.insert(Upgrade::ShieldModule), "one module is enough");
        assert!(gate.insert(Upgrade::ShieldCapacitor) && gate.insert(Upgrade::Efficiency));
        assert_eq!(gate.energy.capacity(), CAPACITY + 100_000_000);
        assert_eq!(gate.shield.capacity(), SHIELD_CAPACITY + SHIELD_CAPACITOR);
        assert_eq!(gate.efficiency(), 10);
        gate.energy.set(CAPACITY + 1);
        assert!(!gate.remove(Upgrade::CapacitorBasic), "its energy would not fit");
        gate.shield.set(SHIELD_CAPACITY + 1);
        assert!(!gate.remove(Upgrade::ShieldCapacitor));
        assert!(gate.remove(Upgrade::ShieldModule), "the charge stays for when one returns");
        assert!(!gate.remove(Upgrade::Input));
        for _ in 0..SLOTS {
            gate.insert(Upgrade::Input);
        }
        assert_eq!(gate.upgrades.len(), SLOTS);
        let mut again = Gates::default();
        again.load(HERE, &gates.save(HERE));
        assert_eq!(again.save(HERE), gates.save(HERE));
        assert_eq!(again.gates[0].energy.amount(), CAPACITY + 1);
        assert_eq!(again.gates[0].shield.amount(), SHIELD_CAPACITY + 1);
    }

    #[test]
    fn a_line_of_the_first_form_is_still_read() {
        let mut gates = Gates::default();
        let world = Fake::new();
        let (made, to) = two(&world);
        let old = format!("{HERE} {to} 2 0 0 7 0 1 - -\n");
        gates.load(HERE, &old);
        assert_eq!(gates.gates.len(), 1);
        assert!(gates.gates[0].shield_on && gates.gates[0].upgrades.is_empty());
        assert_eq!(gates.gates[0].energy.amount(), 0);
        drop(made);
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
        assert!(gate.insert(Upgrade::ShieldModule));
        gate.shield_on = true;
        let secret = gate.keys.create("friend", |most| most - 1).unwrap();
        gate.energy.set(CAPACITY);
        gates.tick(&mut world, HERE, 20);
        assert_eq!(gates.gates[1].shield.amount(), INPUT - SHIELD_UPKEEP);
        gates.dial(&mut world, HERE, A, &to, Some(OWNER), 20).unwrap();
        let open = 20 + DIAL_TICKS;
        gates.tick(&mut world, HERE, open);
        let charged = gates.gates[1].shield.amount();
        walk(&mut gates, &mut world, open + 1);
        assert_eq!(world.moved, None);
        let (back, thrown) = world.repelled.take().expect("thrown back");
        assert!(thrown.iter().any(|v| v.abs() > 0.0) && back != [0.0; 3]);
        assert!(gates.gates[1].shield.amount() < charged - SHIELD_IMPACT, "a player weighs more than the least");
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
    fn a_walled_up_exit_sends_the_traveller_back() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        gates.gates[0].energy.set(CAPACITY);
        gates.dial(&mut world, HERE, A, &to, Some(OWNER), 0).unwrap();
        gates.tick(&mut world, HERE, DIAL_TICKS);
        world.walled = true;
        walk(&mut gates, &mut world, DIAL_TICKS + 1);
        assert!(world.moved.is_none() && world.repelled.is_some());
        assert_eq!(world.told.len(), 1);
    }

    #[test]
    fn a_block_wears_another_until_it_is_taken_off_or_gone() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        let beside = Pos::new(A.x, A.y - 5, A.z);
        assert!(!gates.dress(&world, HERE, beside, "minecraft:stone", false), "not a construction block");
        assert!(gates.dress(&world, HERE, A, "minecraft:stone", false));
        assert!(gates.dress(&world, HERE, A, "minecraft:glowstone", true));
        gates.tick(&mut world, HERE, 1);
        assert_eq!(world.worn[&A], "minecraft:stone");
        gates.gates[0].energy.set(CAPACITY);
        gates.dial(&mut world, HERE, A, &to, Some(OWNER), 1).unwrap();
        gates.tick(&mut world, HERE, 1 + DIAL_TICKS);
        assert_eq!(world.worn[&A], "minecraft:glowstone");

        let mut again = Gates::default();
        again.load(HERE, &gates.save(HERE));
        assert_eq!(again.save(HERE), gates.save(HERE));
        world.worn.clear();
        again.tick(&mut world, HERE, 2);
        assert_eq!(world.worn[&A], "minecraft:stone", "shown again after a restart");
        assert!(again.strip(&mut world, HERE, A) && world.worn.is_empty());
        assert!(!again.strip(&mut world, HERE, A));

        assert!(again.dress(&world, HERE, A, "minecraft:stone", false));
        again.tick(&mut world, HERE, 3);
        world.cells.remove(&A);
        again.tick(&mut world, HERE, 10);
        assert!(world.worn.is_empty() && !again.save(HERE).contains("camo"));
    }

    #[test]
    fn the_scanner_and_the_security_module_tell_what_happens() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        gates.gates[0].energy.set(CAPACITY);
        assert!(gates.gates[0].insert(Upgrade::Scanner) && !gates.gates[0].insert(Upgrade::Scanner));
        assert!(gates.gates[1].insert(Upgrade::Security));
        assert_eq!(gates.scout(&world, HERE, A, Some(OWNER)), None, "not connected");
        gates.dial(&mut world, HERE, A, &to, Some(OWNER), 0).unwrap();
        gates.tick(&mut world, HERE, DIAL_TICKS);
        assert_eq!(gates.scout(&world, HERE, A, Some(OWNER)), Some(vec!["lava"]));
        assert_eq!(gates.scout(&world, HERE, A, Some(OWNER + 1)), None);
        assert_eq!(gates.unlock(HERE, A, "wrong", OWNER, DIAL_TICKS), Err(Refusal::WrongKey));
        let from = gates.gates[0].address.clone();
        assert_eq!(gates.gates[1].log, [format!("connection from {from}"), format!("wrong key from {from}")]);
        assert!(gates.gates[0].log.is_empty(), "no security module there");
        assert_eq!(gates.turn_share(HERE, A, Some(OWNER)), Ok(words::SHARE_SET.with([raw(0)])));
        let mut again = Gates::default();
        again.load(HERE, &gates.save(HERE));
        again.load(HERE, &gates.save(HERE));
        assert_eq!(again.gates[1].log, gates.gates[1].log);
        assert_eq!(again.gates[0].shield_share, 0);
    }

    #[test]
    fn the_light_of_a_connected_gate_can_be_changed() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        gates.gates[0].energy.set(CAPACITY);
        gates.dial(&mut world, HERE, A, &to, Some(OWNER), 0).unwrap();
        gates.tick(&mut world, HERE, DIAL_TICKS);
        assert_eq!(world.brightness[&A], 10);
        assert_eq!(gates.turn_light(HERE, A, Some(OWNER)), Ok(words::LIGHT_SET.with([raw(15)])));
        gates.tick(&mut world, HERE, DIAL_TICKS + 1);
        assert_eq!(world.brightness[&A], 15);
        assert_eq!(gates.turn_light(HERE, A, Some(OWNER + 1)), Err(Refusal::Denied));
        let mut again = Gates::default();
        again.load(HERE, &gates.save(HERE));
        assert_eq!(again.gates[0].light, 15);
    }

    #[test]
    fn range_and_wireless_modules_carry_a_tablet_further() {
        let world = Fake::new();
        let (mut gates, _) = two(&world);
        let feet = [f64::from(A.x) + 40.0, f64::from(A.y), f64::from(A.z)];
        assert!(!gates.tablet_reaches(HERE, A, HERE, feet, OWNER));
        assert!(gates.gates[0].insert(Upgrade::Range));
        assert!(gates.tablet_reaches(HERE, A, HERE, feet, OWNER));
        let elsewhere = "minecraft:the_nether";
        assert!(!gates.tablet_reaches(HERE, A, elsewhere, feet, OWNER));
        assert!(gates.gates[0].insert(Upgrade::Wireless) && !gates.gates[0].insert(Upgrade::Wireless));
        assert!(gates.tablet_reaches(HERE, A, elsewhere, feet, OWNER));
        assert!(!gates.tablet_reaches(HERE, A, elsewhere, feet, OWNER + 1), "not a stranger's");
        let found = gates.tablet_near(elsewhere, feet, OWNER);
        assert_eq!(found, [(gates.gates[0].address.clone(), HERE.to_string(), A)]);
    }

    #[test]
    fn saved_gates_come_back() {
        let world = Fake::new();
        let (gates, _) = two(&world);
        let mut again = Gates::default();
        again.load("minecraft:the_nether", &gates.save("minecraft:overworld"));
        assert!(again.gates.is_empty());
        again.load("minecraft:overworld", &gates.save("minecraft:overworld"));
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
        gates.gates[1].energy.set(CAPACITY);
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
    fn a_core_that_is_gone_leaves_an_item_and_its_gate_goes_with_it() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        gates.gates[1].energy.set(5);
        gates.dial(&mut world, HERE, A, &to, Some(OWNER), 0).unwrap();
        world.far_unloaded = true;
        gates.tick(&mut world, HERE, 1);
        assert!(world.popped.is_empty(), "not loaded is not gone");
        world.far_unloaded = false;
        world.cells.remove(&B);
        assert_eq!(gates.tick(&mut world, HERE, 2), [CloseReason::Damaged]);
        gates.tick(&mut world, HERE, 3);
        assert_eq!(world.popped, [to.clone()], "once");
        assert!(world.held.is_empty() && gates.take_urgent(HERE));
        assert_eq!(gates.dial(&mut world, HERE, A, &to, Some(OWNER), 4), Err(Refusal::UnknownAddress));
        let mut again = Gates::default();
        assert_eq!(again.load(HERE, &gates.save(HERE)), 0);
        assert!(again.gates[1].carried);
        const FAR: &str = "minecraft:the_nether";
        again.place(&mut world, FAR, A, Some(&to), Some(OTHER), |_| 1);
        let moved = &again.gates[1];
        assert_eq!((moved.dimension.as_str(), moved.core, moved.carried, moved.energy.amount()), (FAR, A, false, 5));
        assert_eq!(moved.access.owner, Some(OWNER), "setting it down does not hand it over");
        assert!(again.take_urgent(HERE) && again.take_urgent(FAR));
    }

    #[test]
    fn a_new_core_is_a_new_gate_of_whoever_placed_it() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        // A bare Core, with no frame yet.
        let lone = Pos::new(40, 0, 0);
        world.cells.insert(lone, Cell::Core);
        gates.place(&mut world, HERE, lone, None, Some(OTHER), |_| 3);
        assert_eq!(gates.gates[2].access.owner, Some(OTHER));
        assert_eq!(gates.register(&world, HERE, lone, |_| 1), Ok(gates.gates[2].address.clone()));
        assert!(gates.permitted(HERE, lone, Some(OWNER), Permission::Configure).is_err());
        // Set down where a gate is still on record, it takes nothing over and the old one is not lost.
        gates.place(&mut world, HERE, B, None, Some(OTHER), |_| 2);
        assert!(gates.gates[1].carried);
        assert_eq!(world.popped, [to]);
    }

    #[test]
    fn lines_that_cannot_be_read_or_are_older_are_not_lost() {
        let mut gates = Gates::default();
        // The second form as it was first written, without the carried field.
        let old = format!("2 {HERE} 0MSS885 2 0 0 7 0 0 - - 41 0 capacitor_basic\n");
        assert_eq!(gates.load(HERE, &(old + "9 something newer\n")), 1);
        assert_eq!(gates.gates[0].energy.amount(), 41);
        assert!(!gates.gates[0].carried);
        assert!(gates.save(HERE).ends_with("9 something newer\n"));
    }

    #[test]
    fn the_configuration_reaches_gates_that_are_already_there() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        let (settings, _) = Settings::parse("baseCapacity = 7\nticksPerCharacter = 1\nmaxSpan = 3\n");
        gates.configure(settings);
        assert_eq!(gates.gates[1].energy.capacity(), 7);
        assert_eq!(gates.gates[0].energy.amount(), CAPACITY, "kept even where it no longer fits");
        gates.dial(&mut world, HERE, A, &to, Some(OWNER), 0).unwrap();
        assert_eq!(gates.tick(&mut world, HERE, 7), []);
        assert!(gates.gates[1].energy.amount() <= 7);
    }

    #[test]
    fn a_core_nobody_set_down_has_no_owner_until_a_player_moves_it() {
        let mut world = Fake::new();
        let mut gates = Gates::default();
        gates.register(&world, HERE, A, |_| 1).unwrap();
        assert!(gates.permitted(HERE, A, Some(OTHER), Permission::Dial).is_ok(), "anyone may use it");
        assert!(gates.permitted(HERE, A, Some(OTHER), Permission::Configure).is_err());
        let address = gates.gates[0].address.clone();
        world.cells.remove(&A);
        gates.tick(&mut world, HERE, 1);
        gates.place(&mut world, HERE, A, Some(&address), Some(OTHER), |_| 1);
        assert!(gates.permitted(HERE, A, Some(OTHER), Permission::Configure).is_ok());
    }

    #[test]
    fn a_reserved_destination_is_built_when_first_dialed() {
        let mut world = Fake::new();
        let (mut gates, _) = two(&world);
        let vault = gates.reserve("buried_vault", |_| 1).unwrap();
        assert_eq!(gates.reserve("buried_vault", |_| 2), Some(vault.clone()), "one address");
        assert_eq!(gates.reserve("nowhere", |_| 1), None);
        let core = crate::reserved::builtin()[0].core();
        gates.tick(&mut world, HERE, 1);
        assert!(world.popped.is_empty(), "not built yet is not gone");
        let mut again = Gates::default();
        again.load(HERE, &gates.save(HERE));
        assert!(again.gates[2].unbuilt && again.gates[2].definition.as_deref() == Some("buried_vault"));
        gates.gates[0].energy.set(CAPACITY);
        gates.dial(&mut world, HERE, A, &vault, Some(OWNER), 1).unwrap();
        gates.tick(&mut world, HERE, 2);
        assert_eq!(gates.tick(&mut world, HERE, 1 + DIAL_TICKS), []);
        let built = &gates.gates[2];
        assert!(!built.unbuilt && built.energy.amount() > 60_000_000 && built.upgrades == [Upgrade::CapacitorAdvanced]);
        assert_eq!(world.cells[&core], Cell::Core);
        assert!(shape(&world, built).is_ok(), "the drawing is a gate");
        gates.tick(&mut world, HERE, 3 + DIAL_TICKS);
        assert!(world.popped.is_empty());
    }

    #[test]
    fn destinations_have_an_address_from_the_start_and_stand_where_someone_is() {
        let mut world = Fake::new();
        let (mut gates, _) = two(&world);
        gates.catalogue[0].address = "027MC9O".into();
        gates.reserve_all(HERE, |_| 1);
        gates.reserve_all(HERE, |_| 2);
        assert_eq!(gates.gates.len(), 3, "once, and only those of this dimension");
        assert_eq!(gates.gates[2].address, "027MC9O");
        gates.tick(&mut world, HERE, 20);
        assert!(!gates.gates[2].unbuilt && world.cells[&gates.catalogue[0].core()] == Cell::Core);
    }

    #[test]
    fn a_connection_is_heard_from_the_first_character_to_its_end() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        gates.gates[0].energy.set(CAPACITY);
        gates.dial(&mut world, HERE, A, &to, Some(OWNER), 0).unwrap();
        for now in 1..=DIAL_TICKS {
            gates.tick(&mut world, HERE, now);
        }
        assert_eq!(world.heard.iter().filter(|s| *s == "note_block.chime").count(), 7);
        assert_eq!(world.heard.iter().filter(|s| *s == "portal.trigger").count(), 2);
        gates.close(&mut world, HERE, A, Some(OWNER)).unwrap();
        assert_eq!(world.heard.iter().filter(|s| *s == "beacon.deactivate").count(), 2);
    }

    #[test]
    fn only_a_machine_at_an_interface_of_a_gate_with_the_module_controls_it() {
        let mut world = Fake::new();
        let (mut gates, _) = two(&world);
        let blocks = shape(&world, &gates.gates[0]).unwrap().blocks;
        let inlet = blocks.into_iter().find(|p| world.cells[p] == Cell::Frame).unwrap();
        world.cells.insert(inlet, Cell::Interface);
        let beside = Pos::new(inlet.x, inlet.y, inlet.z + 1);
        assert!(!gates.automated(&world, HERE, A, beside), "no module");
        assert!(gates.gates[0].insert(Upgrade::Automation));
        assert!(gates.automated(&world, HERE, A, beside));
        assert!(!gates.automated(&world, HERE, A, Pos::new(inlet.x, inlet.y, inlet.z + 2)));
    }

    #[test]
    fn another_mod_asks_and_commands_a_gate_through_its_interface() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        gates.gates[0].energy.set(CAPACITY);
        let blocks = shape(&world, &gates.gates[0]).unwrap().blocks;
        let inlet = blocks.into_iter().find(|p| world.cells[p] == Cell::Frame).unwrap();
        world.cells.insert(inlet, Cell::Interface);
        let status = gates.control(&mut world, HERE, inlet, "status", 0).unwrap();
        assert!(status.contains("state=idle") && status.contains(&format!("energy={CAPACITY}")));
        assert_eq!(gates.control(&mut world, HERE, inlet, &format!("dial {to}"), 0), None, "no module");
        assert!(gates.gates[0].insert(Upgrade::Automation));
        assert_eq!(gates.control(&mut world, HERE, inlet, "close", 0), None, "nothing to close");
        assert_eq!(gates.control(&mut world, HERE, inlet, "dial NOWHERE", 0), None);
        assert_eq!(gates.control(&mut world, HERE, inlet, &format!("dial {to}"), 0), Some(String::new()));
        let status = gates.control(&mut world, HERE, inlet, "status", 1).unwrap();
        assert!(status.contains("state=dialing") && status.contains(&format!("destination={to}")));
        assert_eq!(gates.control(&mut world, HERE, inlet, "close", 1), Some(String::new()));
        assert_eq!(gates.control(&mut world, HERE, A, "status", 1), None, "not an Interface");
    }

    #[test]
    fn a_tinted_and_glowing_gate_is_coated_while_open_and_the_look_is_saved() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        gates.gates[0].energy.set(CAPACITY);
        for setting in ["tint", "glow", "particles", "emissive"] {
            gates.turn_look(HERE, A, Some(OWNER), setting).unwrap();
        }
        assert_eq!(gates.turn_look(HERE, A, Some(OWNER + 1), "tint"), Err(Refusal::Denied));
        gates.dial(&mut world, HERE, A, &to, Some(OWNER), 0).unwrap();
        for now in 1..=DIAL_TICKS + 20 {
            gates.tick(&mut world, HERE, now);
        }
        assert_eq!(world.coats.len(), 1, "only the gate that asks for it");
        assert_eq!(world.coats.values().next().map(|c| (c.0, c.1)), Some((1, true)));
        assert!(world.sparks > 0, "particles");
        let mut again = Gates::default();
        again.load(HERE, &gates.save(HERE));
        assert_eq!(again.gates[0].look, Look { emissive: false, tint: 1, glow: true, particles: true, ..Look::default() });
        assert_eq!(again.gates[1].look, Look::default());
        gates.close(&mut world, HERE, A, Some(OWNER)).unwrap();
        gates.tick(&mut world, HERE, DIAL_TICKS + 21);
        assert!(world.coats.is_empty() && world.surfaces.is_empty());
    }

    #[test]
    fn a_surface_that_is_not_the_default_is_left_to_the_clients() {
        let mut world = Fake::new();
        let (mut gates, to) = two(&world);
        gates.gates[0].energy.set(CAPACITY);
        gates.turn_look(HERE, A, Some(OWNER), "opacity").unwrap();
        gates.dial(&mut world, HERE, A, &to, Some(OWNER), 0).unwrap();
        for now in 1..=DIAL_TICKS + 1 {
            gates.tick(&mut world, HERE, now);
        }
        assert_eq!(world.surfaces.len(), 1, "the other end keeps the display");
        let sheets = gates.sheets(HERE);
        assert_eq!((sheets.len(), sheets[0].opacity, sheets[0].width), (1, 85, 3));
        let mut again = Gates::default();
        again.load(HERE, &gates.save(HERE));
        assert_eq!(again.gates[0].look.opacity, 85);
        gates.close(&mut world, HERE, A, Some(OWNER)).unwrap();
        gates.tick(&mut world, HERE, DIAL_TICKS + 2);
        assert!(gates.sheets(HERE).is_empty());
    }

    #[test]
    fn a_woken_place_is_released_though_the_core_has_moved() {
        let mut world = Fake::new();
        let (mut gates, _) = two(&world);
        gates.wake(&mut world, HERE, B, 0);
        assert!(!world.held.is_empty());
        gates.gates[1].core = Pos::new(5000, 70, 5000);
        gates.tick(&mut world, HERE, AWAKE_TICKS);
        assert!(world.held.is_empty());
    }

    #[test]
    fn a_destination_in_another_dimension_is_built_by_its_own_level() {
        const FAR: &str = "minecraft:the_nether";
        let mut world = Fake::new();
        let (mut gates, _) = two(&world);
        let station = gates.reserve("nether_station", |_| 2).unwrap();
        gates.gates[0].energy.set(CAPACITY);
        gates.dial(&mut world, HERE, A, &station, Some(OWNER), 0).unwrap();
        assert_eq!(gates.tick(&mut world, HERE, DIAL_TICKS), []);
        assert!(gates.gates[2].unbuilt);
        gates.tick(&mut world, FAR, DIAL_TICKS);
        assert!(!gates.gates[2].unbuilt);
        assert_eq!(gates.tick(&mut world, HERE, DIAL_TICKS + 1), []);
        assert!(gates.gates[2].energy.amount() > 30_000_000, "open, and the share arrived");
    }

    #[test]
    fn an_interface_takes_energy_closes_on_a_signal_and_tells_comparators() {
        let mut world = Fake::new();
        let (mut gates, b) = two(&world);
        // The frame block of the first gate becomes its Interface.
        let inlet = *world.cells.iter().find(|(p, c)| p.x < 10 && **c == Cell::Frame).unwrap().0;
        world.cells.insert(inlet, Cell::Interface);
        world.energy.insert(inlet, 500);
        gates.gates[0].energy.set(0);
        gates.tick(&mut world, HERE, 0);
        assert_eq!(gates.gates[0].inlets, [inlet]);
        assert_eq!(gates.gates[0].energy.amount(), 500);
        gates.gates[0].energy.set(CAPACITY);
        gates.dial(&mut world, HERE, A, &b, Some(OWNER), 1).unwrap();
        gates.tick(&mut world, HERE, 2);
        assert_eq!(world.refreshed, 1);
        assert!(gates.signal(&mut world, HERE, inlet, true), "a pulse closes");
        assert!(!gates.signal(&mut world, HERE, inlet, true), "a held signal is one pulse");
        gates.tick(&mut world, HERE, 3);
        assert_eq!(world.refreshed, 2);
    }

    #[test]
    fn a_card_in_the_core_offers_the_key_to_its_gate() {
        let mut world = Fake::new();
        let (mut gates, b) = two(&world);
        gates.gates[1].upgrades = vec![Upgrade::ShieldModule];
        gates.gates[1].shield_on = true;
        let secret = gates.gates[1].keys.create("friend", |most| most - 1).unwrap();
        assert_eq!(gates.take_card(HERE, A, Some(OWNER + 1), &b, &secret), Err(Refusal::Denied));
        gates.take_card(HERE, A, Some(OWNER), &b, &secret).unwrap();
        gates.gates[0].energy.set(CAPACITY);
        gates.dial(&mut world, HERE, A, &b, Some(OWNER), 0).unwrap();
        gates.tick(&mut world, HERE, DIAL_TICKS);
        assert_eq!(gates.unlock(HERE, A, "", OWNER + 1, DIAL_TICKS), Err(Refusal::Denied), "not a stranger's card");
        assert_eq!(gates.unlock(HERE, A, "", OWNER, DIAL_TICKS), Ok(()));
        let mut again = Gates::default();
        again.load(HERE, &gates.save(HERE));
        assert_eq!(again.gates[0].cards.get(&b), Some(&secret));
    }

    #[test]
    fn a_device_sees_the_gates_near_it_and_their_connection() {
        let mut world = Fake::new();
        let (mut gates, b) = two(&world);
        let near = gates.near(HERE, [2.5, 1.0, 0.5], 32, OWNER);
        assert_eq!(near.len(), 2);
        assert!(near[0].1 == A, "the nearest first");
        assert!(gates.near(HERE, [2.5, 1.0, 0.5], 5, OWNER).len() == 1);
        assert_eq!(gates.near(HERE, [2.5, 1.0, 0.5], 32, OWNER + 1), [], "not a stranger's");
        assert_eq!(gates.status(HERE, A, 0).english(), "idle");
        gates.gates[0].energy.set(CAPACITY);
        gates.dial(&mut world, HERE, A, &b, Some(OWNER), 0).unwrap();
        assert_eq!(gates.status(HERE, A, 0).english(), format!("dialing {b}"));
        gates.tick(&mut world, HERE, DIAL_TICKS);
        assert!(gates.status(HERE, A, DIAL_TICKS).english().starts_with(&format!("open to {b}, ")));
        assert_eq!(gates.destination(HERE, A), Some(b));
        assert_eq!(gates.toggle_shield(HERE, A, Some(OWNER)), Err(Refusal::NoShieldModule));
        assert_eq!(gates.toggle_open(HERE, A, Some(OWNER + 1)), Err(Refusal::Denied));
    }

    #[test]
    fn a_gate_lights_as_it_dials_and_goes_dark_after() {
        let mut world = Fake::new();
        let (mut gates, b) = two(&world);
        gates.gates[0].energy.set(CAPACITY);
        gates.dial(&mut world, HERE, A, &b, Some(OWNER), 0).unwrap();
        gates.tick(&mut world, HERE, 0);
        assert!(world.active.is_empty());
        gates.tick(&mut world, HERE, gates.settings.ticks_per_character * 2);
        assert_eq!(world.active.len(), 2, "two characters, two nodes");
        gates.tick(&mut world, HERE, DIAL_TICKS);
        let whole = world.active.len();
        assert_eq!(world.surfaces.len(), 2, "both openings");
        assert!(world.surfaces.values().all(|r| r.len() == 1 && (r[0].1, r[0].2) == (3, 3)));
        assert!(whole > 7 && world.active.contains(&A));
        assert_eq!(gates.turn_color(HERE, A, Some(OWNER)), Ok(words::COLOR_SET.with([crate::colors::word(1)])));
        gates.tick(&mut world, HERE, DIAL_TICKS);
        assert_eq!(world.surfaces.len(), 2, "shown anew in the new colour");
        gates.close(&mut world, HERE, A, Some(OWNER)).unwrap();
        gates.tick(&mut world, HERE, DIAL_TICKS + 1);
        assert!(world.active.is_empty() && world.surfaces.is_empty());

        // A restart leaves blocks lit; loading the gate puts them out.
        world.active.insert(A);
        let mut again = Gates::default();
        again.load(HERE, &gates.save(HERE));
        again.tick(&mut world, HERE, 1);
        assert!(world.active.is_empty());
    }

    #[test]
    fn the_sides_and_members_of_a_gate_are_kept() {
        let world = Fake::new();
        let (mut gates, _) = two(&world);
        gates.turn_entry(HERE, A, Some(OWNER)).unwrap();
        gates.turn_exit(HERE, A, Some(OWNER)).unwrap();
        assert_eq!(gates.turn_exit(HERE, A, Some(OWNER + 1)), Err(Refusal::Denied));
        gates.set_member(HERE, A, Some(OWNER), OWNER + 1, true).unwrap();
        let mut again = Gates::default();
        again.load(HERE, &gates.save(HERE));
        let gate = &again.gates[0];
        assert_eq!((gate.entry_side, gate.exit_side), (-1, -1));
        assert_eq!(gate.access.members().collect::<Vec<_>>(), [OWNER + 1]);
    }

    #[test]
    fn energy_reaches_another_dimension_and_is_saved_there() {
        const FAR: &str = "minecraft:the_nether";
        let mut world = Fake::new();
        let mut gates = Gates::default();
        let mut n = 0;
        let mut random = |most: usize| {
            n += 1;
            n % most
        };
        gates.register(&world, HERE, A, &mut random).unwrap();
        let to = gates.register(&world, FAR, B, &mut random).unwrap();
        gates.gates[0].energy.set(CAPACITY);
        gates.dial(&mut world, HERE, A, &to, None, 0).unwrap();
        gates.tick(&mut world, HERE, DIAL_TICKS);
        assert!(gates.gates[1].energy.amount() > 0);
        assert!(gates.take_changed(FAR));
    }

}
