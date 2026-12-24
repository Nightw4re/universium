//! Astra Porta for Horizon, a first slice: the construction blocks, gates with addresses, dialing by command and
//! players passing through.
//! Gates are saved and their chunks held while connected. No energy, items, security or shields yet.

mod gates;
mod rules;

use std::sync::{Mutex, OnceLock};

use crate::rules::geometry::{Cell, Pos};
use crate::rules::passage::Vec3;
use mod_api::{
    AttachmentCodec, AttachmentError, AttachmentType, Compound, Holder, LevelLoadEvent, Registrar, Tag, TicketController,
    Block, BlocksEvent, Command, HostBlockStates, CommandArgumentValue, CommandSource, Flow, Hooks, PlayerRef, RegisterCommandsEvent,
    RegistrationContext,
    RunModCommandEvent, ServerHost, ServerTickEvent, Text,
};

use crate::gates::{Body, DIAL_TICKS, Gates, World};

const BLOCKS: [(&str, Cell); 3] = [
    ("astraporta:portal_frame", Cell::Frame),
    ("astraporta:portal_node", Cell::Node),
    ("astraporta:portal_core", Cell::Core),
];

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
    }

    fn level_load(&self, host: &mut dyn ServerHost, event: &mut LevelLoadEvent<'_>) {
        let dimension = event.dimension.to_string();
        if let Ok(text) = SAVED.get(host, Holder::Level) {
            let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
            state.gates.load(&dimension, &text);
        }
    }

    fn register_commands(&self, _: &mut dyn ServerHost, event: &mut RegisterCommandsEvent<'_>) {
        event.commands.push(Command::new("astraporta address <core:block_pos>"));
        event.commands.push(Command::new("astraporta dial <core:block_pos> <address:word>"));
    }

    fn run_mod_command(&self, host: &mut dyn ServerHost, event: &mut RunModCommandEvent<'_>) -> Flow {
        let invocation = event.command;
        if invocation.literals.first().map(String::as_str) != Some("astraporta") {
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
        let core = Pos::new(x, y, z);
        let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        let State { gates, ticks, random } = &mut *state;
        *random = random.wrapping_add(player.uuid() as u64);
        let tickets = self.tickets.get().copied();
        let line = match invocation.argument("address") {
            Some(CommandArgumentValue::String(target)) => {
                match gates.dial(&mut Game { host, tickets }, dimension, core, target, *ticks) {
                    Ok(()) => format!("Dialing {target}: {} seconds", DIAL_TICKS / 20),
                    Err(refusal) => format!("Not dialed: {refusal:?}"),
                }
            }
            _ => match gates.register(&Game { host, tickets }, dimension, core, |most| next_random(random, *ticks, most)) {
                Ok(address) => format!("Address: {address}"),
                Err(refusal) => format!("No gate: {refusal:?}"),
            },
        };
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
        if state.gates.open() > 0 {
            state.gates.tick(&mut Game { host, tickets: self.tickets.get().copied() }, ticks);
        }
    }
}
