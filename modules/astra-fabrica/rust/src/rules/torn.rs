//! What to do with a movement after the server did not stop cleanly. A chunk is written whole, so it is judged whole.

use std::collections::HashSet;

/// What a place holds: what it held before the movement, what it held after it, or something else.
#[derive(Clone, Copy, PartialEq, Eq, Debug)]
pub enum Found {
    Before,
    After,
    Other,
    /// Held for a block that was on its way when the chunk was written.
    Unfinished,
}

/// One place that the movement changed, and the chunk it is in.
pub struct Place {
    pub chunk: i64,
    pub found: Found,
}

/// Whether the movement holds, and the indices of the places to bring to what they hold after it.
pub struct Plan {
    pub moved: bool,
    pub change: Vec<usize>,
}

/// A movement of which nothing reached the disk is taken back. One of which something did is finished, in the chunks
/// that show nothing of it; a place with something else in it is never written over.
pub fn plan(places: &[Place]) -> Plan {
    // A held place says the movement began, not that its chunk holds any of the result.
    let written: HashSet<i64> =
        places.iter().filter(|place| place.found == Found::After).map(|place| place.chunk).collect();
    let moved = !written.is_empty() || places.iter().any(|place| place.found == Found::Unfinished);
    let change = places
        .iter()
        .enumerate()
        .filter(|(_, place)| {
            place.found == Found::Unfinished
                || place.found == Found::Before && moved && !written.contains(&place.chunk)
        })
        .map(|(index, _)| index)
        .collect();
    Plan { moved, change }
}
