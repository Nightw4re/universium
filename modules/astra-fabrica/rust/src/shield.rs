//! The energy shield: a ball about its emitter that stops what is shot into it from outside.
//!
//! What it holds is kept in its block entity: `energy` (the buffer other mods fill), `charge`, `down` (ticks it still
//! stays down), `radius` and `up`. Only shields near a player work, as only those are looked for.

use std::sync::OnceLock;

use mod_api::{
    BlockPart, Compound, InteractionResult, LevelRef, ParticleKey, ParticleOptions, Registrar, ServerHost, SoundSource,
    Tag, Text, UseWithoutItemEvent,
};

use crate::rules::barrier::{self, Ball};
use crate::rules::{charge, load};
use crate::{SHIELD, SOURCE};

/// As the Java mod's settings have them by default.
const CHARGE: i64 = 2000;
const RECHARGE: i64 = 5;
const PER_BLOCK: f64 = 1.0;
const COOLDOWN: i32 = 200;
const RADIUS: std::ops::RangeInclusive<i32> = 3..=12;
const DEFAULT_RADIUS: i32 = 5;
/// How far about a player shields are looked for; a level read takes at most 64 chunks.
const NEAR: i32 = 48;

#[derive(Default)]
pub struct Particles {
    spark: OnceLock<ParticleKey>,
    dust: OnceLock<ParticleKey>,
}

impl Particles {
    pub fn register(&self, registrar: &mut dyn Registrar) {
        let _ = self.spark.set(registrar.particle_key("minecraft:electric_spark"));
        let _ = self.dust.set(registrar.particle_key("minecraft:dust"));
    }
}

#[derive(Clone, Copy)]
struct Held {
    energy: i64,
    charge: i64,
    down: i32,
    radius: i32,
    up: bool,
}

fn number(data: &Compound, name: &str) -> i64 {
    match data.get(&name.into()) {
        Some(&Tag::Int(value)) => value.into(),
        Some(&Tag::Long(value)) => value,
        _ => 0,
    }
}

fn read(host: &dyn ServerHost, level: LevelRef, pos: [i32; 3]) -> Option<Held> {
    let data = host.block_entity(level, pos)?.data(host)?;
    let radius = number(&data, "radius") as i32;
    Some(Held {
        energy: number(&data, "energy"),
        charge: number(&data, "charge"),
        down: number(&data, "down") as i32,
        radius: if RADIUS.contains(&radius) { radius } else { DEFAULT_RADIUS },
        up: number(&data, "up") != 0,
    })
}

fn write(host: &mut dyn ServerHost, level: LevelRef, pos: [i32; 3], held: Held) {
    let Some(entity) = host.block_entity(level, pos) else { return };
    let data: Compound = [
        ("energy".into(), Tag::Int(held.energy as i32)),
        ("charge".into(), Tag::Long(held.charge)),
        ("down".into(), Tag::Int(held.down)),
        ("radius".into(), Tag::Int(held.radius)),
        ("up".into(), Tag::Int(held.up.into())),
    ]
    .into();
    // A block entity that has just gone has nothing left to keep.
    let _ = entity.merge_data(host, data);
}

/// Cycles the radius and says how the shield stands, in place of the window of the Java mod.
pub struct Part;

#[mod_api::horizon_part]
impl BlockPart for Part {
    fn use_without_item(
        &self,
        host: &mut dyn ServerHost,
        event: &mut UseWithoutItemEvent<'_>,
    ) -> Option<InteractionResult> {
        let click = event.click;
        let player = host.players().server_players().into_iter().find(|p| p.uuid() == click.player)?;
        let level = player.entity().level(&*host)?;
        let mut held = read(host, level, click.pos)?;
        held.radius = if held.radius >= *RADIUS.end() { *RADIUS.start() } else { held.radius + 1 };
        write(host, level, click.pos, held);
        let line = format!(
            "Radius {} · charge {}/{} · energy {} FE",
            held.radius, held.charge, CHARGE, held.energy
        );
        let _ = player.action_bar(host, Text::literal(line));
        Some(InteractionResult::Success)
    }
}

struct Shield {
    pos: [i32; 3],
    ball: Ball,
    held: Held,
}

fn block_at(host: &dyn ServerHost, level: LevelRef, pos: [i32; 3], id: &str) -> bool {
    let Some(state) = level.block_state(host, pos) else { return false };
    host.block_key(id) == Some(state.block())
}

fn shields(host: &dyn ServerHost, level: LevelRef) -> Vec<[i32; 3]> {
    let mut found = Vec::new();
    for player in host.players().server_players() {
        let entity = player.entity();
        if entity.level(host).is_none_or(|own| own.dimension_id() != level.dimension_id()) {
            continue;
        }
        let Some(at) = entity.position(host) else { continue };
        let at = at.map(|c| c.floor() as i32);
        let near = level.block_entities(host, at.map(|c| c - NEAR), at.map(|c| c + NEAR));
        for block in near.into_iter().flatten() {
            if block.id == "astrafabrica:shield" && !found.contains(&block.pos) && block_at(host, level, block.pos, SHIELD)
            {
                found.push(block.pos);
            }
        }
    }
    found
}

