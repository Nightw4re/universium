//! Astra Porta for Horizon, a first slice: the construction blocks, gates with addresses, dialing by command and
//! players and entities passing through.
//! Gates are saved and their chunks held while connected; the Core stores energy that connections cost; gates have an
//! owner, access keys, upgrades with capacitors, and a shield.

mod camo;
mod colors;
mod devices;
mod finds;
mod gates;
mod inventory;
mod reserved;
mod rules;
mod screen;
mod settings;
mod surface;
mod upgrades;
mod words;
mod writings;

use mod_api::serde_json::Value;
use mod_api::StateLight;
use mod_api::CapabilityKey;
use mod_api::{
    ClientHost, IPayloadContext, IPayloadHandler, LightCoords, LightLayer, ModelInstance, Overlay, PayloadBytes, PayloadHandleError,
    PayloadId, StandaloneModelsEvent, SubmitCustomGeometryEvent,
};
use mod_api::{DatapackField, DatapackFieldKind, DatapackRegistrySync, DatapackValue};
use mod_api::{MenuClickedEvent, MenuClosedEvent, MenuReplace, MenuSlotBacking};
use words::{Msg, raw, yes};
use std::sync::{Mutex, OnceLock};

use crate::rules::geometry::{Cell, Pos, Plane};
use crate::rules::passage::Vec3;
use mod_api::{
    AttachmentCodec, AttachmentError, AttachmentType, Compound, ModEnergyBuffer, Holder, LevelLoadEvent, Registrar, Tag, TicketController,
    Block, BlocksEvent, Command, HostBlockStates, CommandArgumentValue, CommandSource, Flow, Hooks, PlayerRef, RegisterCommandsEvent,
    RegistrationContext,
    BlockPart, SetPlacedByEvent, BlockUpdateFlags, RightClickItemEvent, CustomClickActionEvent, MobCategory, StateCollision, RegisterBlockTintSourcesEvent, BlockTintSource, TintLayer, BlockMetadata, BlockState, EntityJoinLevelEvent, BlockStateProperty, UseWithoutItemEvent, LevelTicksHost, LevelHost, NeighborChangedEvent, HasAnalogOutputEvent, AnalogOutputEvent, NeighbourUpdate, DataLoadContext, LootTableLoadEvent, Config, ConfigFile, ConfigKind, ConfigLoadingEvent, ConfigReloadingEvent, RegisterConfigsEvent,
    RunModCommandEvent, Identifier, Hand, InteractionResult, Item, ItemKey, ItemStack, ItemsEvent, UseItemOnBlockEvent, UsePhase, ServerHost, ServerTickEvent, ServerTickPhase, Text,
    EntityRef, HostSide, LevelTickPostEvent, PermissionLevel, ConsoleLevel,
};

use std::collections::{HashMap, HashSet};
use std::sync::Arc;

use crate::gates::{Body, Gates, Refusal, World, visitor};
use crate::rules::security::Permission;
use crate::upgrades::Upgrade;
use crate::reserved::Built;
use crate::rules::geometry::Status;
use crate::writings::{Part, WRITINGS};
use crate::settings::{DEFAULT_TEXT, Settings};

/// What this client was last told to draw.
#[derive(Default)]
struct Received {
    sheets: Vec<surface::Sheet>,
    /// The game time it was first drawn at.
    seen: Option<i64>,
}

struct Receiver(Arc<Mutex<Received>>);

impl IPayloadHandler for Receiver {
    fn handle(&self, payload: PayloadBytes, _: &mut dyn IPayloadContext) -> Result<(), PayloadHandleError> {
        let mut received = self.0.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        *received = Received { sheets: surface::read(&payload.0), seen: None };
        Ok(())
    }
}

/// What another mod calls: `status`, `dial <address>` or `close`, answered with `key=value` lines, an empty text for
/// done, or nothing when refused.
type Control = dyn Fn(&mut dyn ServerHost, &str) -> Option<String>;

/// The control of a gate through its Interfaces. Another mod needs no code of this one: it makes the same key from
/// the name and the signature, and asks the block for it (`LevelRef::capability`).
const PORTAL_CONTROL: CapabilityKey<Control> = CapabilityKey::new("astraporta:portal_control");

/// What a Core block takes from cables before its gate takes it over, enough for any input upgrades.
const INLET: i32 = 100_000_000;

const BLOCKS: [(&str, Cell); 4] = [
    ("astraporta:portal_frame", Cell::Frame),
    ("astraporta:portal_node", Cell::Node),
    ("astraporta:portal_core", Cell::Core),
    ("astraporta:portal_interface", Cell::Interface),
];

const COMMANDS: [&str; 13] = [
    "astraporta address <core:block_pos>",
    "astraporta dial <core:block_pos> <address:word>",
    "astraporta close <core:block_pos>",
    "astraporta public <core:block_pos> <on:word>",
    "astraporta allow <core:block_pos> <who:player> <on:word>",
    "astraporta key <core:block_pos> <name:word>",
    "astraporta revoke <core:block_pos> <name:word>",
    "astraporta unlock <core:block_pos> <secret:word>",
    "astraporta unlock <core:block_pos>",
    "astraporta shield <core:block_pos> <on:word>",
    "astraporta status <core:block_pos>",
    "astraporta remove <core:block_pos> <upgrade:word>",
    "astraporta reserve <destination:text>",
];

/// What never travels: what hangs on a wall or only marks a place, and the dragon, which must not leave its fight.
/// The tag of the display entities that fill an opening.
const SURFACE: &str = "astraporta_surface";

const STAYS: [&str; 10] = [
    "minecraft:marker",
    "minecraft:interaction",
    "minecraft:text_display",
    "minecraft:block_display",
    "minecraft:item_display",
    "minecraft:painting",
    "minecraft:item_frame",
    "minecraft:glow_item_frame",
    "minecraft:leash_knot",
    "minecraft:ender_dragon",
];

/// The game's console and log; the `log` crate of a native mod goes nowhere.
fn warn(host: &dyn ServerHost, line: &str) {
    let _ = host.messages().console_log("astraporta", ConsoleLevel::Warn, line);
}

fn item_key(host: &dyn ServerHost, upgrade: Upgrade) -> Option<ItemKey> {
    host.item_key(&Identifier::parse(&format!("astraporta:{}", upgrade.id())).ok()?)
}

/// Leaves an item in the level, as a broken block does.
fn pop(host: &mut dyn ServerHost, dimension: &str, pos: Pos, stack: ItemStack) -> bool {
    let Some(level) = host.level(dimension) else { return false };
    match level.pop_resource(host, [pos.x, pos.y, pos.z], stack) {
        Ok(_) => true,
        Err(error) => {
            warn(host, &format!("No item was left at {pos:?}: {error:?}"));
            false
        }
    }
}

/// For keys, which are secrets.
#[cfg(target_arch = "wasm32")]
fn secure_random(_: usize) -> usize {
    unreachable!("the mod is native only")
}

/// For keys, which are secrets.
#[cfg(not(target_arch = "wasm32"))]
fn secure_random(most: usize) -> usize {
    let mut bytes = [0; 8];
    getrandom::fill(&mut bytes).expect("the system gives random bytes");
    (u64::from_le_bytes(bytes) % most as u64) as usize
}

#[derive(Default)]
struct State {
    gates: Gates,
    /// Configuration lines that could not be used, not yet told.
    refused: Vec<String>,
    ticks: u64,
    random: u64,
    /// Dimensions whose gates a command changed since their level last saved them.
    changed: HashSet<String>,
    /// The module windows the players have open.
    windows: HashMap<u128, devices::Window>,
}

/// Addresses are public names, not secrets: a small generator seeded by the time of the asking is enough.
fn next_random(seed: &mut u64, ticks: u64, most: usize) -> usize {
    *seed = seed.wrapping_mul(6364136223846793005).wrapping_add(ticks | 1);
    (*seed >> 33) as usize % most
}

#[derive(Default)]
struct AstraPorta {
    state: Arc<Mutex<State>>,
    wires: Arc<Mutex<Wires>>,
    tickets: OnceLock<TicketController>,
    /// The client's side of the surfaces.
    sheets: Arc<Mutex<Received>>,
    /// What the players of each dimension were last told to draw.
    told: Mutex<HashMap<String, Vec<u8>>>,
}

/// The gates of a dimension, saved with its level.
static SAVED: AttachmentType<String> = AttachmentType {
    namespace: "astraporta",
    name: "gates",
    default: String::new,
    codec: Some(AttachmentCodec {
        encode: |text| Ok([("gates".into(), Tag::String(text.as_str().into()))].into()),
        decode: |data: &Compound| match data.get(&"gates".into()) {
            Some(Tag::String(text)) => text.to_string().map_err(|_| AttachmentError::Decode),
            _ => Err(AttachmentError::Decode),
        },
    }),
    copy_on_death: false,
    sync: false,
};

