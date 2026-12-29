//! Astra Fabrica for Horizon, a first slice: the energy shield, the source that feeds it and the parts it is made of.
//! The rules are in `rules/`, shared in behaviour with the Java mod; the rest here is only Horizon.

mod rules;
mod shield;

use mod_api::{
    Block, BlocksEvent, HostSide, Hooks, Item, ItemsEvent, LevelTickPostEvent, ModEnergyBuffer, Registrar,
    RegistrationContext,
};

const SHIELD: &str = "astrafabrica:energy_shield";
const SOURCE: &str = "astrafabrica:creative_energy_source";
const PARTS: [&str; 7] = [
    "conductive_wire",
    "structural_plate",
    "control_chip",
    "machine_casing",
    "copper_coil",
    "power_cell",
    "field_lens",
];

#[derive(Default)]
pub struct AstraFabrica {
    particles: shield::Particles,
}

#[mod_api::horizon_mod]
impl Hooks for AstraFabrica {
    fn blocks(&self, _: &RegistrationContext, event: &mut BlocksEvent<'_>) {
        event.blocks.push(Block::new(SHIELD, "minecraft:iron_block"));
        event.blocks.push(Block::new(SOURCE, "minecraft:iron_block"));
    }

    fn items(&self, _: &RegistrationContext, event: &mut ItemsEvent<'_>) {
        for part in PARTS {
            event.items.push(Item::new(format!("astrafabrica:{part}"), "minecraft:paper"));
        }
    }

    fn register(&self, registrar: &mut dyn Registrar, _: &RegistrationContext) {
        registrar.block_entity_type("shield").blocks(&["energy_shield"]).build();
        let block = registrar.block_key(SHIELD);
        registrar.block_energy(
            &block,
            // An inlet only: the shield itself takes out what it spends.
            ModEnergyBuffer {
                capacity: 100_000,
                max_insert: 10_000,
                max_extract: 0,
                insert_faces: [true; 6],
                extract_faces: [false; 6],
                ..Default::default()
            },
        );
        registrar.block_part(block, shield::Part);
        self.particles.register(registrar);
    }

    fn level_tick_post(&self, host: HostSide, event: &mut LevelTickPostEvent) {
        if let HostSide::Server(host) = host {
            shield::tick(host, event.level, &self.particles);
        }
    }
}
