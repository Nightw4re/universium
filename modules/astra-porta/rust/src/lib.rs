//! Astra Porta for Horizon, a first slice: the construction blocks, gates with addresses, dialing by command and
//! players passing through.
//! Gates are saved and their chunks held while connected; the Core stores energy that connections cost; gates have an
//! owner, access keys and a shield. No items pass yet.

mod gates;
mod rules;

use std::sync::{Mutex, OnceLock};

use crate::rules::geometry::{Cell, Pos};
use crate::rules::passage::Vec3;
use mod_api::{
    AttachmentCodec, AttachmentError, AttachmentType, Compound, ModEnergyBuffer, Holder, LevelLoadEvent, Registrar, Tag, TicketController,
    Block, BlocksEvent, Command, HostBlockStates, CommandArgumentValue, CommandSource, Flow, Hooks, PlayerRef, RegisterCommandsEvent,
    RegistrationContext,
    RunModCommandEvent, ServerHost, ServerTickEvent, Text,
};

use crate::gates::{Body, CAPACITY, DIAL_TICKS, Gates, INPUT, Refusal, World, visitor};
use crate::rules::security::Permission;

const BLOCKS: [(&str, Cell); 3] = [
    ("astraporta:portal_frame", Cell::Frame),
    ("astraporta:portal_node", Cell::Node),
    ("astraporta:portal_core", Cell::Core),
];

const COMMANDS: [&str; 10] = [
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
];

/// For keys, which are secrets.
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
}

/// Addresses are public names, not secrets: a small generator seeded by the time of the asking is enough.
fn next_random(seed: &mut u64, ticks: u64, most: usize) -> usize {
    *seed = seed.wrapping_mul(6364136223846793005).wrapping_add(ticks | 1);
    (*seed >> 33) as usize % most
}

#[derive(Default)]
struct AstraPorta {
    state: Mutex<State>,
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
}

impl Game<'_> {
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

    fn players(&self, dimension: &str) -> Vec<Body> {
        let players = self.host.players().server_players();
        players
            .into_iter()
            .filter_map(|player| {
                let entity = player.entity();
                let level = entity.level(&*self.host)?;
                if level.dimension_id() != dimension {
                    return None;
                }
                let feet = entity.position(&*self.host)?;
                // The size of a standing player; a smaller pose only finds more room than it needs.
                Some(Body { id: player.uuid(), feet, width: 0.6, height: 1.8 })
            })
            .collect()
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

    fn energy(&self, dimension: &str, core: Pos) -> i64 {
        let stored = || {
            let level = self.host.level(dimension)?;
            let entity = self.host.block_entity(level, [core.x, core.y, core.z])?;
            match entity.data(&*self.host)?.get(&"energy".into()) {
                Some(&Tag::Int(energy)) => Some(i64::from(energy)),
                _ => None,
            }
        };
        stored().unwrap_or(0)
    }

    fn set_energy(&mut self, dimension: &str, core: Pos, energy: i64) {
        let level = self.host.level(dimension);
        let entity = level.and_then(|level| self.host.block_entity(level, [core.x, core.y, core.z]));
        if let Some(entity) = entity {
            let data: Compound = [("energy".into(), Tag::Int(energy.clamp(0, CAPACITY) as i32))].into();
            if let Err(error) = entity.merge_data(self.host, data) {
                log::error!("Energy of the Core at {core:?} was not written: {error:?}");
            }
        }
    }

    fn hold(&mut self, dimension: &str, chunk: [i32; 2], connection: u128, held: bool) {
        let level = self.host.level(dimension);
        let chunk = level.and_then(|level| self.host.chunk(level, chunk));
        if let (Some(chunk), Some(tickets)) = (chunk, self.tickets) {
            // Runtime only: a restart closes every connection and leaves nothing loaded.
            chunk.set_transient_forced(self.host, tickets, connection, held, false);
        }
    }

    fn teleport(&mut self, player: u128, dimension: &str, feet: Vec3) {
        if let Some(player) = self.player(player) {
            player.entity().teleport_to_level(self.host, dimension, feet, None);
        }
    }
}