struct Game<'a> {
    host: &'a mut dyn ServerHost,
    tickets: Option<TicketController>,
    /// The entities of the last look around a gate, to move them by.
    seen: HashMap<u128, EntityRef>,
    /// What the Interfaces are told, for the tick that opens and closes connections.
    wires: Option<&'a Mutex<Wires>>,
}

impl<'a> Game<'a> {
    fn host(&self) -> &dyn ServerHost {
        &*self.host
    }

    fn new(host: &'a mut dyn ServerHost, tickets: Option<TicketController>) -> Self {
        Game { host, tickets, seen: HashMap::new(), wires: None }
    }

    /// What stands at a position, or none where nothing is loaded.
    fn block(&self, dimension: &str, pos: [i32; 3]) -> Option<Cell> {
        let level = self.host.level(dimension)?;
        let state = level.block_state(&*self.host, pos)?;
        if self.host.block_states().is_air(state) == Some(true) {
            return Some(Cell::Empty);
        }
        let ours = BLOCKS.iter().find(|b| self.host.block_key(b.0) == Some(state.block()));
        Some(ours.map_or(Cell::Foreign, |b| b.1))
    }

    fn player(&self, id: u128) -> Option<PlayerRef> {
        self.host.players().server_players().into_iter().find(|p| p.uuid() == id)
    }
}

