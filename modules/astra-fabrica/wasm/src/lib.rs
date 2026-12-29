//! The WebAssembly interface Java calls: the rules in `rust/src/rules`, which the Horizon mod compiles too. Values go
//! in and a value comes out; the two arrays of `af_crossing` are written into the module's memory first. None of the
//! functions can panic on any input.

#[allow(dead_code)]
#[path = "../../rust/src/rules/mod.rs"]
mod rules;

use std::cell::RefCell;

use rules::barrier::{self, Ball};
use rules::{charge, load};

thread_local! {
    static ARRAYS: RefCell<Vec<f64>> = const { RefCell::new(Vec::new()) };
}

/// Room for `length` numbers, for the arrays of a call. It stays in place until this is asked for more.
#[unsafe(no_mangle)]
pub extern "C" fn af_arrays(length: u32) -> *mut f64 {
    ARRAYS.with_borrow_mut(|arrays| {
        if arrays.len() < length as usize {
            arrays.resize(length as usize, 0.0);
        }
        arrays.as_mut_ptr()
    })
}

#[unsafe(no_mangle)]
pub extern "C" fn af_tint(charge: i64, capacity: i64) -> i32 {
    charge::tint(charge, capacity)
}

#[unsafe(no_mangle)]
pub extern "C" fn af_raised(base: i64, per_card: i64, cards: i32) -> i64 {
    charge::raised(base, per_card, cards)
}

#[unsafe(no_mangle)]
pub extern "C" fn af_filled(charge: i64, capacity: i64, rate: i64, energy: i64, reserve: i64) -> i64 {
    charge::filled(charge, capacity, rate, energy, reserve)
}

#[unsafe(no_mangle)]
pub extern "C" fn af_surface(radius: f64) -> i64 {
    load::surface(radius)
}

#[unsafe(no_mangle)]
pub extern "C" fn af_passive(blocks: i64, ticks: i32, per_block: f64) -> i64 {
    load::passive(blocks, ticks, per_block)
}

#[unsafe(no_mangle)]
pub extern "C" fn af_fireball(power: i32, per_block: f64) -> i64 {
    load::fireball(power, per_block)
}

#[unsafe(no_mangle)]
pub extern "C" fn af_bullet(damage: f64) -> i64 {
    load::bullet(damage)
}

#[unsafe(no_mangle)]
pub extern "C" fn af_arrow(damage: f64) -> i64 {
    load::arrow(damage)
}

/// `way` is where from and where to, six numbers; `balls` is `count` balls of four numbers each (middle and radius),
/// the first the emitter's own. Answers how far along the way it is stopped, or -1.
///
/// # Safety
/// `way` points at 6 numbers and `balls` at `4 * count`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn af_crossing(way: *const f64, balls: *const f64, count: u32, stop_in: u32, stop_out: u32) -> f64 {
    if way.is_null() || balls.is_null() || count == 0 {
        return -1.0;
    }
    let way = unsafe { std::slice::from_raw_parts(way, 6) };
    let balls: Vec<Ball> = unsafe { std::slice::from_raw_parts(balls, 4 * count as usize) }
        .chunks_exact(4)
        .map(|b| Ball { middle: [b[0], b[1], b[2]], radius: b[3] })
        .collect();
    let (from, to) = ([way[0], way[1], way[2]], [way[3], way[4], way[5]]);
    barrier::crossing(balls[0], &balls[1..], from, to, stop_in != 0, stop_out != 0).unwrap_or(-1.0)
}
