//! The WebAssembly interface Java calls: the physics in `rust/src/ship`, which the Horizon mod compiles too. Every call
//! takes a world made by `an_world_new`. Arrays go through the room `an_arrays` gives. A panic is a trap, after which
//! Java uses the module no more.

#[allow(dead_code)]
#[path = "../../rust/src/ship/mod.rs"]
mod ship;

use std::cell::RefCell;

use ship::pilot::{self, Pilot};
use ship::{Environment, Event, Facing, Input, Kind, Module, Pose6, World, around, fill, warnings};

/// The numbers of one event: type, module, position, direction and ship.
const EVENT: usize = 9;
/// The numbers of a pose: position, rotation (x, y, z, w), velocity and spin.
const POSE: usize = 13;

thread_local! {
    static ARRAYS: RefCell<Vec<f64>> = const { RefCell::new(Vec::new()) };
    static FOUND: RefCell<Vec<i32>> = const { RefCell::new(Vec::new()) };
    static SAVED: RefCell<Vec<u8>> = const { RefCell::new(Vec::new()) };
}

/// Room for `length` numbers, for the arrays of a call. It stays in place until this is asked for more.
#[unsafe(no_mangle)]
pub extern "C" fn an_arrays(length: u32) -> *mut f64 {
    ARRAYS.with_borrow_mut(|arrays| {
        if arrays.len() < length as usize {
            arrays.resize(length as usize, 0.0);
        }
        arrays.as_mut_ptr()
    })
}