impl World for Game<'_> {
    fn cell(&self, dimension: &str, pos: Pos) -> Cell {
        self.block(dimension, [pos.x, pos.y, pos.z]).unwrap_or(Cell::Unloaded)
    }

    fn travellers(&mut self, dimension: &str, min: Vec3, max: Vec3) -> Vec<Body> {
        self.seen.clear();
        let online: HashSet<u128> = self.host.players().server_players().into_iter().map(|p| p.uuid()).collect();
        let inside = |at: Vec3| (0..3).all(|i| at[i] >= min[i] && at[i] <= max[i]);
        let mut bodies = Vec::new();
        for id in &online {
            let Some(player) = self.player(*id) else { continue };
            let entity = player.entity();
            let here = entity.level(&*self.host).is_some_and(|level| level.dimension_id() == dimension);
            // A rider goes with what they ride.
            if !here || entity.is_passenger(&*self.host) == Some(true) {
                continue;
            }
            let Some(feet) = entity.position(&*self.host).filter(|feet| inside(*feet)) else { continue };
            // The size of a standing player; a smaller pose only finds more room than it needs.
            bodies.push(Body { id: *id, feet, width: 0.6, height: 1.8, velocity: [0.0; 3], player: true });
        }
        let Some(level) = self.host.level(dimension) else { return bodies };
        // Whether a kind of entity is in the data packs' tag, asked once a kind.
        let mut tagged: HashMap<String, bool> = HashMap::new();
        for entity in level.entities_in(&*self.host, min, max).unwrap_or_default() {
            if entity.is_passenger(&*self.host) == Some(true) || entity.is_alive(&*self.host) == Some(false) {
                continue;
            }
            let Some(kind) = entity.kind(&*self.host) else { continue };
            let kind = kind.id(&*self.host).to_string();
            let stays = *tagged.entry(kind.clone()).or_insert_with(|| {
                let tags = self.host.tags().entity_type_tags(&kind).unwrap_or_default();
                tags.into_iter().any(|tag| self.host.tags().name(tag).is_some_and(|name| name.to_string() == "astraporta:no_travel"))
            });
            if stays || STAYS.contains(&kind.as_str()) {
                continue;
            }
            let Some(id) = entity.uuid(self.host).filter(|id| !online.contains(id)) else { continue };
            let (Some(feet), Some([width, height])) = (entity.position(&*self.host), entity.dimensions(&*self.host))
            else {
                continue;
            };
            let velocity = entity.velocity(&*self.host).unwrap_or([0.0; 3]);
            let riders = entity.indirect_passengers(&*self.host).unwrap_or_default();
            let player = riders.into_iter().any(|r| r.uuid(self.host).is_some_and(|r| online.contains(&r)));
            self.seen.insert(id, entity);
            bodies.push(Body { id, feet, width, height, velocity, player });
        }
        bodies
    }

    fn free(&self, dimension: &str, feet: Vec3, width: f64, height: f64) -> bool {
        let range = |from: f64, to: f64| (from + 1e-4).floor() as i32..=(to - 1e-4).floor() as i32;
        let half = width / 2.0;
        range(feet[0] - half, feet[0] + half).all(|x| {
            range(feet[1], feet[1] + height).all(|y| {
                range(feet[2] - half, feet[2] + half).all(|z| {
                    self.block(dimension, [x, y, z]) == Some(Cell::Empty)
                })
            })
        })
    }

    fn drain(&mut self, dimension: &str, core: Pos, most: i64) -> i64 {
        let Some(level) = self.host.level(dimension) else { return 0 };
        let Some(entity) = self.host.block_entity(level, [core.x, core.y, core.z]) else { return 0 };
        let Some(&Tag::Int(stored)) = entity.data(&*self.host).as_ref().and_then(|data| data.get(&"energy".into()))
        else {
            return 0;
        };
        let taken = i64::from(stored.max(0)).min(most);
        if taken == 0 {
            return 0;
        }
        let data: Compound = [("energy".into(), Tag::Int(stored - taken as i32))].into();
        match entity.merge_data(self.host, data) {
            Ok(_) => taken,
            Err(error) => {
                warn(self.host, &format!("Energy of the Core at {core:?} was not taken: {error:?}"));
                0
            }
        }
    }

    fn pop_core(&mut self, dimension: &str, core: Pos, address: &str) {
        let Some(item) = Identifier::parse("astraporta:portal_core").ok().and_then(|id| self.host.item_key(&id)) else {
            return;
        };
        let mut stack = ItemStack::of(item);
        let gate: Compound = [("astraporta".into(), Tag::String(address.into()))].into();
        // Refused only for a patch that contradicts the stack; this one cannot.
        let _ = stack.set_components([("minecraft:custom_data".into(), Tag::Compound(gate))].into());
        pop(self.host, dimension, core, stack);
    }

    fn build(&mut self, dimension: &str, blocks: &[(Pos, Built)]) -> bool {
        let Some(level) = self.host.level(dimension) else { return false };
        if blocks.iter().any(|(p, _)| level.block_state(&*self.host, [p.x, p.y, p.z]).is_none()) {
            return false;
        }
        for &(pos, built) in blocks {
            let name = match built {
                Built::Core => "astraporta:portal_core",
                Built::Node => "astraporta:portal_node",
                Built::Interface => "astraporta:portal_interface",
                Built::Frame => "astraporta:portal_frame",
                Built::Air => "minecraft:air",
                Built::Bricks => "minecraft:stone_bricks",
            };
            let key = self.host.block_key(name);
            let state = key.and_then(|key| self.host.block_states().states_of(key)).and_then(|all| all.iter().next());
            let Some(state) = state else {
                warn(self.host, &format!("No block {name} to build a destination with"));
                return false;
            };
            if let Err(error) = level.set_block(self.host, [pos.x, pos.y, pos.z], state, BlockUpdateFlags::CLIENTS) {
                warn(self.host, &format!("A destination was not built at {pos:?}: {error:?}"));
                return false;
            }
        }
        true
    }

    fn activate(&mut self, dimension: &str, pos: Pos, light: Option<u8>) -> bool {
        let Some(level) = self.host.level(dimension) else { return false };
        let at = [pos.x, pos.y, pos.z];
        let Some(state) = level.block_state(&*self.host, at) else { return false };
        // Anything that has no such look, air where a frame was, needs nothing.
        let states = self.host.block_states();
        let Ok(wanted) = state.with(&states, "active", if light.is_some() { "true" } else { "false" }) else {
            return true;
        };
        // The level is only read while the block is lit; a dark one keeps what it had.
        let wanted = light.and_then(|light| wanted.with(&states, "light", &light.to_string()).ok()).unwrap_or(wanted);
        if wanted == state {
            return true;
        }
        match level.set_block(self.host, at, wanted, BlockUpdateFlags::CLIENTS) {
            Ok(_) => true,
            Err(error) => {
                warn(self.host, &format!("The look of {pos:?} was not changed: {error:?}"));
                false
            }
        }
    }

    fn refresh(&mut self, dimension: &str, pos: Pos, connected: bool) {
        if let Some(wires) = &self.wires {
            let mut wires = wires.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
            let at = (dimension.to_string(), pos);
            if connected { wires.lit.insert(at) } else { wires.lit.remove(&at) };
        }
        let Some(level) = self.host.level(dimension) else { return };
        let at = [pos.x, pos.y, pos.z];
        if let Some(block) = level.block_state(&*self.host, at)
            && let Err(error) = level.update_neighbors(self.host, at, block, NeighbourUpdate::OutputSignal)
        {
            warn(self.host, &format!("The comparators at {pos:?} were not told: {error:?}"));
        }
    }

    fn coat(&mut self, dimension: &str, gate: &str, tint: usize, glow: bool, blocks: &[Pos]) -> bool {
        let glass = if tint == 0 { "white" } else { colors::COLORS[tint].0 };
        // Full brightness is what makes a block look lit; a tint alone is lit as the sky is.
        let block = if glow { 15 } else { 0 };
        blocks.iter().all(|at| {
            let summon = format!(
                "execute in {dimension} run summon minecraft:block_display {}.0 {}.0 {}.0 {{Tags:[\"{SURFACE}\",\"{SURFACE}_{gate}\"],\
                 block_state:{{Name:\"minecraft:{glass}_stained_glass\"}},brightness:{{sky:15,block:{block}}},\
                 transformation:{{translation:[-0.002f,-0.002f,-0.002f],scale:[1.004f,1.004f,1.004f],\
                 left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}}}",
                at.x, at.y, at.z
            );
            self.host.commands().run_command(&summon)
        })
    }

    fn surface(&mut self, dimension: &str, gate: &str, color: usize, emissive: bool, plane: Plane,
        rectangles: &[(Pos, i32, i32)]) -> bool {
        // Without the override a display is lit as the place it stands in.
        let glowing = if emissive { "brightness:{sky:15,block:15}," } else { "" };
        let color = colors::COLORS[color].0;
        let tag = format!("{SURFACE}_{gate}");
        if rectangles.is_empty() {
            let kill = format!("execute in {dimension} run kill @e[type=minecraft:block_display,tag={tag}]");
            return self.host.commands().run_command(&kill);
        }
        rectangles.iter().all(|&(at, width, height)| {
            let (axis, scale) = match plane {
                Plane::Xy => ("x", format!("{width}f,{height}f,1f")),
                Plane::Yz => ("z", format!("1f,{height}f,{width}f")),
                Plane::Xz => ("y", format!("{width}f,1f,{height}f")),
            };
            let summon = format!(
                "execute in {dimension} run summon minecraft:block_display {}.0 {}.0 {}.0 {{Tags:[\"{SURFACE}\",\"{tag}\"],\
                 block_state:{{Name:\"astraporta:portal_surface\",Properties:{{axis:\"{axis}\",color:\"{color}\"}}}},\
                 {glowing}transformation:{{translation:[0f,0f,0f],scale:[{scale}],\
                 left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}}}",
                at.x, at.y, at.z
            );
            self.host.commands().run_command(&summon)
        })
    }

    fn wear(&mut self, dimension: &str, pos: Pos, block: Option<&str>) -> bool {
        let tag = format!("astraporta_camo_{}_{}_{}", pos.x, pos.y, pos.z);
        // `@e` looks through every dimension unless it is told a place.
        let kill = format!(
            "execute in {dimension} positioned {}.0 {}.0 {}.0 run kill @e[type=minecraft:block_display,tag={tag},distance=..0.5]",
            pos.x, pos.y, pos.z
        );
        // Nothing to kill counts as a failed command, so only the summoning is asked about.
        self.host.commands().run_command(&kill);
        let Some(block) = block else { return true };
        // Lit by the sky: inside its own block the display would be drawn black.
        let summon = format!(
            "execute in {dimension} run summon minecraft:block_display {}.0 {}.0 {}.0 {{Tags:[\"{SURFACE}\",\"{tag}\"],\
             block_state:{{Name:\"{block}\"}},brightness:{{sky:15,block:0}},\
             transformation:{{translation:[-0.001f,-0.001f,-0.001f],scale:[1.002f,1.002f,1.002f],\
             left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}}}",
            pos.x, pos.y, pos.z
        );
        self.host.commands().run_command(&summon)
    }

    fn dangers(&self, dimension: &str, core: Pos) -> Vec<&'static str> {
        /// As on the Java loaders: this far to the sides and up, and this far down for ground.
        const AROUND: i32 = 6;
        const DEPTH: i32 = 8;
        let Some(level) = self.host.level(dimension) else { return vec!["unknown"] };
        if level.block_state(&*self.host, [core.x, core.y, core.z]).is_none() {
            return vec!["unknown"];
        }
        let states = self.host.block_states();
        let liquid = |names: [&str; 2]| names.map(|name| self.host.fluid_key(name));
        let waters = liquid(["minecraft:water", "minecraft:flowing_water"]);
        let lavas = liquid(["minecraft:lava", "minecraft:flowing_lava"]);
        let (mut lava, mut water, mut fire, mut ground) = (false, false, false, false);
        for x in core.x - AROUND..=core.x + AROUND {
            for y in core.y - DEPTH..=core.y + AROUND {
                for z in core.z - AROUND..=core.z + AROUND {
                    let Some(state) = level.block_state(&*self.host, [x, y, z]) else { continue };
                    // Asked of the fluid, so that a waterlogged block counts.
                    let fluid = level.fluid_state(&*self.host, [x, y, z]).map(|f| Some(f.fluid));
                    lava |= fluid.is_some_and(|f| lavas.contains(&f));
                    water |= fluid.is_some_and(|f| waters.contains(&f));
                    match BlockMetadata::name(&states, state.block()) {
                        Ok("minecraft:fire" | "minecraft:soul_fire") => fire = true,
                        _ => ground |= y <= core.y && states.is_solid_render(state) == Some(true),
                    }
                }
            }
        }
        let reach = f64::from(2 * AROUND);
        let at = [core.x, core.y, core.z].map(f64::from);
        let hostiles = level
            .entities_in(&*self.host, at.map(|c| c - reach), at.map(|c| c + reach))
            .unwrap_or_default()
            .into_iter()
            .any(|e| e.classification(&*self.host) == Some(MobCategory::Monster));
        let void = level.height(&*self.host).is_some_and(|(min, _)| core.y - DEPTH < min);
        [(lava, "lava"), (water, "water"), (fire, "fire"), (!ground, "fall"), (void, "void"), (hostiles, "hostiles")]
            .into_iter()
            .filter_map(|(seen, name)| seen.then_some(name))
            .collect()
    }

    fn play(&mut self, dimension: &str, at: Vec3, sound: &str, volume: f32, pitch: f32) {
        let [x, y, z] = at;
        let command = format!("execute in {dimension} run playsound {sound} block @a {x:.2} {y:.2} {z:.2} {volume} {pitch}");
        // Nobody near to hear it counts as a failed command.
        self.host.commands().run_command(&command);
    }

    fn particles(&mut self, dimension: &str, name: &str, at: Vec3, spread: Vec3, speed: f64, count: u32) {
        let ([x, y, z], [dx, dy, dz]) = (at, spread);
        let command = format!(
            "execute in {dimension} run particle {name} {x:.2} {y:.2} {z:.2} {dx:.3} {dy:.3} {dz:.3} {speed} {count}"
        );
        self.host.commands().run_command(&command);
    }

    fn repel(&mut self, id: u128, dimension: &str, feet: Vec3, velocity: Vec3) {
        if let Some(player) = self.player(id) {
            if player.entity().teleport_to_level(self.host, dimension, feet, None) {
                player.set_velocity(self.host, velocity);
            }
            return;
        }
        let Some(&entity) = self.seen.get(&id) else { return };
        entity.teleport_to_level(self.host, dimension, feet, None);
        entity.set_velocity(self.host, velocity);
    }

    fn tell(&mut self, id: u128, line: words::Msg) {
        if let Some(player) = self.player(id) {
            devices::say(self.host, player, line);
        }
    }

    fn hold(&mut self, dimension: &str, chunk: [i32; 2], connection: u128, held: bool) {
        let Some(level) = self.host.level(dimension) else { return };
        // A ticket goes on a chunk in memory, so one that is not there is read first; dialing does that once.
        if held && self.host.chunk(level, chunk).is_none() && !level.load_chunk(self.host, chunk) {
            warn(self.host, &format!("Chunk {chunk:?} of {dimension} was not loaded"));
        }
        if let (Some(chunk), Some(tickets)) = (self.host.chunk(level, chunk), self.tickets) {
            // Runtime only: a restart closes every connection and leaves nothing loaded.
            chunk.set_transient_forced(self.host, tickets, connection, held, false);
        }
    }

    fn teleport(&mut self, id: u128, _: &str, dimension: &str, feet: Vec3, velocity: Vec3) -> bool {
        if let Some(player) = self.player(id) {
            return player.entity().teleport_to_level(self.host, dimension, feet, None);
        }
        let Some(&entity) = self.seen.get(&id) else { return false };
        let before = entity.velocity(&*self.host);
        // The move keeps the motion as it is, so it is turned first.
        entity.set_velocity(self.host, velocity);
        let moved = entity.teleport_to_level(self.host, dimension, feet, None);
        if let (false, Some(before)) = (moved, before) {
            entity.set_velocity(self.host, before);
        }
        moved
    }
}

