//! Astra Porta for Horizon, a first slice: the construction blocks, gates with addresses, dialing by command and
//! players and entities passing through.
//! Gates are saved and their chunks held while connected; the Core stores energy that connections cost; gates have an
//! owner, access keys, upgrades with capacitors, and a shield.

mod gates;
mod rules;
mod upgrades;

use std::sync::{Mutex, OnceLock};

use crate::rules::geometry::{Cell, Pos};
use crate::rules::passage::Vec3;
use mod_api::{
    AttachmentCodec, AttachmentError, AttachmentType, Compound, ModEnergyBuffer, Holder, LevelLoadEvent, Registrar, Tag, TicketController,
    Block, BlocksEvent, Command, HostBlockStates, CommandArgumentValue, CommandSource, Flow, Hooks, PlayerRef, RegisterCommandsEvent,
    RegistrationContext,
    BlockDropsEvent, BlockKey, BlockPart, ItemDrop, LevelDimension, LevelHost, SetPlacedByEvent,
    RunModCommandEvent, Identifier, Hand, InteractionResult, Item, ItemKey, ItemStack, ItemsEvent, UseItemOnBlockEvent, UsePhase, ServerHost, ServerTickEvent, ServerTickPhase, Text,
    EntityRef, HostSide, LevelTickPostEvent, PermissionLevel, ConsoleLevel,
};

use std::collections::{HashMap, HashSet};
use std::sync::Arc;

use crate::gates::{Body, DIAL_TICKS, Gates, Refusal, World, visitor};
use crate::rules::security::Permission;
use crate::upgrades::Upgrade;

/// What a Core block takes from cables before its gate takes it over, enough for any input upgrades.
const INLET: i32 = 100_000_000;

const BLOCKS: [(&str, Cell); 3] = [
    ("astraporta:portal_frame", Cell::Frame),
    ("astraporta:portal_node", Cell::Node),
    ("astraporta:portal_core", Cell::Core),
];

const COMMANDS: [&str; 11] = [
    "astraporta address <core:block_pos>",
    "astraporta dial <core:block_pos> <address:word>",
    "astraporta close <core:block_pos>",
    "astraporta public <core:block_pos> <on:word>",
    "astraporta allow <core:block_pos> <who:player> <on:word>",
    "astraporta key <core:block_pos> <name:word>",
    "astraporta revoke <core:block_pos> <name:word>",
    "astraporta unlock <core:block_pos> <secret:word>",
    "astraporta shield <core:block_pos> <on:word>",
    "astraporta status <core:block_pos>",
    "astraporta remove <core:block_pos> <upgrade:word>",
];

/// What never travels: what hangs on a wall or only marks a place, and the dragon, which must not leave its fight.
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