#[mod_api::horizon_mod]
impl Hooks for AstraPorta {
    fn blocks(&self, _: &RegistrationContext, event: &mut BlocksEvent<'_>) {
        for (id, _) in BLOCKS {
            event.blocks.push(Block::new(id, "minecraft:stone"));
        }
    }

    fn register(&self, registrar: &mut dyn Registrar, _: &RegistrationContext) {
        let _ = self.tickets.set(registrar.register_ticket_controller("gates", false));
        registrar.block_entity_type("core").blocks(&["portal_core"]).build();
        let core = registrar.block_key("astraporta:portal_core");
        let buffer = ModEnergyBuffer {
            capacity: CAPACITY as i32,
            max_insert: INPUT as i32,
            max_extract: 0,
            insert_faces: [true; 6],
            extract_faces: [false; 6],
        };
        registrar.block_energy(&core, buffer);
    }

    fn level_load(&self, host: &mut dyn ServerHost, event: &mut LevelLoadEvent<'_>) {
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
        let CommandSource::Player { player, .. } = event.source else {
            return Flow::Continue;
        };
        let Some(&CommandArgumentValue::BlockPos([x, y, z])) = invocation.argument("core") else {
            return Flow::Continue;
        };
        let Some(level) = player.entity().level(&*host) else {
            return Flow::Continue;
        };
        let dimension = level.dimension_id();
        let word = |name: &str| match invocation.argument(name) {
            Some(CommandArgumentValue::String(value)) => value.as_str(),
            _ => "",
        };
        let on = word("on") == "on";
        let core = Pos::new(x, y, z);
        let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        let State { gates, ticks, random } = &mut *state;
        *random = random.wrapping_add(player.uuid() as u64);
        let tickets = self.tickets.get().copied();
        let mut game = Game { host, tickets };
        let who = player.uuid();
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
            "key" => gates.permitted(dimension, core, who, Permission::Keys).map(|gate| {
                match gate.keys.create(word("name"), secure_random) {
                    Some(secret) => format!("Key {}: {secret}", word("name")),
                    None => "The gate has all the keys it can hold".into(),
                }
            }),
            "revoke" => gates.permitted(dimension, core, who, Permission::Keys).map(|gate| {
                if gate.keys.revoke(word("name")) { "Revoked".into() } else { "No such key".into() }
            }),
            "unlock" => gates.unlock(dimension, core, word("secret"), who, *ticks).map(|()| "Unlocked".into()),
            "shield" => gates.permitted(dimension, core, who, Permission::Shield).map(|gate| {
                gate.shield_on = on;
                format!("Shield on: {on}")
            }),
            "status" => {
                let energy = game.energy(dimension, core);
                gates.permitted(dimension, core, who, Permission::Operate).map(|gate| {
                    format!("{}: {energy} FE, shield {} FE", gate.address, gate.shield.amount())
                })
            }
            _ => return Flow::Continue,
        };
        let line = done.unwrap_or_else(|refusal| format!("Refused: {refusal:?}"));
        // The player stands in the dimension of the gate, so this is the level whose gates may have changed.
        let saved = gates.save(dimension);
        if let Err(error) = SAVED.set(host, Holder::Level, saved) {
            log::error!("Gates of {dimension} were not saved: {error:?}");
        }
        // A player who has left gets no answer.
        let _ = player.tell(host, Text::literal(line));
        Flow::Cancel
    }

    fn server_tick(&self, host: &mut dyn ServerHost, _: &mut ServerTickEvent<'_>) {
        let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        state.ticks += 1;
        let ticks = state.ticks;
        state.gates.tick(&mut Game { host, tickets: self.tickets.get().copied() }, ticks);
    }
}