/// What the game asks of Interfaces, also from inside the level tick, which holds the state: so it has a lock of
/// its own, and no call into the game is made while holding it.
#[derive(Default)]
struct Wires {
    /// Redstone at Interfaces, until the tick of their level.
    signals: Vec<(String, Pos, bool)>,
    /// The Interfaces of gates in a connection.
    lit: HashSet<(String, Pos)>,
}

/// The Interface's redstone: a signal in closes the connection, a comparator reads whether there is one.
struct InterfacePart {
    wires: Arc<Mutex<Wires>>,
    /// Only for a player's click: the level tick holds it while the comparators ask.
    state: Arc<Mutex<State>>,
}

#[mod_api::horizon_part]
impl BlockPart for InterfacePart {
    fn use_without_item(&self, host: &mut dyn ServerHost, event: &mut UseWithoutItemEvent<'_>) -> Option<InteractionResult> {
        let click = event.click;
        devices::strip(&self.state, host, click.player, click.pos).then_some(InteractionResult::Success)
    }

    fn neighbor_changed(&self, level: &mut dyn LevelTicksHost, event: &mut NeighborChangedEvent) {
        let pos = Pos::new(event.pos.x, event.pos.y, event.pos.z);
        let powered = level.has_neighbor_signal([pos.x, pos.y, pos.z]);
        // A connection is closed by the tick of its level: here there is nothing to close it with.
        let mut wires = self.wires.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        wires.signals.push((event.dimension.key().to_string(), pos, powered));
    }

    fn has_analog_output(&self, _: &dyn LevelHost, event: &mut HasAnalogOutputEvent) {
        event.output = true;
    }

    fn analog_output(&self, _: &dyn LevelHost, event: &mut AnalogOutputEvent) {
        let pos = Pos::new(event.pos.x, event.pos.y, event.pos.z);
        let wires = self.wires.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        event.output = if wires.lit.contains(&(event.dimension.key().to_string(), pos)) { 15 } else { 0 };
    }
}

/// The colour of a surface, which the water texture leaves to the client.
struct Dyed;

impl BlockTintSource for Dyed {
    fn color(&self, state: &BlockState, metadata: &dyn BlockMetadata) -> u32 {
        colors::COLORS[colors::index(state.property(metadata, "color").ok().flatten().unwrap_or("water"))].1
    }
}

/// Frames and Nodes do nothing on their own but give a borrowed look back.
struct FramePart {
    state: Arc<Mutex<State>>,
}

#[mod_api::horizon_part]
impl BlockPart for FramePart {
    fn use_without_item(&self, host: &mut dyn ServerHost, event: &mut UseWithoutItemEvent<'_>) -> Option<InteractionResult> {
        let click = event.click;
        devices::strip(&self.state, host, click.player, click.pos).then_some(InteractionResult::Success)
    }
}

/// The fields of a reserved destination's file.
fn fields() -> Vec<DatapackField> {
    use DatapackFieldKind::{Identifier, Int, List, Text};
    let word = || Text { max_len: 128 };
    let lines = |element| List { element: Box::new(element), max_len: reserved::SIDE as u32 };
    let optional = |name, kind, default| DatapackField::with_default(name, kind, default);
    let none = || DatapackValue::Text(String::new());
    vec![
        DatapackField::required("dimension", Identifier),
        DatapackField::required("origin", lines(Int { min: -30_000_000, max: 30_000_000 })),
        DatapackField::required("rows", lines(word())),
        optional("plane", word(), DatapackValue::Text("xy".into())),
        optional("address", word(), none()),
        optional("room", Int { min: 0, max: reserved::ROOM as i64 }, DatapackValue::Int(0)),
        optional("upgrades", lines(word()), DatapackValue::List(Vec::new())),
        optional("energy", Int { min: 0, max: i64::MAX }, DatapackValue::Int(0)),
        optional("fragments", Int { min: 1, max: 7 }, DatapackValue::Int(1)),
        optional("puzzle", word(), none()),
        optional("description", word(), none()),
        optional("hint", word(), none()),
        optional("history", word(), none()),
        optional("warning", word(), none()),
    ]
}

/// A decoded entry as the JSON it was.
fn record(entry: &[(String, DatapackValue)]) -> Value {
    fn value(of: &DatapackValue) -> Value {
        match of {
            DatapackValue::Int(number) => Value::from(*number),
            DatapackValue::Float(number) => Value::from(*number),
            DatapackValue::Text(text) => Value::from(text.as_str()),
            DatapackValue::List(items) => Value::Array(items.iter().map(value).collect()),
            _ => Value::Null,
        }
    }
    Value::Object(entry.iter().map(|(name, v)| (name.clone(), value(v))).collect())
}

/// The console outside a gate.
struct ConsolePart {
    state: Arc<Mutex<State>>,
}

#[mod_api::horizon_part]
impl BlockPart for ConsolePart {
    fn use_without_item(&self, host: &mut dyn ServerHost, event: &mut UseWithoutItemEvent<'_>) -> Option<InteractionResult> {
        let click = event.click;
        let player = host.players().server_players().into_iter().find(|p| p.uuid() == click.player)?;
        devices::open_console(&self.state, host, player, click.pos);
        Some(InteractionResult::Success)
    }
}

/// What happens to a Core block that is set down.
struct CorePart {
    state: Arc<Mutex<State>>,
}

#[mod_api::horizon_part]
impl BlockPart for CorePart {
    fn use_without_item(&self, host: &mut dyn ServerHost, event: &mut UseWithoutItemEvent<'_>) -> Option<InteractionResult> {
        let click = event.click;
        if devices::strip(&self.state, host, click.player, click.pos) {
            return Some(InteractionResult::Success);
        }
        let player = host.players().server_players().into_iter().find(|p| p.uuid() == click.player)?;
        let core = Pos::new(click.pos[0], click.pos[1], click.pos[2]);
        devices::open_modules(&self.state, host, player, core);
        Some(InteractionResult::Success)
    }

    fn set_placed_by(&self, host: &mut dyn ServerHost, event: &mut SetPlacedByEvent<'_>) {
        let dimension = event.level.dimension_id().to_string();
        let core = Pos::new(event.pos[0], event.pos[1], event.pos[2]);
        let address = event.stack.and_then(|stack| {
            let Tag::Compound(data) = stack.components()?.as_nbt().get(&"minecraft:custom_data".into())? else {
                return None;
            };
            match data.get(&"astraporta".into())? {
                Tag::String(address) => Some(address.to_string_lossy().to_string()),
                _ => None,
            }
        });
        let players = host.players().server_players();
        let placer = event.placer.and_then(|entity| players.iter().find(|p| p.entity() == entity)).map(|p| p.uuid());
        let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        let State { gates, ticks, random, .. } = &mut *state;
        let random = |most| next_random(random, *ticks, most);
        gates.place(&mut Game::new(host, None), &dimension, core, address.as_deref(), placer, random);
    }
}

impl AstraPorta {
    /// Drops a removed upgrade above its Core; back into the gate rather than gone.
    fn hand_out(&self, host: &mut dyn ServerHost, dimension: &str, core: Pos, who: gates::Actor, upgrade: Upgrade) -> bool {
        let left = item_key(host, upgrade)
            .is_some_and(|item| pop(host, dimension, Pos::new(core.x, core.y + 1, core.z), ItemStack::of(item)));
        if !left {
            let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
            if let Ok(gate) = state.gates.permitted(dimension, core, who, Permission::Configure) {
                gate.insert(upgrade);
            }
        }
        left
    }

    fn take_out(&self, host: &mut dyn ServerHost, dimension: &str, core: Pos, who: gates::Actor, upgrade: Upgrade) -> Msg {
        let removed = {
            let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
            let State { gates, changed, .. } = &mut *state;
            changed.insert(dimension.to_string());
            gates.permitted(dimension, core, who, Permission::Configure).map(|gate| gate.remove(upgrade))
        };
        match removed {
            Ok(true) if self.hand_out(host, dimension, core, who, upgrade) => words::REMOVED.with([words::upgrade(upgrade.id())]),
            Ok(_) => words::NOT_REMOVED.msg(),
            Err(refusal) => refusal.words(),
        }
    }

