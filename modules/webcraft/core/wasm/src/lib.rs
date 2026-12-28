//! What Java calls. Java asks for room, writes the arguments there and calls a function; a function that
//! answers with bytes returns their address and length in one number. Java frees both buffers. Several
//! arguments share one buffer, each with its length (u32, little endian) before it.

use webcraft_core_rules::{origin, patch, rate, transport};

#[unsafe(no_mangle)]
pub extern "C" fn wc_alloc(length: u32) -> u32 {
    Box::into_raw(vec![0u8; length as usize].into_boxed_slice()) as *mut u8 as u32
}

/// # Safety
/// `address` and `length` are a buffer from `wc_alloc` or an answer of this module, freed once.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn wc_free(address: u32, length: u32) {
    let slice = std::ptr::slice_from_raw_parts_mut(address as *mut u8, length as usize);
    drop(unsafe { Box::from_raw(slice) });
}

fn read<'a>(address: u32, length: u32) -> &'a [u8] {
    // Java wrote exactly these bytes into a buffer it got from wc_alloc.
    unsafe { std::slice::from_raw_parts(address as *const u8, length as usize) }
}

fn arguments<'a>(address: u32, length: u32) -> Vec<&'a [u8]> {
    let mut rest = read(address, length);
    let mut arguments = Vec::new();
    while rest.len() >= 4 {
        let (size, tail) = rest.split_at(4);
        let size = (u32::from_le_bytes([size[0], size[1], size[2], size[3]]) as usize).min(tail.len());
        arguments.push(&tail[..size]);
        rest = &tail[size..];
    }
    arguments
}

fn text(bytes: &[u8]) -> &str {
    std::str::from_utf8(bytes).unwrap_or("")
}

/// One text per line; a request header or origin cannot hold a line break.
fn lines(bytes: &[u8]) -> Vec<&str> {
    text(bytes).split_terminator('\n').collect()
}

fn answer(bytes: Vec<u8>) -> u64 {
    let length = bytes.len() as u64;
    let address = Box::into_raw(bytes.into_boxed_slice()) as *mut u8 as u32;
    (u64::from(address) << 32) | length
}

/// The canonical origin, or nothing.
#[unsafe(no_mangle)]
pub extern "C" fn wc_origin(address: u32, length: u32) -> u64 {
    answer(origin::canonical(text(read(address, length))).unwrap_or_default().into_bytes())
}

/// Arguments: configured origins, the request's Origin headers, its Host headers; each one per line,
/// every line ended.
#[unsafe(no_mangle)]
pub extern "C" fn wc_origin_permits(address: u32, length: u32) -> i32 {
    match arguments(address, length)[..] {
        [configured, origins, hosts] => {
            i32::from(origin::permits(&lines(configured), &lines(origins), &lines(hosts)))
        }
        _ => 0,
    }
}

/// The permits left, negative (minus one, minus what is left) when the request may not pass.
#[unsafe(no_mangle)]
pub extern "C" fn wc_rate(per_second: i32, permits: f64, elapsed_nanos: i64) -> f64 {
    let (left, passes) = rate::acquire(per_second, permits, elapsed_nanos);
    if passes { left } else { -1.0 - left }
}

/// Where the `=` of a well written routeTransports entry is, or -1.
#[unsafe(no_mangle)]
pub extern "C" fn wc_transport_entry(address: u32, length: u32) -> i32 {
    transport::entry(text(read(address, length))).map_or(-1, |(path, _)| path.len() as i32)
}

/// Arguments: baseline message, new body. The first byte of the answer says what to send: 0 the whole
/// document, 1 nothing, 2 the patch that follows. An empty answer means the input was not valid.
#[unsafe(no_mangle)]
pub extern "C" fn wc_patch(address: u32, length: u32, status: i32, full_size: i32) -> u64 {
    let [baseline, current] = arguments(address, length)[..] else {
        return answer(Vec::new());
    };
    answer(match patch::between(baseline, status, current, full_size.max(0) as usize) {
        Some(patch::Patch::Full) => vec![0],
        Some(patch::Patch::Unchanged) => vec![1],
        Some(patch::Patch::Fields(fields)) => [&[2][..], &fields].concat(),
        None => Vec::new(),
    })
}