pub fn tick(host: &mut dyn ServerHost, level: LevelRef, particles: &Particles) {
    let time = level.game_time(host).unwrap_or_default();
    let mut up = Vec::new();
    // First what each pays for standing, so that all know which others are up before any shot is looked at.
    for pos in shields(host, level) {
        let Some(mut held) = read(host, level, pos) else { continue };
        let endless = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]
            .iter()
            .any(|side| block_at(host, level, std::array::from_fn(|i| pos[i] + side[i]), SOURCE));
        let cost = load::passive(load::surface(held.radius.into()), 1, PER_BLOCK);
        let middle = pos.map(|c| f64::from(c) + 0.5);
        if held.down > 0 {
            held.down -= 1;
        } else if !endless && held.energy < cost {
            // One that was up and ran out stays down a while.
            if held.up {
                fall(host, level, middle, &mut held);
            }
        } else {
            let stored = if endless { i64::MAX } else { held.energy };
            held.charge = held.charge.min(CHARGE);
            let filled = charge::filled(held.charge, CHARGE, RECHARGE, stored, cost);
            held.charge += filled;
            if !endless {
                held.energy -= cost + filled;
            }
            if !held.up {
                sound(host, level, "minecraft:block.beacon.activate", middle);
                held.up = true;
            }
            up.push(Shield { pos, ball: Ball { middle, radius: held.radius.into() }, held });
            continue;
        }
        write(host, level, pos, held);
    }
    let balls: Vec<Ball> = up.iter().map(|shield| shield.ball).collect();
    for (index, shield) in up.iter_mut().enumerate() {
        let others: Vec<Ball> =
            balls.iter().enumerate().filter(|(other, _)| *other != index).map(|(_, ball)| *ball).collect();
        stop_shots(host, level, particles, shield, &others);
        if shield.held.up && time % 20 == 0 {
            draw(host, level, particles, shield, &others);
        }
        write(host, level, shield.pos, shield.held);
    }
}

fn stop_shots(host: &mut dyn ServerHost, level: LevelRef, particles: &Particles, shield: &mut Shield, others: &[Ball]) {
    let reach = shield.ball.radius + 6.0;
    let middle = shield.ball.middle;
    let near = level.entities_in(host, middle.map(|c| c - reach), middle.map(|c| c + reach));
    for entity in near.into_iter().flatten() {
        let Some(shot) = host.projectile(entity) else { continue };
        let (Some(from), Some(speed)) = (entity.position(host), entity.velocity(host)) else { continue };
        let length = speed.iter().map(|c| c * c).sum::<f64>().sqrt();
        if length == 0.0 {
            continue;
        }
        // This is the way it is about to go.
        let to = std::array::from_fn(|i| from[i] + speed[i] * 1.1 + speed[i] / length * 0.2);
        let Some(along) = barrier::crossing(shield.ball, others, from, to, true, false) else { continue };
        let blow = shot.base_damage(host).map_or(load::TRIFLE, load::arrow);
        // One too strong for what is left gets through and takes the shield down.
        if blow > shield.held.charge {
            fall(host, level, middle, &mut shield.held);
            return;
        }
        if !entity.discard(host) {
            continue;
        }
        shield.held.charge -= blow;
        let at = std::array::from_fn(|i| from[i] + (to[i] - from[i]) * along);
        if let Some(&spark) = particles.spark.get() {
            level.send_particles(host, &ParticleOptions::simple(spark), None, at, [0.2; 3], 0.2, 10);
        }
        sound(host, level, "minecraft:item.shield.block", at);
    }
}

fn fall(host: &mut dyn ServerHost, level: LevelRef, middle: [f64; 3], held: &mut Held) {
    held.up = false;
    held.charge = 0;
    held.down = COOLDOWN;
    sound(host, level, "minecraft:block.beacon.deactivate", middle);
}

fn sound(host: &mut dyn ServerHost, level: LevelRef, name: &str, at: [f64; 3]) {
    level.play_sound(host, name, at, SoundSource::Blocks, 1.0, 1.0);
}

/// Dots evenly over the ball, where no other shield covers it, in the colour of its charge.
fn draw(host: &mut dyn ServerHost, level: LevelRef, particles: &Particles, shield: &Shield, others: &[Ball]) {
    let Some(&dust) = particles.dust.get() else { return };
    let mut options = ParticleOptions::simple(dust);
    let tint = charge::tint(shield.held.charge, CHARGE);
    let part = |shift: i32| (tint >> shift & 0xFF) as f32 / 255.0;
    options.color = [part(16), part(8), part(0), 1.0];
    options.scale = 2.0;
    let radius = shield.ball.radius;
    let dots = load::surface(radius) / 2;
    let golden = std::f64::consts::PI * (3.0 - 5f64.sqrt());
    for i in 0..dots {
        let y = 1.0 - 2.0 * (i as f64 + 0.5) / dots as f64;
        let ring = (1.0 - y * y).sqrt();
        let turn = golden * i as f64;
        let way = [turn.cos() * ring, y, turn.sin() * ring];
        let at: [f64; 3] = std::array::from_fn(|i| shield.ball.middle[i] + way[i] * radius);
        let covered = others.iter().any(|ball| {
            (0..3).map(|i| (at[i] - ball.middle[i]).powi(2)).sum::<f64>() <= ball.radius * ball.radius
        });
        if !covered {
            level.send_particles(host, &options, None, at, [0.0; 3], 0.0, 1);
        }
    }
}