    /// An access card used on a Core leaves its key there, for the gate to offer.
    fn use_card(&self, host: &mut dyn ServerHost, who: u128, at: [i32; 3], stack: &ItemStack) -> Flow {
        let Some(player) = host.players().server_players().into_iter().find(|p| p.uuid() == who) else {
            return Flow::Continue;
        };
        let Some(dimension) = player.entity().level(&*host).map(|level| level.dimension_id().to_string()) else {
            return Flow::Continue;
        };
        let core = Pos::new(at[0], at[1], at[2]);
        let (Some(address), Some(secret)) = (text(stack, "astraporta_address"), text(stack, "astraporta_secret"))
        else {
            return Flow::Continue;
        };
        if Game::new(host, None).cell(&dimension, core) != Cell::Core {
            return Flow::Continue;
        }
        let taken = {
            let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
            state.gates.take_card(&dimension, core, Some(who), &address, &secret)
        };
        let line = match taken {
            Ok(()) => Text::translate("astraporta.card.imported", Vec::new()),
            Err(refusal) => refusal.words().text(),
        };
        if let Err(error) = player.action_bar(host, line) {
            warn(host, &format!("An answer was not sent: {error:?}"));
        }
        Flow::Cancel
    }

    /// The config phase allows no messages, so what could not be used is told when a level loads.
    fn configure(&self, file: &ConfigFile) {
        if file.mod_id != "astraporta" {
            return;
        }
        let (settings, refused) = Settings::parse(&file.text);
        let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        state.gates.configure(settings);
        state.refused = refused;
    }
}

impl AstraPorta {
    /// Takes in the destinations the data packs hold now. Where they cannot be asked, what is known stays.
    fn learn(&self, host: &mut dyn ServerHost, dimension: &str) {
        let registry = format!("astraporta:{}", reserved::REGISTRY);
        let Some(level) = host.level(dimension) else { return };
        let Some(entries) = level.datapack_entries(&*host, &registry) else { return };
        let mut found = Vec::new();
        for entry in entries {
            let read = level
                .datapack_handle(&*host, &registry, &entry)
                .and_then(|handle| level.datapack_read(&*host, &handle));
            let definition = match read {
                Ok(read) => reserved::Definition::read(&entry, &record(&read)),
                Err(error) => {
                    warn(host, &format!("The destination {entry} was not read: {error:?}"));
                    None
                }
            };
            match definition {
                Some(definition) => {
                    let limits = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner).gates.limits();
                    let shape = definition.shape(limits);
                    if shape != Status::Ok {
                        warn(host, &format!("The destination {entry} is not a gate that can connect: {shape:?}"));
                    }
                    found.push(definition);
                }
                None => warn(host, &format!("The destination {entry} cannot be built and is left out")),
            }
        }
        self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner).gates.catalogue = found;

        let registry = "astraporta:dimensions";
        let Some(level) = host.level(dimension) else { return };
        let Some(entries) = level.datapack_entries(&*host, registry) else { return };
        let mut places = gates::Places::new();
        for entry in entries {
            let read = level.datapack_handle(&*host, registry, &entry).and_then(|handle| level.datapack_read(&*host, &handle));
            let Ok(read) = read else {
                warn(host, &format!("The place of dimension {entry} was not read"));
                continue;
            };
            let value = record(&read);
            let number = |key: &str| value.get(key).and_then(Value::as_f64).unwrap_or_default();
            let text = |key: &str| value.get(key).and_then(Value::as_str).unwrap_or_default().to_string();
            places.insert(text("dimension"), (text("galaxy"), [number("x"), number("y"), number("z")]));
        }
        self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner).gates.places = places;
    }

    fn write(&self, host: &mut dyn ServerHost, player: PlayerRef, hand: Hand, stack: &ItemStack, fragment: bool) {
        if let Some(level) = player.entity().level(&*host) {
            let dimension = level.dimension_id().to_string();
            self.learn(host, &dimension);
        }
        let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        let State { gates, ticks, random, .. } = &mut *state;
        *random = random.wrapping_add(player.uuid() as u64);
        let mut roll = |most| next_random(random, *ticks, most);
        let Some(definition) = writings::choose(&gates.catalogue, fragment, &mut roll).cloned() else { return };
        let Some(address) = gates.reserve(&definition.id, &mut roll) else { return };
        let part = fragment.then(|| writings::part(&definition, &address, &mut roll));
        drop(state);

        let key = |key: &str| Text::translate(key, Vec::new());
        let mut lines: Vec<Text> = [&definition.description, &definition.history]
            .into_iter()
            .filter(|k| !k.is_empty())
            .map(|k| key(k))
            .collect();
        let mut data: Vec<(&str, Tag)> = vec![("astraporta_definition", Tag::String(definition.id.as_str().into()))];
        match part {
            Some((part, count)) => {
                let shown = [(part.index + 1).to_string(), count.to_string(), part.text.clone()];
                lines.push(Text::translate("astraporta.writing.fragment", shown.map(Text::literal).to_vec()));
                data.push(("astraporta_index", Tag::Int(part.index as i32)));
                data.push(("astraporta_count", Tag::Int(count as i32)));
                data.push(("astraporta_text", Tag::String(part.text.as_str().into())));
            }
            None => {
                let shown = crate::rules::address::conceal(&address, &definition.puzzle);
                lines.push(Text::translate("astraporta.item.address", vec![Text::literal(shown)]));
            }
        }
        lines.extend([&definition.hint, &definition.warning].into_iter().filter(|k| !k.is_empty()).map(|k| key(k)));

        let data: Compound = data.into_iter().map(|(name, value)| (name.into(), value)).collect();
        // Each one of a pile says something of its own: one is written, the rest stay as they were.
        let mut written = stack.clone();
        if written.set_count(1).is_err() {
            return;
        }
        let mut patch = written.components().map(|c| c.as_nbt().clone()).unwrap_or_default();
        patch.insert("minecraft:custom_data".into(), Tag::Compound(data));
        if written.set_components(patch).is_err() || written.set_display(&*host, None, &lines).is_err() {
            warn(host, "A writing could not be written");
            return;
        }
        let held = match hand {
            Hand::Off => Some(40),
            _ => player.selected_slot(&*host).map(|slot| slot as u32),
        };
        let Some(held) = held else { return };
        // With more than one in hand, the written one goes to a free slot first, so that a refusal loses nothing.
        let mut free = None;
        if stack.count() > 1 {
            let used: HashSet<u32> =
                player.inventory_slots(&*host).unwrap_or_default().into_iter().map(|(slot, _)| slot).collect();
            free = (0..36).find(|slot| !used.contains(slot));
            // With no room to set one aside, the pile says the same.
            if free.is_none() && written.set_count(stack.count()).is_err() {
                return;
            }
        }
        if let Err(refusal) = player.set_inventory_slot(host, free.unwrap_or(held), Some(written)) {
            warn(host, &format!("A writing was not given: {refusal:?}"));
            return;
        }
        if free.is_some()
            && let Err(refusal) = player.set_inventory_slot(host, held, stack.clone().shrink(1))
        {
            warn(host, &format!("The pile of writings was not made smaller: {refusal:?}"));
        }
    }
}

/// Puts the card of a new key into a free slot; false with no room or no card item.
fn give_card(host: &mut dyn ServerHost, player: PlayerRef, address: &str, secret: &str) -> bool {
    let Some(item) = named(host, "access_card") else { return false };
    let used: HashSet<u32> =
        player.inventory_slots(&*host).unwrap_or_default().into_iter().map(|(slot, _)| slot).collect();
    let Some(free) = (0..36).find(|slot| !used.contains(slot)) else { return false };
    let data: Compound = [
        ("astraporta_address".into(), Tag::String(address.into())),
        ("astraporta_secret".into(), Tag::String(secret.into())),
    ]
    .into();
    let mut card = ItemStack::of(item);
    let patch: Compound = [("minecraft:custom_data".into(), Tag::Compound(data))].into();
    let lore = [Text::translate("astraporta.item.address", vec![Text::literal(address)])];
    if card.set_components(patch).is_err() || card.set_display(&*host, None, &lore).is_err() {
        return false;
    }
    player.set_inventory_slot(host, free, Some(card)).is_ok()
}

