//! The C interface Java calls. Every call takes a ship made by `an_ship_new`; a ship is used by one
//! thread at a time. A panic never crosses into Java: the call then answers with its failure value.

#[allow(dead_code)]
#[path = "../../rust/src/ship/mod.rs"]
mod ship;

use std::panic::{AssertUnwindSafe, catch_unwind};

use ship::{Environment, Event, Facing, Input, Kind, Module, Ship};

/// Changes whenever a function or the layout of an array changes.
const VERSION: u32 = 1;
/// The numbers of one event: type, module, position and direction.
const EVENT: usize = 8;

fn guard<T>(failed: T, call: impl FnOnce() -> T) -> T {
    catch_unwind(AssertUnwindSafe(call)).unwrap_or(failed)
}

/// # Safety
/// `ship` is null or came from `an_ship_new` and was not freed.
unsafe fn with<T: Copy>(ship: *mut Ship, failed: T, call: impl FnOnce(&mut Ship) -> T) -> T {
    match unsafe { ship.as_mut() } {
        Some(ship) => guard(failed, || call(ship)),
        None => failed,
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn an_version() -> u32 {
    VERSION
}

#[unsafe(no_mangle)]
pub extern "C" fn an_ship_new(gravity: f64, drag: f64, x: f64, y: f64, z: f64) -> *mut Ship {
    guard(std::ptr::null_mut(), || Box::into_raw(Box::new(Ship::new(Environment { gravity, drag }, [x, y, z]))))
}

/// # Safety
/// As `with`; the ship is gone afterwards.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_free(ship: *mut Ship) {
    if !ship.is_null() {
        guard((), || drop(unsafe { Box::from_raw(ship) }));
    }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_set_block(ship: *mut Ship, x: i32, y: i32, z: i32, mass: f64) {
    unsafe { with(ship, (), |s| s.set_block([x, y, z], mass)) }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_remove_block(ship: *mut Ship, x: i32, y: i32, z: i32) {
    unsafe { with(ship, (), |s| s.remove_block([x, y, z])) }
}

/// Returns 0 when the kind, the facing or the parameters are not ones it knows.
///
/// # Safety
/// As `with`; `params` points to `count` numbers.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_fit(
    ship: *mut Ship,
    id: u32,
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
        with(ship, 0, |s| match (Kind::from_parts(kind, params), Facing::from_index(facing)) {
            (Some(kind), Some(facing)) => {
                s.fit(Module::new(id, kind, [x, y, z], facing));
                1
            }
            _ => 0,
        })
    }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_set_enabled(ship: *mut Ship, id: u32, enabled: u32) {
    unsafe { with(ship, (), |s| s.set_enabled(id, enabled != 0)) }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_add_terrain(ship: *mut Ship, x0: f64, y0: f64, z0: f64, x1: f64, y1: f64, z1: f64) {
    unsafe { with(ship, (), |s| s.add_terrain([x0, y0, z0], [x1, y1, z1])) }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_rebuild(ship: *mut Ship) {
    unsafe { with(ship, (), Ship::rebuild) }
}

/// Advances one tick and returns how many events were written, at most `capacity`. `flags` has bit 1
/// for fire and bit 2 for travel.
///
/// # Safety
/// As `with`; `events` has room for `capacity` events of `EVENT` numbers.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_tick(
    ship: *mut Ship,
    forward: f64,
    strafe: f64,
    vertical: f64,
    turn: f64,
    flags: u32,
    events: *mut f64,
    capacity: usize,
) -> usize {
    if events.is_null() {
        return 0;
    }
    let out = unsafe { std::slice::from_raw_parts_mut(events, capacity * EVENT) };
    let input = Input { forward, strafe, vertical, turn, fire: flags & 1 != 0, travel: flags & 2 != 0 };
    unsafe {
        with(ship, 0, |s| {
            let happened = s.tick(input);
            for (slot, event) in out.chunks_exact_mut(EVENT).zip(&happened) {
                slot.fill(0.0);
                match *event {
                    Event::Fire { module, position, direction } => {
                        slot[..2].copy_from_slice(&[0.0, module.into()]);
                        slot[2..5].copy_from_slice(&position);
                        slot[5..].copy_from_slice(&direction);
                    }
                    Event::Travel { module } => slot[..2].copy_from_slice(&[1.0, module.into()]),
                    Event::TooHeavy { module } => slot[..2].copy_from_slice(&[2.0, module.into()]),
                }
            }
            happened.len().min(capacity)
        })
    }
}

/// Writes 16 numbers: position, rotation (x, y, z, w), velocity, spin, mass, energy, shield.
///
/// # Safety
/// As `with`; `out` has room for 16 numbers.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_state(ship: *mut Ship, out: *mut f64) -> u32 {
    if out.is_null() {
        return 0;
    }
    let out = unsafe { std::slice::from_raw_parts_mut(out, 16) };
    unsafe {
        with(ship, 0, |s| {
            let state = s.state();
            out[..3].copy_from_slice(&state.position);
            out[3..7].copy_from_slice(&state.rotation);
            out[7..10].copy_from_slice(&state.velocity);
            out[10..13].copy_from_slice(&state.spin);
            out[13..].copy_from_slice(&[state.mass, state.energy, state.shield]);
            1
        })
    }
}

/// # Safety
/// As `with`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn an_ship_damage(ship: *mut Ship, amount: f64) -> f64 {
    unsafe { with(ship, amount, |s| s.damage(amount)) }
}
