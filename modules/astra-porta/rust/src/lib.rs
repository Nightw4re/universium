//! Astra Porta for Horizon, a first slice: the construction blocks, gates with addresses, dialing by command and
//! players passing through. No energy, items, security or shields yet, and the gates are not saved.

mod gates;
mod rules;

use std::sync::Mutex;

use crate::rules::geometry::{Cell, Pos};
use crate::rules::passage::Vec3;
use mod_api::{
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
}

struct Game<'a> {
    host: &'a mut dyn ServerHost,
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
        let line = match invocation.argument("address") {
            Some(CommandArgumentValue::String(target)) => {
                match gates.dial(&Game { host }, dimension, core, target, *ticks) {
                    Ok(()) => format!("Dialing {target}: {} seconds", DIAL_TICKS / 20),
                    Err(refusal) => format!("Not dialed: {refusal:?}"),
                }
            }
            _ => match gates.register(&Game { host }, dimension, core, |most| next_random(random, *ticks, most)) {
                Ok(address) => format!("Address: {address}"),
                Err(refusal) => format!("No gate: {refusal:?}"),
            },
        };
        // A player who has left gets no answer.
        let _ = player.tell(host, Text::literal(line));
        Flow::Cancel
    }

    fn server_tick(&self, host: &mut dyn ServerHost, _: &mut ServerTickEvent<'_>) {
        let mut state = self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        state.ticks += 1;
        let ticks = state.ticks;
        if state.gates.open() > 0 {
            state.gates.tick(&mut Game { host }, ticks);
        }
    }
}