/// Tells the address when the player carries all its parts.
fn combine(host: &mut dyn ServerHost, player: PlayerRef, item: ItemKey, definition: &str) {
    let mut count = 0;
    let parts: Vec<Part> = player
        .inventory_slots(&*host)
        .unwrap_or_default()
        .iter()
        .filter(|(_, s)| s.item() == item && text(s, "astraporta_definition").as_deref() == Some(definition))
        .filter_map(|(_, s)| {
            count = number(s, "astraporta_count")?;
            Some(Part { index: number(s, "astraporta_index")?, text: text(s, "astraporta_text")? })
        })
        .collect();
    // As on the Java loaders: the address stays in the chat, what is missing only passes by.
    let sent = match writings::join(&parts, count) {
        Some(address) => player.tell(host, Text::translate("astraporta.writing.complete", vec![Text::literal(address)])),
        None => player.action_bar(host, Text::translate("astraporta.writing.missing", Vec::new())),
    };
    if let Err(error) = sent {
        warn(host, &format!("An answer was not sent: {error:?}"));
    }
}

fn custom<'a>(stack: &'a ItemStack, key: &str) -> Option<&'a Tag> {
    match stack.components()?.as_nbt().get(&"minecraft:custom_data".into())? {
        Tag::Compound(data) => data.get(&key.into()),
        _ => None,
    }
}

fn text(stack: &ItemStack, key: &str) -> Option<String> {
    match custom(stack, key)? {
        Tag::String(value) => Some(value.to_string_lossy().to_string()),
        _ => None,
    }
}

fn number(stack: &ItemStack, key: &str) -> Option<usize> {
    match custom(stack, key)? {
        Tag::Int(value) => usize::try_from(*value).ok(),
        _ => None,
    }
}

fn named(host: &dyn ServerHost, name: &str) -> Option<ItemKey> {
    host.item_key(&Identifier::parse(&format!("astraporta:{name}")).ok()?)
}

#[mod_api::horizon_mod]
impl Hooks for AstraPorta {
    fn standalone_models(&self, _: &RegistrationContext, event: &mut StandaloneModelsEvent<'_>) {
        event.models.extend(["x", "y", "z"].map(|axis| format!("astraporta:block/portal_surface_{axis}")));
    }

    /// Draws the surfaces the server left to us.
    fn submit_custom_geometry(&self, host: &dyn ClientHost, event: &mut SubmitCustomGeometryEvent<'_>) {
        let mut received = self.sheets.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        let now = event.view.game_time;
        // The server repeats itself once a second; what it stopped saying, or said in another world, fades.
        let since = *received.seen.get_or_insert(now);
        if now - since > 60 || now < since {
            received.sheets.clear();
        }
        let time = now as f64 + f64::from(event.view.partial_tick);
        for sheet in &received.sheets {
            // The model faces along the axis it is named for.
            let axis = match sheet.plane {
                Plane::Xy => "x",
                Plane::Yz => "z",
                Plane::Xz => "y",
            };
            let Ok(id) = Identifier::parse(&format!("astraporta:block/portal_surface_{axis}")) else { continue };
            let Ok(model) = host.render_assets().model(&id) else { continue };
            let color = colors::COLORS[sheet.color].1 & 0x00FF_FFFF;
            // The light of the sheet's corner stands for the whole of it.
            let lit = |layer| {
                let at = [sheet.at.x, sheet.at.y, sheet.at.z];
                host.client_session().client_level().and_then(|level| level.brightness(host, layer, at)).unwrap_or(15).clamp(0, 15) as u8
            };
            let light = if sheet.emissive {
                Some(LightCoords::FULL_BRIGHT)
            } else {
                LightCoords::new(lit(LightLayer::Block), lit(LightLayer::Sky))
            };
            let (Some(light), Some(overlay)) = (light, Overlay::new(0, false)) else { continue };
            let identity = [1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0];
            let instances: Vec<ModelInstance> = sheet
                .cells(time)
                .map(|cell| {
                    let mut instance = ModelInstance::new(cell.origin, identity, 0xFFFF_FFFF, light, overlay);
                    instance.color = u32::from(cell.alpha) << 24 | color;
                    instance
                })
                .collect();
            // A view that is already full draws the rest of the world without us.
            let _ = event.draw.draw_model_instances(model, &instances);
        }
    }

    fn blocks(&self, _: &RegistrationContext, event: &mut BlocksEvent<'_>) {
        for (id, _) in BLOCKS {
            let mut block = Block::new(id, "minecraft:stone");
            block.state_properties.insert("active".into(), BlockStateProperty::Boolean);
            block.default_state.insert("active".into(), "false".into());
            let levels = gates::LIGHTS.map(|light| light.to_string());
            block.state_properties.insert("light".into(), BlockStateProperty::Enum { values: levels.to_vec() });
            block.default_state.insert("light".into(), "10".into());
            block.state_light = Some(StateLight {
                properties: vec!["active".into(), "light".into()],
                values: gates::LIGHTS.map(|light| (format!("true,{light}"), light)).into_iter().collect(),
                default: Some(0),
            });
            event.blocks.push(block);
        }
        event.blocks.push(Block::new("astraporta:dialing_console", "minecraft:stone"));
        // Never placed: the display entities of an open gate show it.
        let mut surface = Block::new("astraporta:portal_surface", "minecraft:glass");
        surface.item = false;
        let values = |names: &[&str]| BlockStateProperty::Enum { values: names.iter().map(|n| n.to_string()).collect() };
        surface.state_properties.insert("axis".into(), values(&["x", "y", "z"]));
        surface.state_properties.insert("color".into(), values(&colors::COLORS.map(|c| c.0)));
        surface.default_state.insert("axis".into(), "x".into());
        surface.default_state.insert("color".into(), "water".into());
        event.blocks.push(surface);
    }

    fn register_block_tint_sources(&self, _: &RegistrationContext, event: &mut RegisterBlockTintSourcesEvent<'_>) {
        event.sources.register(vec![TintLayer::Source(Arc::new(Dyed))], vec!["astraporta:portal_surface".into()]);
    }

    fn loot_table_load(&self, _: &dyn DataLoadContext, event: &mut LootTableLoadEvent<'_>) {
        finds::add(event.id, event.table);
    }

    fn register_configs(&self, _: HostSide, event: &mut RegisterConfigsEvent<'_>) {
        event.configs.push(Config::new("astraporta", ConfigKind::Server, DEFAULT_TEXT));
    }

    fn config_loading(&self, _: HostSide, event: &mut ConfigLoadingEvent<'_>) {
        self.configure(event.config);
    }

    fn config_reloading(&self, _: HostSide, event: &mut ConfigReloadingEvent<'_>) {
        self.configure(event.config);
    }

    fn items(&self, _: &RegistrationContext, event: &mut ItemsEvent<'_>) {
        // What the chests of ruins hold besides upgrades.
        event.items.push(Item::new("astraporta:access_card", "minecraft:paper"));
        event.items.push(Item::new("astraporta:portal_tablet", "minecraft:paper"));
        for (writing, _) in WRITINGS {
            event.items.push(Item::new(format!("astraporta:{writing}"), "minecraft:paper"));
        }
        for upgrade in Upgrade::ALL {
            event.items.push(Item::new(format!("astraporta:{}", upgrade.id()), "minecraft:paper"));
        }
    }

    /// An upgrade used on a Core goes into its gate.
    fn use_item_on_block(&self, host: HostSide, event: &mut UseItemOnBlockEvent<'_>) -> Flow {
        let HostSide::Server(host) = host else { return Flow::Continue };
        if event.phase != UsePhase::Block {
            return Flow::Continue;
        }
        let click = event.click;
        let Some(stack) = click.stack else { return Flow::Continue };
        if click.hand == Hand::Main
            && let Some(flow) = self.camouflage(host, click.player, [click.pos[0], click.pos[1], click.pos[2]], stack)
        {
            *event.cancellation_result = InteractionResult::Success;
            return flow;
        }
        if named(host, "access_card") == Some(stack.item()) {
            return self.use_card(host, click.player, [click.pos[0], click.pos[1], click.pos[2]], stack);
        }
        let Some(upgrade) = Upgrade::ALL.into_iter().find(|u| item_key(host, *u) == Some(stack.item())) else {
            return Flow::Continue;
        };
        let Some(player) = host.players().server_players().into_iter().find(|p| p.uuid() == click.player) else {
            return Flow::Continue;
        };
        let Some(dimension) = player.entity().level(&*host).map(|level| level.dimension_id().to_string()) else {
            return Flow::Continue;
        };
        let core = Pos::new(click.pos[0], click.pos[1], click.pos[2]);
        let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        let State { gates, ticks, random, changed, .. } = &mut *state;
        let game = Game::new(host, None);
        if game.cell(&dimension, core) != Cell::Core {
            return Flow::Continue;
        }
        let who = Some(click.player);
        let done = gates
            .register(&game, &dimension, core, |most| next_random(random, *ticks, most))
            .and_then(|_| gates.permitted(&dimension, core, who, Permission::Configure))
            .map(|gate| gate.insert(upgrade));
        changed.insert(dimension);
        drop(state);
        let line = match done {
            Ok(true) => {
                if player.has_infinite_materials(&*host) != Some(true) {
                    let slot = match click.hand {
                        Hand::Off => Some(40),
                        _ => player.selected_slot(&*host).map(|slot| slot as u32),
                    };
                    if let Some(slot) = slot {
                        let left = stack.clone().shrink(1);
                        if let Err(refusal) = player.set_inventory_slot(host, slot, left) {
                            warn(host, &format!("The upgrade was not taken from the player: {refusal:?}"));
                        }
                    }
                }
                words::INSERTED.with([words::upgrade(upgrade.id())])
            }
            Ok(false) => words::NO_SLOT.msg(),
            Err(refusal) => refusal.words(),
        };
        if let Err(error) = player.action_bar(host, line.text()) {
            warn(host, &format!("An answer was not sent: {error:?}"));
        }
        *event.cancellation_result = InteractionResult::Success;
        Flow::Cancel
    }