/// # Safety
/// `world` is null or came from `an_world_new` and was not freed.
unsafe fn with<T: Copy>(world: *mut World, failed: T, call: impl FnOnce(&mut World) -> T) -> T {
    match unsafe { world.as_mut() } {
        Some(world) => call(world),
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
pub extern "C" fn an_world_new(gravity: f64, drag: f64) -> *mut World {
    Box::into_raw(Box::new(World::new(Environment { gravity, drag })))
}

/// # Safety
/// As `with`; the world is gone afterwards.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_world_free(world: *mut World) {
    if !world.is_null() {
        drop(unsafe { Box::from_raw(world) });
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
pub unsafe extern "C" fn an_ship_set_top_speed(world: *mut World, id: u32, top: f64) {
    unsafe { with(world, (), |w| w.set_top_speed(id, top)) }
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
pub unsafe extern "C" fn an_ship_draw(world: *mut World, id: u32, amount: f64) -> u32 {
    unsafe { with(world, 0, |w| u32::from(w.draw(id, amount))) }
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

/// Saves a ship and returns how long it is, 0 when there is none. `an_saved` then gives the bytes.
///
/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_save(world: *mut World, id: u32) -> usize {
    unsafe {
        with(world, 0, |w| {
            let Some(bytes) = w.save(id) else { return 0 };
            let length = bytes.len();
            SAVED.set(bytes);
            length
        })
    }
}

/// The bytes of the last ship saved.
#[unsafe(no_mangle)]
pub extern "C" fn an_saved() -> *const u8 {
    SAVED.with_borrow(|bytes| bytes.as_ptr())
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

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_brake(world: *mut World, id: u32, most: f64) -> u32 {
    unsafe { with(world, 0, |w| u32::from(w.brake(id, most))) }
}

/// The numbers a tick of a pilot reads: the pilot itself, the pose, the box around the ship, then which way it faces,
/// what it can take off its speed each second.
const FLIGHT: usize = pilot::NUMBERS + POSE + 6 + 2;

/// Writes a new pilot: `kind` is one of the modes, `values` a pose for holding and a place for coming.
///
/// # Safety
/// `values` points to `POSE` numbers and has room for `pilot::NUMBERS`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_pilot_new(kind: u32, values: *mut f64, heading: f64) {
    let values = unsafe { std::slice::from_raw_parts_mut(values, POSE) };
    let new = match kind {
        pilot::HOLD => Pilot::hold(&pose(values), heading),
        pilot::COME => Pilot::come([values[0], values[1], values[2]], heading),
        _ => Pilot::stop(),
    };
    values[..pilot::NUMBERS].copy_from_slice(&new.numbers());
}

/// The pilot, pose, box and two more numbers of a flight.
unsafe fn flight<'a>(values: *mut f64) -> (&'a mut [f64], Pilot, Pose6, pilot::Around, [f64; 2]) {
    let values = unsafe { std::slice::from_raw_parts_mut(values, FLIGHT) };
    let (own, rest) = values.split_at_mut(pilot::NUMBERS);
    let pilot = Pilot::from_numbers((&*own).try_into().expect("the numbers of a pilot"));
    let around = &rest[POSE..];
    let around = ([around[0], around[1], around[2]], [around[3], around[4], around[5]]);
    let more = [rest[POSE + 6], rest[POSE + 7]];
    (own, pilot, pose(rest), around, more)
}

/// Whether these keys take the ship from the pilot.
///
/// # Safety
/// `values` points to `pilot::NUMBERS` numbers.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_pilot_taken(values: *mut f64, forward: f64, turn: f64, vertical: f64) -> u32 {
    let values = unsafe { std::slice::from_raw_parts_mut(values, pilot::NUMBERS) };
    let mut pilot = Pilot::from_numbers((&*values).try_into().expect("the numbers of a pilot"));
    let taken = pilot.taken_over(&Input { forward, turn, vertical, ..Input::default() });
    values.copy_from_slice(&pilot.numbers());
    taken.into()
}

/// Writes the pilot as it is after this tick and, after the numbers it read, its orders: forward, up and turn.
/// Returns 0 when it is done.
///
/// # Safety
/// `values` points to `FLIGHT` numbers and has room for 3 more.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_pilot_steer(values: *mut f64) -> u32 {
    let (own, mut pilot, pose, around, [facing, brakes]) = unsafe { flight(values) };
    let solid = |[x, y, z]: [f64; 3]| unsafe { solid(x, y, z) } != 0;
    let orders = pilot.steer(&pose, &around, facing, brakes, &solid);
    own.copy_from_slice(&pilot.numbers());
    let Some(orders) = orders else { return 0 };
    let out = unsafe { std::slice::from_raw_parts_mut(values.add(FLIGHT), 3) };
    out.copy_from_slice(&[orders.forward, orders.vertical, orders.turn]);
    1
}

#[unsafe(no_mangle)]
pub extern "C" fn an_crossed(
    lx: f64, ly: f64, lz: f64, nx: f64, ny: f64, nz: f64, mx: f64, my: f64, mz: f64, radius: f64, ways: u32,
) -> u32 {
    around::crossed([lx, ly, lz], [nx, ny, nz], [mx, my, mz], radius, ways & 1 != 0, ways & 2 != 0).into()
}

/// Keeps cells for `an_found` and returns how many there are.
fn found(cells: &[[i32; 3]]) -> u32 {
    FOUND.with_borrow_mut(|found| {
        found.clear();
        found.extend(cells.iter().flatten());
    });
    cells.len() as u32
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_strike(world: *mut World, id: u32) -> u32 {
    unsafe { with(world, 0, |w| u32::from(w.strike(id))) }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_blast(world: *mut World, id: u32, x: f64, y: f64, z: f64, radius: f64, all: u32) -> u32 {
    unsafe { with(world, 0, |w| found(&w.blast(id, [x, y, z], radius, all != 0))) }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_crash(world: *mut World, id: u32, speed: f64, x: f64, y: f64, z: f64) -> u32 {
    unsafe { with(world, 0, |w| found(&w.crash(id, speed, [x, y, z]))) }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_limit_speed(world: *mut World, id: u32, top: f64) {
    unsafe { with(world, (), |w| w.limit_speed(id, top)) }
}

/// The bits of `ship::warnings`.
///
/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_warnings(world: *mut World, id: u32, ports: u32, empty: u32) -> u32 {
    unsafe { with(world, 0, |w| w.report(id).map_or(0, |r| warnings::of(&r, ports != 0, empty != 0))) }
}

#[cfg(target_arch = "wasm32")]
#[link(wasm_import_module = "astranavis")]
unsafe extern "C" {
    /// What Java says about a cell: not 0 to take it.
    fn takes(x: i32, y: i32, z: i32) -> u32;
    /// Whether something solid is at a place of the world a pilot flies in.
    fn solid(x: f64, y: f64, z: f64) -> u32;
}

/// Off WebAssembly there is nobody to ask: the crate builds there only for its tests.
#[cfg(not(target_arch = "wasm32"))]
unsafe fn takes(_x: i32, _y: i32, _z: i32) -> u32 {
    0
}

#[cfg(not(target_arch = "wasm32"))]
unsafe fn solid(_x: f64, _y: f64, _z: f64) -> u32 {
    0
}

/// Finds the blocks that make up a ship from `x y z` on and returns how many there are, at most `capacity`; -1 when
/// there are none or more. `an_found` then gives them.
#[unsafe(no_mangle)]
pub extern "C" fn an_fill_connected(x: i32, y: i32, z: i32, capacity: u32) -> i32 {
    let found = fill::connected([x, y, z], capacity as usize, |[x, y, z]| unsafe { takes(x, y, z) } != 0);
    let Some(found) = found else { return -1 };
    FOUND.with_borrow_mut(|cells| {
        cells.clear();
        cells.extend(found.iter().flatten());
    });
    found.len() as i32
}

/// The cells of the last fill, three numbers each.
#[unsafe(no_mangle)]
pub extern "C" fn an_found() -> *const i32 {
    FOUND.with_borrow(|cells| cells.as_ptr())
}