/// Puts a removed upgrade into the first free slot of the player's pockets.
fn give(host: &mut dyn ServerHost, id: u128, upgrade: Upgrade) {
    let Some(player) = host.players().server_players().into_iter().find(|p| p.uuid() == id) else { return };
    let Some(item) = item_key(host, upgrade) else { return };
    let used: HashSet<u32> =
        player.inventory_slots(&*host).unwrap_or_default().into_iter().map(|(slot, _)| slot).collect();
    let Some(free) = (0..36).find(|slot| !used.contains(slot)) else {
        warn(host, &format!("No room to give back {}", upgrade.id()));
        return;
    };
    if let Err(refusal) = player.set_inventory_slot(host, free, Some(ItemStack::of(item))) {
        warn(host, &format!("{} was not given back: {refusal:?}"  , upgrade.id()));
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
    ticks: u64,
    random: u64,
    /// Dimensions whose gates a command changed since their level last saved them.
    changed: HashSet<String>,
}

/// Addresses are public names, not secrets: a small generator seeded by the time of the asking is enough.
fn next_random(seed: &mut u64, ticks: u64, most: usize) -> usize {
    *seed = seed.wrapping_mul(6364136223846793005).wrapping_add(ticks | 1);
    (*seed >> 33) as usize % most
}

#[derive(Default)]
struct AstraPorta {
    state: Arc<Mutex<State>>,
    /// The Core block and its item, for the hooks that cannot look them up themselves.
    core: OnceLock<BlockKey>,
    core_item: OnceLock<ItemKey>,
    tickets: OnceLock<TicketController>,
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
}

impl<'a> Game<'a> {
    fn new(host: &'a mut dyn ServerHost, tickets: Option<TicketController>) -> Self {
        Game { host, tickets, seen: HashMap::new() }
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
        for entity in level.entities_in(&*self.host, min, max).unwrap_or_default() {
            if entity.is_passenger(&*self.host) == Some(true) || entity.is_alive(&*self.host) == Some(false) {
                continue;
            }
            let Some(kind) = entity.kind(&*self.host) else { continue };
            let kind = kind.id(&*self.host).to_string();
            if STAYS.contains(&kind.as_str()) {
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

/// What happens to a Core block that is set down.
struct CorePart {
    state: Arc<Mutex<State>>,
}

#[mod_api::horizon_part]
impl BlockPart for CorePart {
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
        let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        state.gates.place(&mut Game::new(host, None), &dimension, core, address.as_deref());
    }
}

#[mod_api::horizon_mod]
impl Hooks for AstraPorta {
    fn blocks(&self, _: &RegistrationContext, event: &mut BlocksEvent<'_>) {
        for (id, _) in BLOCKS {
            event.blocks.push(Block::new(id, "minecraft:stone"));
        }
    }

    fn items(&self, _: &RegistrationContext, event: &mut ItemsEvent<'_>) {
        for upgrade in Upgrade::ALL {
            event.items.push(Item::new(format!("astraporta:{}", upgrade.id()), "minecraft:paper"));
        }
    }

    /// A mined Core drops as an item that names its gate.
    fn block_drops(&self, _: &dyn LevelHost, event: &mut BlockDropsEvent<'_>) -> Flow {
        if self.core.get() != Some(&event.state.block()) {
            return Flow::Continue;
        }
        let Some(&item) = self.core_item.get() else { return Flow::Continue };
        let dimension = match event.dimension {
            LevelDimension::Overworld => "minecraft:overworld".to_string(),
            LevelDimension::Nether => "minecraft:the_nether".to_string(),
            LevelDimension::End => "minecraft:the_end".to_string(),
            LevelDimension::Custom(key) => key.to_string(),
        };
        let at = [event.pos.x, event.pos.y, event.pos.z];
        let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        let address = state.gates.pick_up(&dimension, Pos::new(at[0], at[1], at[2]));
        drop(state);
        let mut stack = ItemStack::of(item);
        if let Some(address) = address {
            let gate: Compound = [("astraporta".into(), Tag::String(address.as_str().into()))].into();
            let patch: Compound = [("minecraft:custom_data".into(), Tag::Compound(gate))].into();
            // Refused only for a patch that contradicts the stack; this one cannot.
            let _ = stack.set_components(patch);
        }
        event.drops.clear();
        event.drops.push(ItemDrop::new(stack, at.map(|v| f64::from(v) + 0.5), [0.0, 0.2, 0.0], 10));
        Flow::Continue
    }

    /// An upgrade used on a Core goes into its gate.
    fn use_item_on_block(&self, host: HostSide, event: &mut UseItemOnBlockEvent<'_>) -> Flow {
        let HostSide::Server(host) = host else { return Flow::Continue };
        if event.phase != UsePhase::Block {
            return Flow::Continue;
        }
        let click = event.click;
        let Some(stack) = click.stack else { return Flow::Continue };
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
        let State { gates, ticks, random, changed } = &mut *state;
        let game = Game::new(host, None);
        if game.cell(&dimension, core) != Cell::Core {
            return Flow::Continue;
        }
        let who = Some(click.player);
        let done = gates
            .register(&game, &dimension, core, who, |most| next_random(random, *ticks, most))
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
                format!("Inserted: {}", upgrade.id())
            }
            Ok(false) => "The Core has no room for it".into(),
            Err(refusal) => format!("Refused: {refusal:?}"),
        };
        if let Err(error) = player.action_bar(host, Text::literal(line)) {
            warn(host, &format!("An answer was not sent: {error:?}"));
        }
        *event.cancellation_result = InteractionResult::Success;
        Flow::Cancel
    }

    fn register(&self, registrar: &mut dyn Registrar, _: &RegistrationContext) {
        let _ = self.tickets.set(registrar.register_ticket_controller("gates", false));
        registrar.block_entity_type("core").blocks(&["portal_core"]).build();
        let core = registrar.block_key("astraporta:portal_core");
        let _ = self.core.set(core);
        let buffer = ModEnergyBuffer {
            // An inlet only: the gate takes it over every tick and holds far more than a block can.
            capacity: INLET,
            max_insert: INLET,
            max_extract: 0,
            insert_faces: [true; 6],
            extract_faces: [false; 6],
        };
        registrar.block_energy(&core, buffer);
        registrar.block_part(core, CorePart { state: self.state.clone() });
    }

    fn level_load(&self, host: &mut dyn ServerHost, event: &mut LevelLoadEvent<'_>) {
        if let Some(item) = Identifier::parse("astraporta:portal_core").ok().and_then(|id| host.item_key(&id)) {
            let _ = self.core_item.set(item);
        }
        let dimension = event.dimension.to_string();
        if let Ok(text) = SAVED.get(host, Holder::Level) {
            let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
            state.gates.load(&dimension, &text);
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
            _ => return Flow::Continue,
        };
        let Some(&CommandArgumentValue::BlockPos([x, y, z])) = invocation.argument("core") else {
            return Flow::Continue;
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
        let State { gates, ticks, random, changed } = &mut *state;
        let who = player.map(|player| player.uuid());
        *random = random.wrapping_add(who.unwrap_or_default() as u64);
        let tickets = self.tickets.get().copied();
        let mut game = Game::new(host, tickets);
        let mut removed = None;
        let done: Result<String, Refusal> = match action.unwrap_or_default() {
            "address" => gates
                .register(&game, dimension, core, who, |most| next_random(random, *ticks, most))
                .map(|address| format!("Address: {address}")),
            "dial" => gates
                .dial(&mut game, dimension, core, word("address"), who, *ticks)
                .map(|()| format!("Dialing {}: {} seconds", word("address"), DIAL_TICKS / 20)),
            "close" => gates.close(&mut game, dimension, core, who).map(|()| "Closed".into()),
            "public" => gates.permitted(dimension, core, who, Permission::Configure).map(|gate| {
                gate.access.open = on;
                format!("Open to everyone: {on}")
            }),
            "allow" => match invocation.argument("who") {
                Some(CommandArgumentValue::Player(guest)) => {
                    let guest = guest.uuid();
                    gates.permitted(dimension, core, who, Permission::Configure).map(|gate| {
                        gate.access.grant(guest, if on { visitor() } else { Default::default() });
                        format!("Allowed: {on}")
                    })
                }
                _ => return Flow::Continue,
            },
            "key" if who.is_some() => gates.permitted(dimension, core, who, Permission::Keys).map(|gate| {
                match gate.keys.create(word("name"), secure_random) {
                    Some(secret) => format!("Key {}: {secret}", word("name")),
                    None => "The gate has all the keys it can hold".into(),
                }
            }),
            "revoke" => gates.permitted(dimension, core, who, Permission::Keys).map(|gate| {
                if gate.keys.revoke(word("name")) { "Revoked".into() } else { "No such key".into() }
            }),
            "unlock" => match who {
                Some(who) => gates.unlock(dimension, core, word("secret"), who, *ticks).map(|()| "Unlocked".into()),
                None => return Flow::Continue,
            },
            "shield" => gates.permitted(dimension, core, who, Permission::Shield).and_then(|gate| {
                if on && !gate.has_shield() {
                    return Err(Refusal::NoShieldModule);
                }
                gate.shield_on = on;
                Ok(format!("Shield on: {on}"))
            }),
            "remove" => match Upgrade::by_id(word("upgrade")) {
                Some(upgrade) => gates.permitted(dimension, core, who, Permission::Configure).map(|gate| {
                    if !gate.remove(upgrade) {
                        return "It is not there, or what is stored would not fit without it".into();
                    }
                    removed = Some(upgrade);
                    format!("Removed: {}", upgrade.id())
                }),
                None => return Flow::Continue,
            },
            "status" => gates.permitted(dimension, core, who, Permission::Operate).map(|gate| {
                let upgrades: Vec<&str> = gate.upgrades.iter().map(|u| u.id()).collect();
                format!(
                    "{}: {} of {} FE, shield {} FE, upgrades: {}",
                    gate.address,
                    gate.energy.amount(),
                    gate.energy.capacity(),
                    gate.shield.amount(),
                    if upgrades.is_empty() { "none".into() } else { upgrades.join(", ") },
                )
            }),
            _ => return Flow::Continue,
        };
        let line = done.unwrap_or_else(|refusal| format!("Refused: {refusal:?}"));
        changed.insert(dimension.to_string());
        drop(state);
        if let (Some(upgrade), Some(id)) = (removed, who) {
            give(host, id, upgrade);
        }
        // To the player's chat or the console, whichever asked.
        if let Err(error) = host.commands().feedback(Text::literal(line)) {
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
        state.gates.tick(&mut Game::new(host, self.tickets.get().copied()), &dimension, ticks);
        let asked = state.changed.remove(&dimension);
        // Once a second is often enough for energy that only counts up.
        if asked || ticks % 20 == 0 && state.gates.take_changed(&dimension) {
            let saved = state.gates.save(&dimension);
            if let Err(error) = SAVED.set(host, Holder::Level, saved) {
                warn(host, &format!("Gates of {dimension} were not saved: {error:?}"));
            }
        }
    }
}