    /// Reading a writing: the first time writes a destination into it, later a fragment looks for its other parts.
    fn right_click_item(&self, host: HostSide, event: &mut RightClickItemEvent<'_>) -> Flow {
        let HostSide::Server(host) = host else { return Flow::Continue };
        let click = event.click;
        let held = |name: &str| named(host, name) == Some(click.stack.item());
        let (is_tablet, is_card) = (held("portal_tablet"), held("access_card"));
        if is_tablet || is_card {
            let Some(player) = host.players().server_players().into_iter().find(|p| p.uuid() == click.player) else {
                return Flow::Continue;
            };
            if is_tablet {
                devices::open_tablet(&self.state, host, player, self.tickets.get().copied());
            } else if !devices::import(host, player, click.stack) {
                return Flow::Continue;
            }
            *event.cancellation_result = InteractionResult::Success;
            return Flow::Cancel;
        }
        let found = WRITINGS.iter().find(|(name, _)| named(host, name) == Some(click.stack.item()));
        let Some(&(_, fragment)) = found else { return Flow::Continue };
        let Some(player) = host.players().server_players().into_iter().find(|p| p.uuid() == click.player) else {
            return Flow::Continue;
        };
        match text(click.stack, "astraporta_definition") {
            None => self.write(host, player, click.hand, click.stack, fragment),
            Some(definition) if fragment => combine(host, player, click.stack.item(), &definition),
            Some(_) => {}
        }
        *event.cancellation_result = InteractionResult::Success;
        Flow::Cancel
    }

    fn menu_clicked(&self, host: &mut dyn ServerHost, event: &mut MenuClickedEvent) {
        self.module_click(host, event.uuid, event.window, event.slot, event.mode);
    }

    fn menu_closed(&self, _: &mut dyn ServerHost, event: &mut MenuClosedEvent) {
        let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        if state.windows.get(&event.uuid).is_some_and(|w| w.window == event.window) {
            state.windows.remove(&event.uuid);
        }
    }

    fn custom_click_action(&self, host: &mut dyn ServerHost, event: &mut CustomClickActionEvent<'_>) -> Flow {
        if event.id != screen::CLICK {
            return Flow::Continue;
        }
        if let Some(payload) = event.payload {
            self.press(host, event.player, payload);
        }
        Flow::Cancel
    }

    /// A surface is shown anew by its connection, and a connection never outlives the server.
    fn entity_join_level(&self, host: &mut dyn ServerHost, event: &mut EntityJoinLevelEvent<'_>) -> Flow {
        if event.loaded_from_disk
            && event.kind == "minecraft:block_display"
            && host.entity(event.entity).and_then(|e| e.tags(&*host)).is_some_and(|t| t.iter().any(|t| t == SURFACE))
        {
            event.cancelled = true;
            return Flow::Cancel;
        }
        Flow::Continue
    }

    fn register(&self, registrar: &mut dyn Registrar, _: &RegistrationContext) {
        let channel = PayloadId(surface::CHANNEL.into());
        let receiver = Arc::new(Receiver(self.sheets.clone()));
        registrar.payload_handlers().registrar("1").optional().play_to_client(channel, Some(receiver));
        let _ = self.tickets.set(registrar.register_ticket_controller("gates", false));
        // A refusal would be a mistake in the fields below; the two built-in destinations are there either way.
        let _ = registrar.declare_datapack_registry(reserved::REGISTRY, DatapackRegistrySync::ServerOnly, fields());
        let coordinate = |name| {
            DatapackField::with_default(name, DatapackFieldKind::Float { min: -1e12, max: 1e12 }, DatapackValue::Float(0.0))
        };
        let place = vec![
            DatapackField::required("dimension", DatapackFieldKind::Identifier),
            DatapackField::with_default("galaxy", DatapackFieldKind::Text { max_len: 64 }, DatapackValue::Text("home".into())),
            coordinate("x"),
            coordinate("y"),
            coordinate("z"),
        ];
        let _ = registrar.declare_datapack_registry("dimensions", DatapackRegistrySync::ServerOnly, place);
        registrar.block_entity_type("core").blocks(&["portal_core", "portal_interface"]).build();
        let core = registrar.block_key("astraporta:portal_core");
        let buffer = ModEnergyBuffer {
            // An inlet only: the gate takes it over every tick and holds far more than a block can.
            capacity: INLET,
            max_insert: INLET,
            max_extract: 0,
            insert_faces: [true; 6],
            extract_faces: [false; 6],
        };
        registrar.block_energy(&core, buffer.clone());
        let interface = registrar.block_key("astraporta:portal_interface");
        registrar.block_energy(&interface, buffer);
        registrar.block_part(interface, InterfacePart { wires: self.wires.clone(), state: self.state.clone() });
        let (state, tickets) = (self.state.clone(), self.tickets.get().copied());
        registrar.block_capability(&PORTAL_CONTROL, &interface, move |_, at, _, _| {
            let state = state.clone();
            let ask: Box<Control> = Box::new(move |host: &mut dyn ServerHost, request: &str| {
                let dimension = at.level.dimension_id().to_string();
                let mut state = state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
                let State { gates, ticks, changed, .. } = &mut *state;
                let place = Pos::new(at.pos[0], at.pos[1], at.pos[2]);
                let answer = gates.control(&mut Game::new(host, tickets), &dimension, place, request, *ticks);
                changed.insert(dimension);
                answer
            });
            Some(ask)
        });
        for name in ["astraporta:portal_frame", "astraporta:portal_node"] {
            let key = registrar.block_key(name);
            registrar.block_part(key, FramePart { state: self.state.clone() });
        }
        registrar.block_part(core, CorePart { state: self.state.clone() });
        registrar.block_entity_type("console").blocks(&["dialing_console"]).build();
        let console = registrar.block_key("astraporta:dialing_console");
        registrar.block_part(console, ConsolePart { state: self.state.clone() });
    }

