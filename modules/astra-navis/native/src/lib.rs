//! The C interface Java calls. Every call takes a world made by `an_world_new`; a world is used by one
//! thread at a time. A panic never crosses into Java: the call then answers with its failure value.

#[allow(dead_code)]
#[path = "../../rust/src/ship/mod.rs"]
mod ship;

use std::panic::{AssertUnwindSafe, catch_unwind};

use ship::{Environment, Event, Facing, Input, Kind, Module, Pose6, World, fill};

/// Changes whenever a function or the layout of an array changes.
const VERSION: u32 = 4;
/// The numbers of one event: type, module, position, direction and ship.
const EVENT: usize = 9;
/// The numbers of a pose: position, rotation (x, y, z, w), velocity and spin.
const POSE: usize = 13;

fn guard<T>(failed: T, call: impl FnOnce() -> T) -> T {
    catch_unwind(AssertUnwindSafe(call)).unwrap_or(failed)
}

/// # Safety
/// `world` is null or came from `an_world_new` and was not freed.
unsafe fn with<T: Copy>(world: *mut World, failed: T, call: impl FnOnce(&mut World) -> T) -> T {
    match unsafe { world.as_mut() } {
        Some(world) => guard(failed, || call(world)),
        None => failed,
    }
}

fn pose(v: &[f64]) -> Pose6 {
    Pose6 {
        position: [v[0], v[1], v[2]],
        rotation: [v[3], v[4], v[5], v[6]],
        velocity: [v[7], v[8], v[9]],
        spin: [v[10], v[11], v[12]],
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn an_version() -> u32 {
    VERSION
}

#[unsafe(no_mangle)]
pub extern "C" fn an_world_new(gravity: f64, drag: f64) -> *mut World {
    guard(std::ptr::null_mut(), || Box::into_raw(Box::new(World::new(Environment { gravity, drag }))))
}

/// # Safety
/// As `with`; the world is gone afterwards.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_world_free(world: *mut World) {
    if !world.is_null() {
        guard((), || drop(unsafe { Box::from_raw(world) }));
    }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_world_set_environment(world: *mut World, gravity: f64, drag: f64) {
    unsafe { with(world, (), |w| w.set_environment(Environment { gravity, drag })) }
}

/// Returns 0 when the id is taken.
///
/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_add(world: *mut World, id: u32, x: f64, y: f64, z: f64) -> u32 {
    unsafe { with(world, 0, |w| u32::from(w.add_ship(id, [x, y, z]))) }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_remove(world: *mut World, id: u32) {
    unsafe { with(world, (), |w| w.remove_ship(id)) }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_set_block(world: *mut World, id: u32, x: i32, y: i32, z: i32, mass: f64) {
    unsafe { with(world, (), |w| w.set_block(id, [x, y, z], mass)) }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_remove_block(world: *mut World, id: u32, x: i32, y: i32, z: i32) {
    unsafe { with(world, (), |w| w.remove_block(id, [x, y, z])) }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_set_enabled(world: *mut World, id: u32, module: u32, enabled: u32) {
    unsafe { with(world, (), |w| w.set_enabled(id, module, enabled != 0)) }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_rebuild(world: *mut World, id: u32) {
    unsafe { with(world, (), |w| w.rebuild(id)) }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_damage(world: *mut World, id: u32, amount: f64) -> f64 {
    unsafe { with(world, amount, |w| w.damage(id, amount)) }
}

/// Puts energy into the store of a ship and returns how much of it fitted.
///
/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_charge(world: *mut World, id: u32, amount: f64) -> f64 {
    unsafe { with(world, 0.0, |w| w.charge(id, amount)) }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_terrain_add(world: *mut World, key: u64, x0: f64, y0: f64, z0: f64, x1: f64, y1: f64, z1: f64) {
    unsafe { with(world, (), |w| w.add_terrain(key, [x0, y0, z0], [x1, y1, z1])) }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_terrain_remove(world: *mut World, key: u64) {
    unsafe { with(world, (), |w| w.remove_terrain(key)) }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_module_count(world: *mut World) -> usize {
    unsafe { with(world, 0, |w| w.module_count()) }
}

/// `flags` has bit 1 for fire and bit 2 for travel. The order holds until the next one.
///
/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_set_input(world: *mut World, id: u32, forward: f64, strafe: f64, vertical: f64, turn: f64, flags: u32) {
    unsafe { with(world, (), |w| w.set_input(id, Input { forward, strafe, vertical, turn, fire: flags & 1 != 0, travel: flags & 2 != 0 })) }
}

/// Returns 0 when the kind, the facing or the parameters are not ones it knows.
///
/// # Safety
/// As `with`; `params` points to `count` numbers.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_fit(
    world: *mut World,
    id: u32,
    module: u32,
    kind: u32,
    x: i32,
    y: i32,
    z: i32,
    facing: u32,
    params: *const f64,
    count: usize,
) -> u32 {
    if params.is_null() {
        return 0;
    }
    let params = unsafe { std::slice::from_raw_parts(params, count) };
    unsafe {
        with(world, 0, |w| match (Kind::from_parts(kind, params), Facing::from_index(facing)) {
            (Some(kind), Some(facing)) => {
                w.fit(id, Module::new(module, kind, [x, y, z], facing));
                1
            }
            _ => 0,
        })
    }
}

/// # Safety
/// As `with`; `values` points to `POSE` numbers.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_set_pose(world: *mut World, id: u32, values: *const f64) {
    if values.is_null() {
        return;
    }
    let values = unsafe { std::slice::from_raw_parts(values, POSE) };
    unsafe { with(world, (), |w| w.set_pose(id, pose(values))) }
}

/// Moves a ship to another world. Returns 0 and moves nothing when that cannot be done.
///
/// # Safety
/// As `with` for both worlds; `values` points to `POSE` numbers.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_transfer(from: *mut World, id: u32, to: *mut World, values: *const f64) -> u32 {
    if values.is_null() || from == to {
        return 0;
    }
    let values = unsafe { std::slice::from_raw_parts(values, POSE) };
    let Some(to) = (unsafe { to.as_mut() }) else { return 0 };
    unsafe { with(from, 0, |w| u32::from(w.transfer(id, to, pose(values)))) }
}

/// Advances one tick and returns how many events were written, at most `capacity`.
///
/// # Safety
/// As `with`; `events` has room for `capacity` events of `EVENT` numbers.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_world_tick(world: *mut World, events: *mut f64, capacity: usize) -> usize {
    if events.is_null() {
        return 0;
    }
    let out = unsafe { std::slice::from_raw_parts_mut(events, capacity * EVENT) };
    unsafe {
        with(world, 0, |w| {
            let happened = w.tick();
            for (slot, &(ship, event)) in out.chunks_exact_mut(EVENT).zip(&happened) {
                slot.fill(0.0);
                match event {
                    Event::Fire { module, position, direction } => {
                        slot[..2].copy_from_slice(&[0.0, module.into()]);
                        slot[2..5].copy_from_slice(&position);
                        slot[5..8].copy_from_slice(&direction);
                    }
                    Event::Travel { module } => slot[..2].copy_from_slice(&[1.0, module.into()]),
                    Event::TooHeavy { module } => slot[..2].copy_from_slice(&[2.0, module.into()]),
                    Event::Impact { speed, direction } => {
                        slot[..8].copy_from_slice(&[3.0, 0.0, speed, 0.0, 0.0, direction[0], direction[1], direction[2]]);
                    }
                }
                slot[8] = ship.into();
            }
            happened.len().min(capacity)
        })
    }
}

/// Writes 16 numbers: the pose, then mass, energy and shield. Returns 0 when there is no such ship.
///
/// # Safety
/// As `with`; `out` has room for 16 numbers.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_state(world: *mut World, id: u32, out: *mut f64) -> u32 {
    if out.is_null() {
        return 0;
    }
    let out = unsafe { std::slice::from_raw_parts_mut(out, 16) };
    unsafe {
        with(world, 0, |w| {
            let Some(state) = w.state(id) else { return 0 };
            out[..3].copy_from_slice(&state.pose.position);
            out[3..7].copy_from_slice(&state.pose.rotation);
            out[7..10].copy_from_slice(&state.pose.velocity);
            out[10..13].copy_from_slice(&state.pose.spin);
            out[13..].copy_from_slice(&[state.mass, state.energy, state.shield]);
            1
        })
    }
}

/// Writes 16 numbers of a `Report` in the order of its fields, the two flags as 0 or 1, then a spare.
/// Returns 0 when there is no such ship.
///
/// # Safety
/// As `with`; `out` has room for 16 numbers.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_report(world: *mut World, id: u32, out: *mut f64) -> u32 {
    if out.is_null() {
        return 0;
    }
    let out = unsafe { std::slice::from_raw_parts_mut(out, 16) };
    unsafe {
        with(world, 0, |w| {
            let Some(r) = w.report(id) else { return 0 };
            let flag = |set: bool| if set { 1.0 } else { 0.0 };
            out.copy_from_slice(&[
                r.mass, r.energy, r.storage, r.made, r.used, r.supply, r.need, r.upright, r.lift, r.drive,
                flag(r.upright_one_sided), flag(r.drive_one_sided), r.shield, r.shield_capacity, r.charge, 0.0,
            ]);
            1
        })
    }
}

/// Whether an air holding module has its power.
///
/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_powered(world: *mut World, id: u32, module: u32) -> u32 {
    unsafe { with(world, 0, |w| u32::from(w.powered(id, module))) }
}

/// Writes the least and the greatest corner of the box around a ship. Returns 0 when it has none.
///
/// # Safety
/// As `with`; `out` has room for 6 numbers.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_bounds(world: *mut World, id: u32, out: *mut f64) -> u32 {
    if out.is_null() {
        return 0;
    }
    let out = unsafe { std::slice::from_raw_parts_mut(out, 6) };
    unsafe {
        with(world, 0, |w| {
            let Some((min, max)) = w.bounds(id) else { return 0 };
            out[..3].copy_from_slice(&min);
            out[3..].copy_from_slice(&max);
            1
        })
    }
}

/// Returns how long the saved ship is, 0 when there is none, and writes it when it fits.
///
/// # Safety
/// As `with`; `out` has room for `capacity` bytes, or is null with a capacity of 0.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_save(world: *mut World, id: u32, out: *mut u8, capacity: usize) -> usize {
    unsafe {
        with(world, 0, |w| {
            let Some(bytes) = w.save(id) else { return 0 };
            if !out.is_null() && bytes.len() <= capacity {
                std::ptr::copy_nonoverlapping(bytes.as_ptr(), out, bytes.len());
            }
            bytes.len()
        })
    }
}

/// # Safety
/// As `with`; `bytes` points to `length` bytes.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_load(world: *mut World, id: u32, bytes: *const u8, length: usize) -> u32 {
    if bytes.is_null() {
        return 0;
    }
    let bytes = unsafe { std::slice::from_raw_parts(bytes, length) };
    unsafe { with(world, 0, |w| u32::from(w.load(id, bytes))) }
}

/// What the caller says about a cell: not 0 to take it. It must not unwind.
type Takes = extern "C" fn(i32, i32, i32) -> u32;

/// Writes the cells, three numbers each, and returns how many there are; -1 for none.
///
/// # Safety
/// `out` has room for `capacity` cells.
unsafe fn cells(found: Option<Vec<[i32; 3]>>, out: *mut i32, capacity: usize) -> i64 {
    let Some(found) = found else { return -1 };
    if out.is_null() || found.len() > capacity {
        return -1;
    }
    let out = unsafe { std::slice::from_raw_parts_mut(out, capacity * 3) };
    for (slot, cell) in out.chunks_exact_mut(3).zip(&found) {
        slot.copy_from_slice(cell);
    }
    found.len() as i64
}

/// The blocks that make up a ship from `x y z` on, at most `capacity`; -1 when there are none or more.
///
/// # Safety
/// `out` has room for `capacity` cells.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_fill_connected(x: i32, y: i32, z: i32, takes: Takes, out: *mut i32, capacity: usize) -> i64 {
    let found = guard(None, || fill::connected([x, y, z], capacity, |[x, y, z]| takes(x, y, z) != 0));
    unsafe { cells(found, out, capacity) }
}

/// The sealed air around a generator at `x y z`, at most `capacity` cells.
///
/// # Safety
/// `out` has room for `capacity` cells.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_fill_sealed(x: i32, y: i32, z: i32, open: Takes, out: *mut i32, capacity: usize) -> i64 {
    let found = guard(None, || Some(fill::sealed_room([x, y, z], capacity, |[x, y, z]| open(x, y, z) != 0)));
    unsafe { cells(found, out, capacity) }
}