    fn level_load(&self, host: &mut dyn ServerHost, event: &mut LevelLoadEvent<'_>) {
        let refused = std::mem::take(&mut self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner).refused);
        for line in refused {
            warn(host, &format!("A configuration line was not used: {line}"));
        }
        let dimension = event.dimension.to_string();
        self.learn(host, &dimension);
        if let Ok(text) = SAVED.get(host, Holder::Level) {
            let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
            let unread = state.gates.load(&dimension, &text);
            if unread > 0 {
                warn(host, &format!("{unread} saved gates of {dimension} could not be read; they are kept as they are"));
            }
        }
    }

    fn register_commands(&self, _: &mut dyn ServerHost, event: &mut RegisterCommandsEvent<'_>) {
        for command in COMMANDS {
            event.commands.push(Command::new(command));
        }
    }

    fn run_mod_command(&self, host: &mut dyn ServerHost, event: &mut RunModCommandEvent<'_>) -> Flow {
        let invocation = event.command;
        let [root, action] = [0, 1].map(|i| invocation.literals.get(i).map(String::as_str));
        if root != Some("astraporta") {
            return Flow::Continue;
        }
        // Entities and command blocks running commands arrive as the console too, so only the console itself, at its
        // own level, counts as the operator.
        let player = match event.source {
            CommandSource::Player { player, .. } => Some(*player),
            CommandSource::Console { permission: PermissionLevel::Owners } if invocation.entity.is_none() => None,
            // A command block is the machine of the automation module.
            CommandSource::CommandBlock { .. } if matches!(action, Some("dial" | "close" | "status")) => None,
            _ => return Flow::Continue,
        };
        // For whoever runs the server: the address of a reserved destination, without a writing.
        if action == Some("reserve") {
            let Some(CommandArgumentValue::String(id)) = invocation.argument("destination") else {
                return Flow::Continue;
            };
            if player.is_some() {
                return Flow::Continue;
            }
            if let Some(dimension) = invocation.dimension.id(&*host) {
                self.learn(host, &dimension);
            }
            let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
            let State { gates, ticks, random, .. } = &mut *state;
            let made = gates.reserve(id, |most| next_random(random, *ticks, most));
            drop(state);
            let line = made.map_or_else(|| words::NO_DESTINATION.msg(), |address| words::ADDRESS_IS.with([raw(address)]));
            if let Err(error) = host.commands().feedback(line.text()) {
                warn(host, &format!("An answer was not sent: {error:?}"));
            }
            return Flow::Cancel;
        }
        let Some(&CommandArgumentValue::BlockPos([x, y, z])) = invocation.argument("core") else {
            return Flow::Continue;
        };
        let machine = match event.source {
            CommandSource::CommandBlock { position, level, .. } => {
                let Some(name) = level.id(&*host) else { return Flow::Continue };
                Some((Pos::new(position[0], position[1], position[2]), name))
            }
            _ => None,
        };
        let dimension = match player {
            Some(player) => match player.entity().level(&*host) {
                Some(level) => level.dimension_id().to_string(),
                None => return Flow::Continue,
            },
            None => match invocation.dimension.id(&*host) {
                Some(name) => name,
                None => return Flow::Continue,
            },
        };
        let dimension = dimension.as_str();
        let word = |name: &str| match invocation.argument(name) {
            Some(CommandArgumentValue::String(value)) => value.as_str(),
            _ => "",
        };
        let on = word("on") == "on";
        let core = Pos::new(x, y, z);
        let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        let State { gates, ticks, random, changed, .. } = &mut *state;
        let who = player.map(|player| player.uuid());
        *random = random.wrapping_add(who.unwrap_or_default() as u64);
        let tickets = self.tickets.get().copied();
        let mut game = Game::new(host, tickets);
        let mut removed = None;
        let mut card = None;
        // It reaches only the gate whose Interface it touches, in its own dimension.
        let barred = machine.as_ref().is_some_and(|(at, level)| level != dimension || !gates.automated(&game, dimension, core, *at));
        let done: Result<Msg, Refusal> = match action.unwrap_or_default() {
            _ if barred => Err(Refusal::Denied),
            "address" => gates
                .register(&game, dimension, core, |most| next_random(random, *ticks, most))
                .map(|address| words::ADDRESS_IS.with([raw(address)])),
            "dial" => gates
                .dial(&mut game, dimension, core, word("address"), who, *ticks)
                .map(|()| words::DIALING_SECONDS.with([raw(word("address")), raw(gates.settings.dial_ticks() / 20)])),
            "close" => gates.close(&mut game, dimension, core, who).map(|()| words::CLOSED.msg()),
            "public" => gates.permitted(dimension, core, who, Permission::Configure).map(|gate| {
                gate.access.open = on;
                words::OPEN_SET.with([yes(on)])
            }),
            "allow" => match invocation.argument("who") {
                Some(CommandArgumentValue::Player(guest)) => {
                    let guest = guest.uuid();
                    gates.permitted(dimension, core, who, Permission::Configure).map(|gate| {
                        gate.access.grant(guest, if on { visitor() } else { Default::default() });
                        words::ALLOWED_SET.with([yes(on)])
                    })
                }
                _ => return Flow::Continue,
            },
            "key" if who.is_some() => gates.permitted(dimension, core, who, Permission::Keys).map(|gate| {
                match gate.keys.create(word("name"), secure_random) {
                    Some(secret) => {
                        card = Some((gate.address.clone(), secret.clone()));
                        words::KEY_IS.with([raw(word("name")), raw(secret)])
                    }
                    None => words::KEYS_FULL.msg(),
                }
            }),
            "revoke" => gates.permitted(dimension, core, who, Permission::Keys).map(|gate| {
                if gate.keys.revoke(word("name")) { words::REVOKED.msg() } else { words::NO_KEY.msg() }
            }),
            "unlock" => match who {
                Some(who) => gates.unlock(dimension, core, word("secret"), who, *ticks).map(|()| words::UNLOCKED.msg()),
                None => return Flow::Continue,
            },
            "shield" => gates.permitted(dimension, core, who, Permission::Shield).and_then(|gate| {
                if on && !gate.has_shield() {
                    return Err(Refusal::NoShieldModule);
                }
                gate.shield_on = on;
                Ok(words::SHIELD_SET.with([yes(on)]))
            }),
            "remove" => match Upgrade::by_id(word("upgrade")) {
                Some(upgrade) => gates.permitted(dimension, core, who, Permission::Configure).map(|gate| {
                    if !gate.remove(upgrade) {
                        return words::NOT_REMOVED.msg();
                    }
                    removed = Some(upgrade);
                    words::REMOVED.with([words::upgrade(upgrade.id())])
                }),
                None => return Flow::Continue,
            },
            "status" => gates.permitted(dimension, core, who, Permission::Operate).map(|gate| {
                let upgrades = if gate.upgrades.is_empty() {
                    words::NONE.msg()
                } else {
                    Msg::List(gate.upgrades.iter().map(|u| words::upgrade(u.id())).collect())
                };
                words::STATUS_LINE.with([
                    raw(&gate.address),
                    raw(gate.energy.amount()),
                    raw(gate.energy.capacity()),
                    raw(gate.shield.amount()),
                    upgrades,
                ])
            }),
            _ => return Flow::Continue,
        };
        let line = done.unwrap_or_else(|refusal| refusal.words());
        changed.insert(dimension.to_string());
        drop(state);
        if let (Some(player), Some((address, secret))) = (player, card)
            && !give_card(host, player, &address, &secret)
        {
            warn(host, "A new key was told, but no card was given: there is no room for one");
        }
        if let Some(upgrade) = removed {
            self.hand_out(host, dimension, core, who, upgrade);
        }
        // To the player's chat or the console, whichever asked.
        if let Err(error) = host.commands().feedback(line.text()) {
            warn(host, &format!("An answer was not sent: {error:?}"));
        }
        Flow::Cancel
    }

    fn server_tick(&self, _: &mut dyn ServerHost, event: &mut ServerTickEvent<'_>) {
        // The hook fires at the start and at the end of a tick; a frozen world does not count.
        if let ServerTickPhase::ServerTickStart { world_running: true } = event.phase {
            self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner).ticks += 1;
        }
    }

    /// Gates work in the tick of their own level: entities and saved data are reached only there.
    fn level_tick_post(&self, host: HostSide, event: &mut LevelTickPostEvent) {
        let HostSide::Server(host) = host else { return };
        let dimension = event.level.dimension_id().to_string();
        let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        let ticks = state.ticks;
        let mut game = Game::new(host, self.tickets.get().copied());
        game.wires = Some(&self.wires);
        let here: Vec<_> = {
            let mut wires = self.wires.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
            let (here, later) = wires.signals.drain(..).partition(|(d, ..)| *d == dimension);
            wires.signals = later;
            here
        };
        for (dimension, pos, powered) in here {
            state.gates.signal(&mut game, &dimension, pos, powered);
        }
        let State { gates, random, .. } = &mut *state;
        gates.reserve_all(&dimension, |most| next_random(random, ticks, most));
        state.gates.tick(&mut game, &dimension, ticks);
        let watched = ticks % 10 == 0 && !state.windows.is_empty();
        // Told at once of a change, and once a second for those who joined or arrived since.
        let sheets = state.gates.sheets(&dimension);
        let mut told = self.told.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        let bytes = surface::write(&sheets);
        let changed = told.get(&dimension).map_or(!bytes.is_empty(), |last| *last != bytes);
        if changed || (ticks % 20 == 0 && !bytes.is_empty()) {
            if bytes.is_empty() {
                told.remove(&dimension);
            } else {
                told.insert(dimension.clone(), bytes.clone());
            }
            let players: Vec<PlayerRef> = game
                .host
                .players()
                .server_players()
                .into_iter()
                .filter(|p| p.entity().level(&*game.host).is_some_and(|l| l.dimension_id() == dimension))
                .collect();
            let channel = PayloadId(surface::CHANNEL.into());
            // One that left in this very tick is refused, which changes nothing.
            game.host.send_payload_to_players(&players, &channel, PayloadBytes(bytes));
        }
        let asked = state.changed.remove(&dimension) | state.gates.take_urgent(&dimension);
        // Once a second is often enough for energy that only counts up.
        if asked || ticks % 20 == 0 && state.gates.take_changed(&dimension) {
            let saved = state.gates.save(&dimension);
            if let Err(error) = SAVED.set(host, Holder::Level, saved) {
                warn(host, &format!("Gates of {dimension} were not saved: {error:?}"));
            }
        }
        drop(told);
        drop(state);
        if watched {
            devices::watch(&self.state, host, &dimension);
        }
    }
}
